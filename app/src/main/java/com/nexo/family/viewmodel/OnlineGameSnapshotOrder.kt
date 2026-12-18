package com.nexo.family.viewmodel

import java.time.Instant

/**
 * Returns true when the incoming Supabase snapshot is not older than the current one.
 * Parse instants instead of comparing ISO strings: timestamps may carry different UTC offsets.
 */
internal fun isOnlineGameSnapshotAtLeastAsRecent(
    incomingUpdatedAt: String,
    currentUpdatedAt: String?
): Boolean {
    if (currentUpdatedAt.isNullOrBlank()) return true
    if (incomingUpdatedAt.isBlank()) return false

    val incoming = runCatching { Instant.parse(incomingUpdatedAt) }.getOrNull() ?: return false
    val current = runCatching { Instant.parse(currentUpdatedAt) }.getOrNull() ?: return false
    return !incoming.isBefore(current)
}
