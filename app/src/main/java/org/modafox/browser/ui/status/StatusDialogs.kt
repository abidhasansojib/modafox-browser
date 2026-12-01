package org.modafox.browser.ui.status

fun formatCompactCount(count: Long): String = when {
    count >= 1_000_000L -> "${count / 1_000_000L}M"
    count >= 1_000L -> "${count / 1_000L}k"
    else -> count.toString()
}
