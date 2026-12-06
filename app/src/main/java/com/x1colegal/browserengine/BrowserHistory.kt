package com.x1colegal.browserengine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.RectF
import android.util.LruCache
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.GeckoWebExecutor
import org.mozilla.geckoview.WebRequest
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import com.caverock.androidsvg.SVG
import org.jsoup.Jsoup
import java.io.File
import java.security.MessageDigest
import java.util.UUID

internal enum class HistoryType { SITE, SEARCH }

internal data class HistoryEntry(
    val id: String,
    val type: HistoryType,
    val title: String,
    val url: String,
    val host: String,
    val timestamp: Long
)

internal class BrowserHistory private constructor(private val app: Context) {
    private val prefs = AppPrefs.get(app, "browser_history")
    private val faviconDir = app.filesDir.resolve("favicons")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val memoryCache = LruCache<String, ImageBitmap>(64)
    private val iconRequests = mutableSetOf<String>()
    private val diskIconLookups = mutableSetOf<String>()
    private val unavailableIcons = LruCache<String, Boolean>(64)
    private var iconGeneration = 0
    val entries = mutableStateListOf<HistoryEntry>()
    val icons = mutableStateMapOf<String, ImageBitmap>()
    private val suppressedDownloadUrls = mutableMapOf<String, Long>()

    private var clearedBeforeLoad = false

    init {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val records = runCatching { JSONArray(prefs.getString("entries", "[]")) }.getOrElse { JSONArray() }
                buildList(records.length()) {
                    repeat(records.length()) { index ->
                        val item = records.optJSONObject(index) ?: return@repeat
                        val id = item.optString("id").takeIf { it.isNotBlank() } ?: return@repeat
                        val type = runCatching { HistoryType.valueOf(item.optString("type")) }.getOrDefault(HistoryType.SITE)
                        val url = item.optString("url").takeIf { it.isNotBlank() } ?: return@repeat
                        val savedHost = item.optString("host")
                        val host = if (type == HistoryType.SITE) url.toHttpUriOrNull()?.httpHost?.lowercase() ?: savedHost
                        else savedHost
                        val title = item.optString("title").ifBlank { url }.let {
                            if (it == savedHost && host != savedHost) host else it
                        }
                        val timestamp = item.optLong("timestamp", 0L)
                        add(HistoryEntry(id, type, title, url, host, timestamp))
                    }
                }
            }
            if (!clearedBeforeLoad) {
                val cleaned = loaded.filterNot { it.url.contains("browserengine.exo", ignoreCase = true) }
                entries.addAll(cleaned)
                if (cleaned.size != loaded.size) save()
            }
        }
    }

    fun recordSearch(query: String, url: String, incognito: Boolean) {
        if (incognito) return
        val clean = query.trim()
        if (clean.isEmpty() || url.toHttpUriOrNull() == null) return
        addEntry(HistoryEntry(UUID.randomUUID().toString(), HistoryType.SEARCH, clean, url, "", System.currentTimeMillis()))
    }

    fun suppressDownloadUrl(url: String) {
        val now = System.currentTimeMillis()
        suppressedDownloadUrls[url] = now
        suppressedDownloadUrls.entries.removeAll { now - it.value > 10_000L }
        if (entries.removeAll { it.type == HistoryType.SITE && it.url == url }) {
            save()
        }
    }

    fun recordSite(url: String, title: String, executor: GeckoWebExecutor, incognito: Boolean) {
        if (incognito) return
        val suppressedAt = suppressedDownloadUrls[url]
        if (suppressedAt != null && System.currentTimeMillis() - suppressedAt <= 10_000L) return
        val uri = url.toHttpUriOrNull() ?: return
        val host = uri.httpHost?.lowercase().orEmpty()
        if (host.isBlank() || host == "browserengine.exo") return
        val displayTitle = title.trim().ifBlank { host }
        val existingIndex = entries.indexOfFirst { it.type == HistoryType.SITE && it.url == url }
        if (existingIndex == 0) {
            entries[0] = entries[0].copy(title = displayTitle, timestamp = System.currentTimeMillis())
            save()
        } else {
            if (existingIndex > 0) entries.removeAt(existingIndex)
            addEntry(HistoryEntry(UUID.randomUUID().toString(), HistoryType.SITE, displayTitle, url, host, System.currentTimeMillis()))
        }
        ensureFavicon(url, executor)
    }

    fun recordLocalFile(fileUri: String, title: String, incognito: Boolean) {
        if (incognito || fileUri.isBlank()) return
        val displayTitle = title.trim().ifBlank { fileUri.substringAfterLast('/').ifBlank { "Local file" } }
        val existingIndex = entries.indexOfFirst { it.type == HistoryType.SITE && it.url == fileUri }
        if (existingIndex == 0) {
            entries[0] = entries[0].copy(title = displayTitle, timestamp = System.currentTimeMillis())
            save()
        } else {
            if (existingIndex > 0) entries.removeAt(existingIndex)
            addEntry(HistoryEntry(UUID.randomUUID().toString(), HistoryType.SITE, displayTitle, fileUri, "", System.currentTimeMillis()))
        }
    }

    fun iconFor(url: String): ImageBitmap? {
        val origin = url.toHttpUriOrNull()?.httpOriginKey() ?: return null
        icons[origin]?.let { return it }
        memoryCache.get(origin)?.let {
            icons[origin] = it
            return it
        }
        if (diskIconLookups.add(origin)) {
            val file = faviconFile(origin)
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    if (!file.isFile) return@withContext null
                    runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
                }
                if (bmp != null) {
                    memoryCache.put(origin, bmp)
                    icons[origin] = bmp
                }
            }
        }
        return null
    }

    fun ensureFavicon(pageUrl: String, executor: GeckoWebExecutor) {
        val origin = pageUrl.toHttpUriOrNull()?.httpOriginKey() ?: return
        val requestKey = pageUrl.substringBefore('#')
        if (icons.containsKey(origin) || memoryCache.get(origin) != null ||
            unavailableIcons.get(requestKey) != null || !iconRequests.add(requestKey)
        ) return
        val generation = iconGeneration
        val file = faviconFile(origin)
        scope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    runCatching {
                        val cached = if (file.isFile) decodeIcon(file.readBytes()) else null
                        cached ?: downloadFavicon(requestKey, executor)
                    }.getOrNull()
                }
                if (generation != iconGeneration) return@launch
                if (bitmap == null) {
                    unavailableIcons.put(requestKey, true)
                    return@launch
                }
                val image = bitmap.asImageBitmap()
                memoryCache.put(origin, image)
                icons[origin] = image
                withContext(Dispatchers.IO) {
                    runCatching {
                        faviconDir.mkdirs()
                        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    }
                }
            } finally {
                iconRequests.remove(requestKey)
            }
        }
    }

    private fun downloadFavicon(pageUrl: String, executor: GeckoWebExecutor): Bitmap? {
        var target = pageUrl
        var document: org.jsoup.nodes.Document? = null
        val visited = mutableSetOf<String>()
        while (visited.size < 4 && visited.add(target)) {
            val (url, html) = fetchIconResource(target, executor, 512 * 1024, htmlDocument = true) ?: break
            val parsed = Jsoup.parse(html.inputStream(), null, url)
            document = parsed
            val refresh = parsed.select("meta[http-equiv]").firstOrNull {
                it.attr("http-equiv").equals("refresh", ignoreCase = true)
            }?.attr("content")
            val redirect = refresh?.let {
                META_REFRESH_URL.find(it)?.groupValues?.get(1)?.trim()?.trim('"', '\'')
            }?.let { runCatching { java.net.URI(parsed.baseUri()).resolve(it).toString() }.getOrNull() }
            if (redirect == null || !redirect.sameOriginAs(url)) break
            target = redirect
        }
        val finalUrl = document?.location()?.toHttpUriOrNull() ?: pageUrl.toHttpUriOrNull() ?: return null
        val declared = document?.let { page ->
            page.select("link[rel][href]").mapNotNull { link ->
                val rel = link.attr("rel").lowercase().split(Regex("\\s+"))
                val type = when {
                    "icon" in rel -> 0
                    "apple-touch-icon" in rel || "apple-touch-icon-precomposed" in rel -> 1
                    else -> return@mapNotNull null
                }
                val iconUrl = link.absUrl("href").takeIf { it.toHttpUriOrNull() != null }
                    ?: return@mapNotNull null
                val size = link.attr("sizes").substringBefore('x').toIntOrNull() ?: 48
                Triple(iconUrl, type, kotlin.math.abs(size - 48))
            }.sortedWith(compareBy({ it.second }, { it.third })).map { it.first }
        }.orEmpty()
        val fallback = finalUrl.buildUpon().encodedPath("/favicon.ico").clearQuery().fragment(null).build().toString()
        return (declared.distinct().take(6) + fallback).asSequence().distinct().mapNotNull { url ->
            val bytes = fetchIconResource(url, executor, 512 * 1024)?.second ?: return@mapNotNull null
            runCatching { decodeIcon(bytes) }.getOrNull()
        }.firstOrNull()
    }

    private fun fetchIconResource(
        url: String, executor: GeckoWebExecutor, limit: Int, htmlDocument: Boolean = false
    ): Pair<String, ByteArray>? = runCatching {
        val request = WebRequest.Builder(url).header("User-Agent", BrowserNetwork.agent(false)).build()
        val response = BrowserNetwork.fetchBlocking(executor, request, timeoutMs = 6_000L)
        val bytes = response.body?.use { input ->
            if (response.statusCode !in 200..299 &&
                !(htmlDocument && response.statusCode in listOf(401, 403))
            ) return@use null
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (out.size() < limit) {
                val count = input.read(buffer, 0, minOf(buffer.size, limit - out.size()))
                if (count < 0) return@use out.toByteArray()
                out.write(buffer, 0, count)
            }
            if (htmlDocument || input.read() == -1) out.toByteArray() else null
        } ?: return@runCatching null
        response.uri to bytes
    }.getOrNull()

    private fun decodeIcon(bytes: ByteArray): Bitmap? {
        fun decodeRaster(offset: Int, length: Int): Bitmap? {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, offset, length, options)
            if (options.outWidth <= 0 || options.outHeight <= 0) return null
            options.inJustDecodeBounds = false
            while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize.coerceAtLeast(1) > 128) {
                options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
            }
            return BitmapFactory.decodeByteArray(bytes, offset, length, options)
        }

        decodeRaster(0, bytes.size)?.let { return it }
        if (bytes.size >= 22 && bytes[0] == 0.toByte() && bytes[1] == 0.toByte() &&
            bytes[2] == 1.toByte() && bytes[3] == 0.toByte()
        ) {
            val ico = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val count = minOf(ico.getShort(4).toInt() and 0xffff, (bytes.size - 6) / 16)
            val entries = (0 until count).map { 6 + it * 16 }.sortedBy {
                kotlin.math.abs((bytes[it].toInt() and 0xff).takeIf { size -> size > 0 }?.minus(48) ?: 208)
            }
            for (entry in entries) {
                val length = ico.getInt(entry + 8)
                val offset = ico.getInt(entry + 12)
                if (length > 0 && offset >= 6 && offset <= bytes.size && length <= bytes.size - offset) {
                    decodeRaster(offset, length)?.let { return it }
                    decodeIconBitmap(ico, offset, length)?.let { return it }
                }
            }
        }
        if (!bytes.copyOfRange(0, minOf(bytes.size, 1024)).decodeToString().contains("<svg", ignoreCase = true)) {
            return null
        }
        val svg = SVG.getFromInputStream(bytes.inputStream())
        return Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).also {
            svg.renderToCanvas(Canvas(it), RectF(0f, 0f, 64f, 64f))
        }
    }

    private fun decodeIconBitmap(ico: ByteBuffer, offset: Int, length: Int): Bitmap? {
        if (length < 40) return null
        val headerSize = ico.getInt(offset)
        val width = ico.getInt(offset + 4)
        val height = ico.getInt(offset + 8) / 2
        val depth = ico.getShort(offset + 14).toInt()
        if (headerSize !in 40..length || width !in 1..256 || height !in 1..256 ||
            depth !in listOf(24, 32) || ico.getInt(offset + 16) != 0
        ) return null

        val bytesPerPixel = depth / 8
        val stride = (width * bytesPerPixel + 3) and 3.inv()
        if (stride * height > length - headerSize) return null
        val pixels = IntArray(width * height)
        var hasAlpha = false
        for (y in 0 until height) {
            val row = offset + headerSize + (height - 1 - y) * stride
            for (x in 0 until width) {
                val i = row + x * bytesPerPixel
                val alpha = if (depth == 32) ico.get(i + 3).toInt() and 0xff else 0
                hasAlpha = hasAlpha || alpha != 0
                pixels[y * width + x] = (alpha shl 24) or
                    ((ico.get(i + 2).toInt() and 0xff) shl 16) or
                    ((ico.get(i + 1).toInt() and 0xff) shl 8) or (ico.get(i).toInt() and 0xff)
            }
        }
        if (!hasAlpha) {
            val maskOffset = headerSize + stride * height
            val maskStride = ((width + 31) / 32) * 4
            val hasMask = length - maskOffset >= maskStride * height
            for (y in 0 until height) {
                val row = offset + maskOffset + (height - 1 - y) * maskStride
                for (x in 0 until width) {
                    val transparent = hasMask && (ico.get(row + x / 8).toInt() and (0x80 shr (x % 8))) != 0
                    if (!transparent) pixels[y * width + x] = pixels[y * width + x] or 0xff000000.toInt()
                }
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    fun remove(id: String) {
        entries.removeAll { it.id == id }
        save()
    }

    fun clear() {
        clearedBeforeLoad = true
        entries.clear()
        iconGeneration++
        save()
        scope.launch(Dispatchers.IO) {
            runCatching { faviconDir.deleteRecursively() }
            memoryCache.evictAll()
        }
        icons.clear()
        unavailableIcons.evictAll()
    }

    private fun addEntry(entry: HistoryEntry) {
        entries.add(0, entry)
        while (entries.size > MAX_ENTRIES) entries.removeAt(entries.lastIndex)
        save()
    }

    private fun faviconFile(host: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(host.toByteArray())
        val hex = digest.joinToString("") { "%02x".format(it) }
        return faviconDir.resolve("$hex.ico")
    }

    private fun save() {
        val snapshot = entries.toList()
        scope.launch(Dispatchers.Default) {
            val array = JSONArray()
            for (entry in snapshot) {
                array.put(
                    JSONObject()
                        .put("id", entry.id)
                        .put("type", entry.type.name)
                        .put("title", entry.title)
                        .put("url", entry.url)
                        .put("host", entry.host)
                        .put("timestamp", entry.timestamp)
                )
            }
            prefs.edit().putString("entries", array.toString(2)).apply()
        }
    }

    companion object {
        private const val MAX_ENTRIES = 300
        private val META_REFRESH_URL = Regex("""^\s*\d+(?:\.\d+)?\s*;\s*url\s*=\s*(.+)$""", RegexOption.IGNORE_CASE)
        private var instance: BrowserHistory? = null

        fun get(context: Context): BrowserHistory =
            instance ?: BrowserHistory(context.applicationContext).also { instance = it }
    }
}
