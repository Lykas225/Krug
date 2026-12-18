package com.nexo.family.data

import com.nexo.family.model.ChatMessage
import com.nexo.family.model.MessageDeliveryStatus
import java.time.Instant

/**
 * Merges one server page into the messages already shown in a chat.
 *
 * A latest-page refresh replaces its own time window but keeps already loaded
 * history that is older than that window. Older-page requests append their
 * results without discarding the current window. Unsent local drafts survive
 * either kind of refresh.
 */
internal fun mergeChatMessageWindow(
    loadedPage: List<ChatMessage>,
    existing: List<ChatMessage>,
    isOlderPage: Boolean,
    hasMoreOlder: Boolean
): List<ChatMessage> {
    val persistedExisting = existing.filterNot { it.id.startsWith("temp_") }
    val pendingLocal = existing.filter {
        it.id.startsWith("temp_") && it.deliveryStatus != MessageDeliveryStatus.SENT
    }

    val retainedHistory = when {
        isOlderPage -> persistedExisting
        !hasMoreOlder -> emptyList()
        loadedPage.isEmpty() -> persistedExisting
        else -> {
            val oldestLoaded = loadedPage.minWithOrNull(chatMessageOrder) ?: return pendingLocal
            persistedExisting.filter { chatMessageOrder.compare(it, oldestLoaded) < 0 }
        }
    }

    val persisted = (loadedPage + retainedHistory)
        .distinctBy { it.id }
        .sortedWith(chatMessageOrder)

    return (persisted + pendingLocal.filterNot { pending ->
        persisted.any { it.id == pending.id }
    }).distinctBy { it.id }
}

private val chatMessageOrder = Comparator<ChatMessage> { left, right ->
    val leftInstant = left.createdAtIso?.let { runCatching { Instant.parse(it) }.getOrNull() }
    val rightInstant = right.createdAtIso?.let { runCatching { Instant.parse(it) }.getOrNull() }

    val timeComparison = when {
        leftInstant != null && rightInstant != null -> leftInstant.compareTo(rightInstant)
        else -> left.createdAtIso.orEmpty().compareTo(right.createdAtIso.orEmpty())
    }

    if (timeComparison != 0) timeComparison else left.id.compareTo(right.id)
}
