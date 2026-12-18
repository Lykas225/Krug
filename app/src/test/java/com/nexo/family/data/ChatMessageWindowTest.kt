package com.nexo.family.data

import com.nexo.family.model.ChatMessage
import com.nexo.family.model.MessageDeliveryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatMessageWindowTest {
    private fun message(
        id: String,
        createdAt: String,
        text: String = id,
        status: MessageDeliveryStatus = MessageDeliveryStatus.SENT
    ) = ChatMessage(
        id = id,
        chatId = "chat-1",
        senderName = "Участник",
        text = text,
        time = "10:00",
        isMine = false,
        createdAtIso = createdAt,
        deliveryStatus = status
    )

    @Test
    fun latestRefreshKeepsLoadedHistoryOlderThanTheLatestPage() {
        val existing = listOf(
            message("older", "2026-12-18T08:00:00Z"),
            message("within-window", "2026-12-18T09:30:00Z", "старый текст"),
            message("latest", "2026-12-18T10:00:00Z")
        )
        val refreshedPage = listOf(
            message("within-window", "2026-12-18T09:30:00Z", "исправленный текст"),
            message("latest", "2026-12-18T10:00:00Z")
        )

        val merged = mergeChatMessageWindow(
            loadedPage = refreshedPage,
            existing = existing,
            isOlderPage = false,
            hasMoreOlder = true
        )

        assertEquals(listOf("older", "within-window", "latest"), merged.map { it.id })
        assertEquals("исправленный текст", merged[1].text)
    }

    @Test
    fun loadingAnOlderPagePreservesAllCurrentMessagesAndSortsChronologically() {
        val existing = listOf(
            message("newer", "2026-12-18T10:00:00Z"),
            message("middle", "2026-12-18T09:00:00Z")
        )
        val olderPage = listOf(
            message("oldest", "2026-12-18T08:00:00Z")
        )

        val merged = mergeChatMessageWindow(
            loadedPage = olderPage,
            existing = existing,
            isOlderPage = true,
            hasMoreOlder = false
        )

        assertEquals(listOf("oldest", "middle", "newer"), merged.map { it.id })
    }

    @Test
    fun aCompleteLatestPageReplacesStaleCachedHistory() {
        val existing = listOf(
            message("stale", "2026-12-18T07:00:00Z"),
            message("recent", "2026-12-18T09:00:00Z")
        )
        val completePage = listOf(
            message("recent", "2026-12-18T09:00:00Z"),
            message("latest", "2026-12-18T10:00:00Z")
        )

        val merged = mergeChatMessageWindow(
            loadedPage = completePage,
            existing = existing,
            isOlderPage = false,
            hasMoreOlder = false
        )

        assertEquals(listOf("recent", "latest"), merged.map { it.id })
    }

    @Test
    fun failedLocalMessagesSurviveRefreshButSentTemporaryRowsAreRemoved() {
        val existing = listOf(
            message("temp_failed", "", status = MessageDeliveryStatus.FAILED),
            message("temp_sending", "", status = MessageDeliveryStatus.SENDING),
            message("temp_sent", "", status = MessageDeliveryStatus.SENT)
        )
        val merged = mergeChatMessageWindow(
            loadedPage = listOf(message("server", "2026-12-18T10:00:00Z")),
            existing = existing,
            isOlderPage = false,
            hasMoreOlder = false
        )

        assertTrue(merged.any { it.id == "temp_failed" })
        assertTrue(merged.any { it.id == "temp_sending" })
        assertFalse(merged.any { it.id == "temp_sent" })
    }

    @Test
    fun equivalentUtcOffsetsAreOrderedByInstant() {
        val merged = mergeChatMessageWindow(
            loadedPage = listOf(
                message("later", "2026-12-18T12:00:00+02:00"),
                message("earlier", "2026-12-18T09:59:59Z")
            ),
            existing = emptyList(),
            isOlderPage = false,
            hasMoreOlder = false
        )

        assertEquals(listOf("earlier", "later"), merged.map { it.id })
    }
}
