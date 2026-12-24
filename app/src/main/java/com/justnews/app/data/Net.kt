package com.justnews.app.data

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.CookieJar
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

class HttpResult(
    val code: Int,
    val bytes: ByteArray?,
    val etag: String?,
    val modified: String?,
    val finalUrl: String,
    val contentType: String?,
)

/**
 * The one HTTP client of the app. It is built for privacy: HTTPS only, no cookies, no referrer, no
 * app-identifying user agent, and it talks only to addresses the user subscribed to.
 */
object Net {
    /** Looks like an ordinary mobile browser, so the app is not singled out. */
    const val USER_AGENT = "Mozilla/5.0 (Android 14; Mobile; rv:128.0) Gecko/128.0 Firefox/128.0"
    const val MAX_FEED_BYTES = 4L * 1024 * 1024
    const val MAX_PAGE_BYTES = 3L * 1024 * 1024

    private val anonymous = Interceptor { chain ->
        chain.proceed(
            chain.request().newBuilder()
                .header("User-Agent", USER_AGENT)
                .removeHeader("Referer")
                .build(),
        )
    }

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(CookieJar.NO_COOKIES)
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .dispatcher(Dispatcher().apply {
                maxRequests = 64
                maxRequestsPerHost = 8
            })
            .connectionPool(ConnectionPool(10, 2, TimeUnit.MINUTES))
            .addInterceptor(anonymous)
            .build()
    }

    /** Downloads [url], sending the validators of the last copy so an unchanged feed costs almost nothing. */
    suspend fun get(
        url: String,
        etag: String? = null,
        modified: String? = null,
        accept: String = "application/rss+xml, application/atom+xml, application/xml;q=0.9, text/xml;q=0.8, */*;q=0.5",
        maxBytes: Long = MAX_FEED_BYTES,
    ): HttpResult {
        val req = Request.Builder().url(url).header("Accept", accept)
        if (!etag.isNullOrBlank()) req.header("If-None-Match", etag)
        if (!modified.isNullOrBlank()) req.header("If-Modified-Since", modified)
        client.newCall(req.build()).await().use { res ->
            val code = res.code
            val body = if (code in 200..299) {
                val b = res.body
                val declared = b.contentLength()
                if (declared > maxBytes) throw IOException("Too large")
                val stream = b.byteStream()
                val out = java.io.ByteArrayOutputStream(if (declared in 1..maxBytes) declared.toInt() else 64 * 1024)
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val n = stream.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) throw IOException("Too large")
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            } else null
            return HttpResult(
                code = code,
                bytes = body,
                etag = res.header("ETag"),
                modified = res.header("Last-Modified"),
                finalUrl = res.request.url.toString(),
                contentType = res.header("Content-Type"),
            )
        }
    }
}

/** The start of a web page, read only until its preview picture is declared or the page head ends. */
suspend fun Net.pageTop(url: String, maxBytes: Int = 448 * 1024, wholeHead: Boolean = false): String? {
    val req = Request.Builder().url(url).header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.5").build()
    client.newCall(req).await().use { res ->
        if (!res.isSuccessful) return null
        val type = res.header("Content-Type").orEmpty()
        if (type.isNotEmpty() && !type.contains("html", ignoreCase = true)) return null
        val stream = res.body.byteStream()
        val bytes = java.io.ByteArrayOutputStream(64 * 1024)
        val lower = StringBuilder()
        val buf = ByteArray(16 * 1024)
        while (bytes.size() < maxBytes) {
            val n = stream.read(buf)
            if (n < 0) break
            bytes.write(buf, 0, n)
            val from = (lower.length - 600).coerceAtLeast(0)
            lower.append(String(buf, 0, n, Charsets.ISO_8859_1).lowercase())
            val tail = lower.substring(from)
            if (if (wholeHead) tail.contains("</head>") else ImageFinder.headComplete(tail)) break
        }
        return String(bytes.toByteArray(), Charsets.UTF_8)
    }
}

/** Downloads a small file (a logo): its bytes and type, or null. */
suspend fun Net.small(url: String, maxBytes: Long = 512 * 1024): Pair<ByteArray, String?>? = try {
    val r = get(url, accept = "image/avif,image/webp,image/png,image/*;q=0.8,*/*;q=0.5", maxBytes = maxBytes)
    if (r.code in 200..299 && r.bytes != null) r.bytes to r.contentType else null
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (!cont.isCancelled) cont.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            cont.resume(response) { _, _, _ -> response.close() }
        }
    })
}
