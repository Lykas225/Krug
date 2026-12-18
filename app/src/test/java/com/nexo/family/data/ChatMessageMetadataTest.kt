package com.nexo.family.data

import com.nexo.family.model.ChatMessage
import com.nexo.family.model.MessageDeliveryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatMessageMetadataTest {
    private fun message(id: String) = ChatMessage(
        id = id,
        chatId = "chat-1",
        senderName = "Участник",
        text = id,
        time = "10:00",
        isMine = false,
        isRead = false,
        isPinned = false,
        deliveryStatus = MessageDeliveryStatus.SENT,
        readByCount = 0,
        readRecipientCount = 4
    )

    @Test
    fun chatWideSnapshotsUpdateOlderMessagesOutsideTheLatestPage() {
        val older = message("older")
        val refreshed = refreshChatMessageMetadata(
            messages = listOf(older),
            readStatuses = mapOf("older" to RemoteReadStatus("older", 3, 4, true)),
            reactions = listOf(
                RemoteReaction("older", "user-1", "👍"),
                RemoteReaction("older", "user-2", "👍"),
                RemoteReaction("older", "user-3", "❤️")
            ),
            pinnedMessageIds = setOf("older"),
            currentUserId = "user-1",
            updateReadStatuses = true,
            updateReactions = true,
            updatePins = true
        ).single()

        assertTrue(refreshed.isRead)
        assertEquals(3, refreshed.readByCount)
        assertEquals(4, refreshed.readRecipientCount)
        assertTrue(refreshed.isPinned)
        assertEquals(2, refreshed.reactions.first { it.emoji == "👍" }.count)
        assertTrue(refreshed.reactions.first { it.emoji == "👍" }.mine)
    }

    @Test
    fun failedMetadataRequestsPreserveTheLastKnownValues() {
        val previous = message("older").copy(
            isRead = true,
            readByCount = 2,
            reactions = listOf(com.nexo.family.model.ReactionGroup("🔥", 2, true)),
            isPinned = true
        )

        val refreshed = refreshChatMessageMetadata(
            messages = listOf(previous),
            readStatuses = emptyMap(),
            reactions = emptyList(),
            pinnedMessageIds = emptySet(),
            currentUserId = "user-1",
            updateReadStatuses = false,
            updateReactions = false,
            updatePins = false
        ).single()

        assertTrue(refreshed.isRead)
        assertEquals(2, refreshed.readByCount)
        assertEquals(listOf("🔥"), refreshed.reactions.map { it.emoji })
        assertTrue(refreshed.isPinned)
    }

    @Test
    fun successfulEmptySnapshotsClearRemovedReactionsPinsAndReadReceipts() {
        val previous = message("older").copy(
            isRead = true,
            readByCount = 3,
            readRecipientCount = 4,
            reactions = listOf(com.nexo.family.model.ReactionGroup("👍", 1, false)),
            isPinned = true
        )

        val refreshed = refreshChatMessageMetadata(
            messages = listOf(previous),
            readStatuses = emptyMap(),
            reactions = emptyList(),
            pinnedMessageIds = emptySet(),
            currentUserId = "user-1",
            updateReadStatuses = true,
            updateReactions = true,
            updatePins = true
        ).single()

        assertFalse(refreshed.isRead)
        assertEquals(0, refreshed.readByCount)
        assertEquals(0, refreshed.readRecipientCount)
        assertTrue(refreshed.reactions.isEmpty())
        assertFalse(refreshed.isPinned)
    }
}
