package com.x1colegal.browserengine

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.upstream.BaseDataSource
import com.google.android.exoplayer2.upstream.DataSource
import com.google.android.exoplayer2.upstream.DataSpec
import com.google.android.exoplayer2.upstream.DefaultDataSource
import org.mozilla.geckoview.GeckoWebExecutor
import org.mozilla.geckoview.WebRequest
import org.mozilla.geckoview.WebResponse
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.util.concurrent.TimeoutException

private const val RANGE_BYTES = 8L * 1024 * 1024
private const val UNKNOWN_LENGTH = -1L
private val CONTENT_RANGE = Regex("""bytes (\d+)-(\d+)/(\d+|\*)""", RegexOption.IGNORE_CASE)

internal class MediaRangeRequiredException :
    IOException("This media server must support HTTP byte ranges for large files")

internal class MediaAuthRequiredException(val host: String, val realm: String = "") :
    IOException("Authentication required for $host")

internal fun basicAuthHeader(context: Context, host: String?, refererHost: String? = null): String? {
    val prefs = AppPrefs.get(context, "http_auth")
    val candidates = listOfNotNull(host, refererHost?.takeIf { it != host })
    for (candidate in candidates) {
        val user = prefs.getString("${candidate}_user", null) ?: continue
        val pass = prefs.getString("${candidate}_pass", null) ?: continue
        if (user.isEmpty() && pass.isEmpty()) continue
        val token = Base64.encodeToString("$user:$pass".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return "Basic $token"
    }
    return null
}

@Suppress("DEPRECATION")
internal fun geckoPlaybackDataSource(
    context: Context,
    executor: GeckoWebExecutor,
    userAgent: String,
    referer: String?,
    onResponse: ((WebResponse) -> Unit)? = null
): DataSource.Factory = DefaultDataSource.Factory(context) {
    GeckoMediaDataSource(context.applicationContext, executor, userAgent, referer, onResponse)
}

@Suppress("DEPRECATION")
internal class GeckoMediaDataSource(
    private val context: Context,
    private val executor: GeckoWebExecutor,
    private val userAgent: String,
    private val referer: String?,
    private val onResponse: ((WebResponse) -> Unit)? = null
) : BaseDataSource(true) {
    private var spec: DataSpec? = null
    private var resolvedUri: Uri? = null
    private var responseHeaders: Map<String, List<String>> = emptyMap()
    private var stream: InputStream? = null
    private var position = 0L
    private var remaining = UNKNOWN_LENGTH
    private var chunkRemaining = 0L
    private var ranged = false
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        spec = dataSpec
        position = dataSpec.position
        remaining = dataSpec.length
        try {
            openChunk(dataSpec)
            opened = true
            transferStarted(dataSpec)
            return remaining
        } catch (error: Exception) {
            try {
                close()
            } catch (closeError: IOException) {
                error.addSuppressed(closeError)
            }
            throw error
        }
    }

    private fun openChunk(dataSpec: DataSpec) {
        val url = dataSpec.uri.toString()
        val target = url.toHttpUriOrNull() ?: throw IOException("Unsupported media URL")
        val request = WebRequest.Builder(url).method(dataSpec.httpMethodString)
        for ((key, value) in dataSpec.httpRequestHeaders) request.header(key, value)
        request.header("User-Agent", userAgent)
        request.header("Accept-Encoding", "identity")
        val hasAuthHeader = dataSpec.httpRequestHeaders.keys.any { it.equals("Authorization", ignoreCase = true) }
        val sameOriginRefererHost = referer?.toHttpUriOrNull()
            ?.takeIf { it.httpOriginKey() == target.httpOriginKey() }
            ?.httpHost
        val authHeader = if (!hasAuthHeader) {
            basicAuthHeader(context, target.httpHost, sameOriginRefererHost)
        } else null
        if (authHeader != null) request.header("Authorization", authHeader)
        referer?.toHttpUriOrNull()?.let { origin ->
            if (origin.httpOriginKey() == target.httpOriginKey()) {
                request.referrer(origin.buildUpon().fragment(null).build().toString())
            }
        }
        val rangeLength = if (remaining == UNKNOWN_LENGTH) RANGE_BYTES else minOf(RANGE_BYTES, remaining)
        val path = target.path.orEmpty()
        val isHlsResource = path.endsWith(".m3u8", ignoreCase = true) || path.endsWith(".ts", ignoreCase = true)
        val requestRange = !isHlsResource && dataSpec.httpMethod == DataSpec.HTTP_METHOD_GET && rangeLength > 0
        if (requestRange) request.header("Range", "bytes=$position-${position + rangeLength - 1}")
        dataSpec.httpBody?.let { body ->
            request.body(ByteBuffer.allocateDirect(body.size).apply { put(body); flip() })
        }

        var next = fetch(request.build())
        var status = next.statusCode
        var usedRange = requestRange
        if (status == 400 && requestRange && position == 0L) {
            android.util.Log.w("BrowserEngine", "Media HTTP 400 with Range for $url, retrying without Range")
            runCatching { next.body?.close() }
            val retryReq = WebRequest.Builder(url).method(dataSpec.httpMethodString)
            for ((key, value) in dataSpec.httpRequestHeaders) retryReq.header(key, value)
            retryReq.header("User-Agent", userAgent)
            retryReq.header("Accept-Encoding", "identity")
            if (authHeader != null) retryReq.header("Authorization", authHeader)
            referer?.toHttpUriOrNull()?.let { origin ->
                if (origin.httpOriginKey() == target.httpOriginKey()) {
                    retryReq.referrer(origin.buildUpon().fragment(null).build().toString())
                }
            }
            dataSpec.httpBody?.let { body ->
                retryReq.body(ByteBuffer.allocateDirect(body.size).apply { put(body); flip() })
            }
            next = fetch(retryReq.build())
            status = next.statusCode
            usedRange = false
        }
        onResponse?.invoke(next)
        if (resolvedUri == null) {
            resolvedUri = Uri.parse(next.uri)
            responseHeaders = next.headers.mapValues { listOf(it.value) }
        }
        stream = next.body
        when {
            status == 416 && next.header("Content-Range") == "bytes */$position" -> {
                remaining = 0
                chunkRemaining = 0
                closeChunk()
            }
            status == 401 -> {
                val wwwAuth = next.header("WWW-Authenticate").orEmpty()
                val realm = Regex("""realm="([^"]*)"""", RegexOption.IGNORE_CASE)
                    .find(wwwAuth)?.groupValues?.getOrNull(1).orEmpty()
                android.util.Log.w("BrowserEngine", "Media HTTP 401 for $url (host=${target.httpHost} realm=$realm)")
                throw MediaAuthRequiredException(target.httpHost ?: "site", realm)
            }
            status !in 200..299 -> {
                android.util.Log.w("BrowserEngine", "Media HTTP $status for $url (range=$usedRange pos=$position)")
                throw IOException("Media request returned HTTP $status")
            }
            dataSpec.httpMethod == DataSpec.HTTP_METHOD_HEAD || status == 204 || status == 205 -> {
                remaining = 0
                chunkRemaining = 0
                closeChunk()
            }
            status == 206 && usedRange -> {
                val contentRange = next.header("Content-Range")?.let(CONTENT_RANGE::matchEntire)
                    ?: throw IOException("Media response has an invalid byte range")
                val first = contentRange.groupValues[1].toLongOrNull()
                val last = contentRange.groupValues[2].toLongOrNull()
                val total = contentRange.groupValues[3].toLongOrNull()
                if (first != position || last == null || last < position ||
                    last - position >= rangeLength || total != null && last >= total
                ) throw IOException("Media response is outside the requested byte range")
                if (stream == null) throw IOException("Media response has no body")
                chunkRemaining = last - position + 1
                if (total != null) {
                    val available = total - position
                    remaining = if (remaining == UNKNOWN_LENGTH) available else minOf(remaining, available)
                }
                ranged = true
            }
            else -> openUnranged(next, allowLargeStream = isHlsResource)
        }
    }

    private fun openUnranged(next: WebResponse, allowLargeStream: Boolean = false) {
        if (ranged) throw IOException("The server stopped honoring media byte ranges")
        val input = stream ?: throw IOException("Media response has no body")
        val length = next.header("Content-Length")?.toLongOrNull()?.takeIf { it >= 0 }
        if (allowLargeStream) {
            if (length != null) {
                skipFully(input, position)
                val available = (length - position).coerceAtLeast(0)
                remaining = if (remaining == UNKNOWN_LENGTH) available else minOf(remaining, available)
                chunkRemaining = remaining
            } else {
                chunkRemaining = remaining
            }
            return
        }
        if (length != null && length > RANGE_BYTES || position > RANGE_BYTES) {
            throw MediaRangeRequiredException()
        }
        val size = if (length != null) {
            skipFully(input, position)
            length
        } else {
            val buffer = ByteArray(8192)
            val output = ByteArrayOutputStream()
            while (true) {
                if (Thread.currentThread().isInterrupted) throw java.io.InterruptedIOException()
                val count = input.read(buffer)
                if (count < 0) break
                if (output.size().toLong() + count > RANGE_BYTES) {
                    throw MediaRangeRequiredException()
                }
                output.write(buffer, 0, count)
            }
            val bytes = output.toByteArray()
            if (position > bytes.size) throw EOFException("Media position is past the end of the file")
            closeChunk()
            stream = ByteArrayInputStream(bytes, position.toInt(), bytes.size - position.toInt())
            bytes.size.toLong()
        }
        val available = (size - position).coerceAtLeast(0)
        remaining = if (remaining == UNKNOWN_LENGTH) available else minOf(remaining, available)
        chunkRemaining = remaining
    }

    private fun fetch(request: WebRequest): WebResponse = try {
        BrowserNetwork.fetchBlocking(executor, request, timeoutMs = 25_000L)
    } catch (error: TimeoutException) {
        throw IOException("Media request timed out", error)
    } catch (error: Exception) {
        throw IOException("Gecko media request failed", error)
    }

    private fun skipFully(input: InputStream, count: Long) {
        if (count == 0L) return
        val buffer = ByteArray(8192)
        var left = count
        while (left > 0) {
            if (Thread.currentThread().isInterrupted) throw java.io.InterruptedIOException()
            val read = input.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
            if (read < 0) throw EOFException("Media response ended before the requested position")
            left -= read
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        if (chunkRemaining == 0L && ranged) {
            closeChunk()
            openChunk(spec ?: throw IOException("Media data source is closed"))
        }
        if (remaining == 0L || chunkRemaining == 0L) return C.RESULT_END_OF_INPUT
        val requested = minOf(length.toLong(), chunkRemaining).toInt()
        val count = stream?.read(buffer, offset, requested) ?: C.RESULT_END_OF_INPUT
        if (count < 0) throw EOFException("Media response ended before the advertised length")
        if (count > 0) {
            position += count
            chunkRemaining -= count
            if (remaining != UNKNOWN_LENGTH) remaining -= count
            bytesTransferred(count)
            if (chunkRemaining == 0L) closeChunk()
        }
        return count
    }

    private fun WebResponse.header(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, true) }?.value

    override fun getUri(): Uri? = resolvedUri

    override fun getResponseHeaders(): Map<String, List<String>> = responseHeaders

    private fun closeChunk() {
        val input = stream
        stream = null
        input?.close()
    }

    override fun close() {
        try {
            closeChunk()
        } finally {
            spec = null
            resolvedUri = null
            responseHeaders = emptyMap()
            remaining = UNKNOWN_LENGTH
            chunkRemaining = 0
            ranged = false
            if (opened) {
                opened = false
                transferEnded()
            }
        }
    }
}
