package com.nexo.family.viewmodel

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineGameSnapshotOrderTest {
    @Test
    fun acceptsNewerSnapshot() {
        assertTrue(
            isOnlineGameSnapshotAtLeastAsRecent(
                "2026-12-18T02:00:00Z",
                "2026-12-18T01:59:59Z"
            )
        )
    }

    @Test
    fun rejectsOlderSnapshot() {
        assertFalse(
            isOnlineGameSnapshotAtLeastAsRecent(
                "2026-12-18T01:59:59Z",
                "2026-12-18T02:00:00Z"
            )
        )
    }

    @Test
    fun comparesDifferentUtcOffsetsByInstant() {
        assertTrue(
            isOnlineGameSnapshotAtLeastAsRecent(
                "2026-12-18T04:00:00+02:00",
                "2026-12-18T01:59:59Z"
            )
        )
        assertFalse(
            isOnlineGameSnapshotAtLeastAsRecent(
                "2026-12-18T02:00:00+02:00",
                "2026-12-18T01:00:01Z"
            )
        )
    }

    @Test
    fun acceptsEqualInstants() {
        assertTrue(
            isOnlineGameSnapshotAtLeastAsRecent(
                "2026-12-18T02:00:00+02:00",
                "2026-12-18T00:00:00Z"
            )
        )
    }

    @Test
    fun missingCurrentTimestampAllowsInitialSnapshotButMissingIncomingIsRejected() {
        assertTrue(isOnlineGameSnapshotAtLeastAsRecent("2026-12-18T02:00:00Z", null))
        assertFalse(isOnlineGameSnapshotAtLeastAsRecent("", "2026-12-18T02:00:00Z"))
    }

    @Test
    fun malformedTimestampIsRejected() {
        assertFalse(isOnlineGameSnapshotAtLeastAsRecent("not-a-timestamp", "2026-12-18T02:00:00Z"))
        assertFalse(isOnlineGameSnapshotAtLeastAsRecent("2026-12-18T02:00:00Z", "not-a-timestamp"))
    }
}
