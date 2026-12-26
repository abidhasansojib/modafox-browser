package org.modafox.browser.sync

import mozilla.appservices.init_rust_components.initialize as initializeRustComponents
import mozilla.appservices.viaduct.RustHttpConfig
import mozilla.components.concept.fetch.Client
import mozilla.components.concept.fetch.MutableHeaders
import mozilla.components.concept.fetch.Request
import mozilla.components.concept.fetch.Response
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

internal object SyncViaductClient {

    private val initialized = AtomicBoolean(false)

    private val baseOkHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun ensureInitialized() {
        if (initialized.compareAndSet(false, true)) {
            initializeRustComponents()
            RustHttpConfig.setClient(lazy { OkHttpFetchClient(baseOkHttp) })
        }
    }

    fun okHttpClient(): OkHttpClient = baseOkHttp
}

private class OkHttpFetchClient(
    private val baseClient: OkHttpClient
) : Client() {

    @Throws(IOException::class)
    override fun fetch(request: Request): Response {
        val followRedirects = request.redirect == Request.Redirect.FOLLOW
        val connectTimeout = request.connectTimeout
        val readTimeout = request.readTimeout

        val client = if (followRedirects && connectTimeout == null && readTimeout == null) {
            baseClient
        } else {
            baseClient.newBuilder().apply {
                followRedirects(followRedirects)
                followSslRedirects(followRedirects)
                if (connectTimeout != null) connectTimeout(connectTimeout.first, connectTimeout.second)
                if (readTimeout != null) readTimeout(readTimeout.first, readTimeout.second)
            }.build()
        }

        val method = request.method.name
        val contentType = request.headers?.get("Content-Type")?.toMediaTypeOrNull()
        val bodyBytes = request.body?.useStream { it.readBytes() }
        val okBody = when (request.method) {
            Request.Method.GET, Request.Method.HEAD -> null
            Request.Method.POST, Request.Method.PUT, Request.Method.DELETE -> {
                val bytes = bodyBytes ?: ByteArray(0)
                if (request.method == Request.Method.DELETE && bodyBytes == null) {
                    null
                } else {
                    bytes.toRequestBody(contentType)
                }
            }
            else -> bodyBytes?.toRequestBody(contentType)
        }

        val okReqBuilder = okhttp3.Request.Builder()
            .url(request.url)
            .method(method, okBody)

        request.headers?.forEach { header ->
            okReqBuilder.addHeader(header.name, header.value)
        }

        val okResponse = client.newCall(okReqBuilder.build()).execute()
        val responseHeaders = MutableHeaders()
        for (i in 0 until okResponse.headers.size) {
            responseHeaders.append(okResponse.headers.name(i), okResponse.headers.value(i))
        }
        val responseBody = Response.Body(okResponse.body.byteStream())

        return Response(
            url = okResponse.request.url.toString(),
            status = okResponse.code,
            headers = responseHeaders,
            body = responseBody
        )
    }
}
