package org.modafox.browser.tabs

object InactiveTabsPolicy {
    const val PREF_DELETE_INACTIVE_TABS = "delete_inactive_tabs"
    const val NEVER = "never"
    const val AFTER_1_DAY = "1_day"
    const val AFTER_1_WEEK = "1_week"
    const val AFTER_1_MONTH = "1_month"
    const val DEFAULT = NEVER

    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

    fun normalize(value: String?): String = when (value) {
        NEVER, AFTER_1_DAY, AFTER_1_WEEK, AFTER_1_MONTH -> value
        else -> DEFAULT
    }

    fun thresholdMillis(value: String?): Long = when (normalize(value)) {
        AFTER_1_DAY -> DAY_MILLIS
        AFTER_1_WEEK -> 7L * DAY_MILLIS
        AFTER_1_MONTH -> 30L * DAY_MILLIS
        else -> Long.MAX_VALUE
    }
}

object TabSuspendPolicy {
    const val PREF_SUSPEND_INACTIVE_TABS = "suspend_inactive_tabs"
    const val NEVER = "never"
    const val AFTER_15_MIN = "15_min"
    const val AFTER_1_HOUR = "1_hour"
    const val AFTER_6_HOURS = "6_hours"
    const val AFTER_1_DAY = "1_day"
    const val DEFAULT = AFTER_6_HOURS

    private const val MINUTE_MILLIS = 60L * 1000L
    private const val HOUR_MILLIS = 60L * MINUTE_MILLIS
    private const val DAY_MILLIS = 24L * HOUR_MILLIS

    fun normalize(value: String?): String = when (value) {
        NEVER, AFTER_15_MIN, AFTER_1_HOUR, AFTER_6_HOURS, AFTER_1_DAY -> value
        else -> DEFAULT
    }

    fun thresholdMillis(value: String?): Long = when (normalize(value)) {
        AFTER_15_MIN -> 15L * MINUTE_MILLIS
        AFTER_1_HOUR -> HOUR_MILLIS
        AFTER_6_HOURS -> 6L * HOUR_MILLIS
        AFTER_1_DAY -> DAY_MILLIS
        else -> Long.MAX_VALUE
    }
}
