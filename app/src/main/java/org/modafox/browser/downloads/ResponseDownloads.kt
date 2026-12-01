package org.modafox.browser.downloads

import android.content.Context
import android.widget.Toast
import org.modafox.browser.R
import org.modafox.browser.browser.MainActivity
import org.modafox.browser.browser.delegates.showDownloadDialogForBlob
import org.modafox.browser.browser.webview.ModaFoxGecko
import org.mozilla.geckoview.WebResponse

object ResponseDownloads {

    fun isInline(uri: String): Boolean =
        uri.startsWith("data:", true) || uri.startsWith("blob:", true)

    fun save(context: Context, response: WebResponse): Boolean {
        val body = response.body ?: return false
        fun header(name: String): String? = response.headers.entries.firstOrNull { it.key.equals(name, true) }?.value
        val mime = header("Content-Type")?.substringBefore(';')?.trim()?.takeIf { it.isNotEmpty() }
            ?: response.uri.takeIf { it.startsWith("data:", true) }
                ?.substringAfter(':')?.substringBefore(',')?.substringBefore(';')?.trim()?.takeIf { it.contains('/') }
        val source = if (isInline(response.uri)) "" else response.uri
        val filename = DownloadFilenameResolver.resolve(source, header("Content-Disposition"), mime)
        val appContext = context.applicationContext
        ModaFoxGecko.io.execute {
            val blob = runCatching { body.use { DownloadBlobStore.fromStream(appContext, it) } }.getOrNull()
            ModaFoxGecko.main.post {
                if (blob == null) {
                    Toast.makeText(appContext, R.string.download_response_failed, Toast.LENGTH_SHORT).show()
                } else if (context is MainActivity && !context.isFinishing && !context.isDestroyed) {
                    context.showDownloadDialogForBlob(blob, filename, mime ?: "application/octet-stream")
                } else {
                    ModaFoxDownloadManager.enqueueBlob(context, blob, filename, mime ?: "application/octet-stream")
                }
            }
        }
        return true
    }
}
