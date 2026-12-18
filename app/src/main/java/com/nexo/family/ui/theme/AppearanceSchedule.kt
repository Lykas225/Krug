package com.nexo.family.ui.theme

/** Returns whether the current local minute belongs to the configured daytime interval. */
internal fun isDaytimeBySchedule(
    currentMinute: Int,
    dayStartMinute: Int,
    nightStartMinute: Int
): Boolean {
    val now = currentMinute.coerceIn(0, 1439)
    val dayStart = dayStartMinute.coerceIn(0, 1439)
    val nightStart = nightStartMinute.coerceIn(0, 1439)
    if (dayStart == nightStart) return true

    return if (dayStart < nightStart) {
        now >= dayStart && now < nightStart
    } else {
        now >= dayStart || now < nightStart
    }
}
