package com.nexo.family.data

import com.nexo.family.model.ChatMessage
import com.nexo.family.model.MessageDeliveryStatus
import com.nexo.family.model.ReactionGroup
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


/**
 * Applies chat-wide read, reaction and pin snapshots to every message currently
 * loaded on screen, including older pages retained by [mergeChatMessageWindow].
 *
 * A failed endpoint must not erase the last known metadata for its category.
 */
internal fun refreshChatMessageMetadata(
    messages: List<ChatMessage>,
    readStatuses: Map<String, RemoteReadStatus>,
    reactions: List<RemoteReaction>,
    pinnedMessageIds: Set<String>,
    currentUserId: String,
    updateReadStatuses: Boolean,
    updateReactions: Boolean,
    updatePins: Boolean
): List<ChatMessage> {
    val reactionsByMessage = reactions.groupBy { it.messageId }.mapValues { (_, messageReactions) ->
        messageReactions.groupBy { it.emoji }
            .map { (emoji, items) ->
                ReactionGroup(
                    emoji = emoji,
                    count = items.size,
                    mine = items.any { it.userId == currentUserId }
                )
            }
            .sortedByDescending { it.count }
    }

    return messages.map { message ->
        val readStatus = readStatuses[message.id]
        message.copy(
            reactions = if (updateReactions) reactionsByMessage[message.id].orEmpty() else message.reactions,
            isPinned = if (updatePins) message.id in pinnedMessageIds else message.isPinned,
            isRead = if (updateReadStatuses) readStatus?.allRead == true else message.isRead,
            readByCount = if (updateReadStatuses) readStatus?.readCount ?: 0 else message.readByCount,
            readRecipientCount = if (updateReadStatuses) readStatus?.recipientCount ?: 0 else message.readRecipientCount
        )
    }
}
