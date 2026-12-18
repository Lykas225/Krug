package com.nexo.family.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceScheduleTest {
    @Test
    fun daytimeUsesStartInclusiveAndNightStartExclusiveBoundaries() {
        assertFalse(isDaytimeBySchedule(6 * 60 + 59, 7 * 60, 20 * 60))
        assertTrue(isDaytimeBySchedule(7 * 60, 7 * 60, 20 * 60))
        assertTrue(isDaytimeBySchedule(19 * 60 + 59, 7 * 60, 20 * 60))
        assertFalse(isDaytimeBySchedule(20 * 60, 7 * 60, 20 * 60))
    }

    @Test
    fun daytimeIntervalCanCrossMidnight() {
        assertFalse(isDaytimeBySchedule(19 * 60, 20 * 60, 7 * 60))
        assertTrue(isDaytimeBySchedule(23 * 60, 20 * 60, 7 * 60))
        assertTrue(isDaytimeBySchedule(3 * 60, 20 * 60, 7 * 60))
        assertFalse(isDaytimeBySchedule(7 * 60, 20 * 60, 7 * 60))
    }

    @Test
    fun equalBoundariesResolveToDaytimeInsteadOfFlapping() {
        assertTrue(isDaytimeBySchedule(0, 420, 420))
        assertTrue(isDaytimeBySchedule(900, 420, 420))
    }
}
