package org.modafox.browser.downloads

import android.content.Context
import org.modafox.browser.util.formatFileSize

object DownloadLog {
    const val GLOBAL_ID = -1
    const val enabled: Boolean = false

    fun init(context: Context) = Unit
    fun deleteItemLog(id: Int) = Unit
    fun observe(previous: DownloadItem?, next: DownloadItem) = Unit
    inline fun d(id: Int, category: String, message: () -> String) = Unit
    inline fun i(id: Int, category: String, message: () -> String) = Unit
    inline fun w(id: Int, category: String, message: () -> String) = Unit
    inline fun e(id: Int, category: String, message: () -> String) = Unit
    inline fun section(id: Int, title: String, details: () -> List<Pair<String, Any?>>) = Unit
    fun error(id: Int, category: String, message: String, throwable: Throwable) = Unit

    fun formatBytes(bytes: Long): String =
        if (bytes < 0L) "unknown" else "${formatFileSize(bytes)} ($bytes B)"

    fun formatTime(millis: Long): String = millis.toString()
    fun describe(item: DownloadItem): List<Pair<String, Any?>> = emptyList()
}
