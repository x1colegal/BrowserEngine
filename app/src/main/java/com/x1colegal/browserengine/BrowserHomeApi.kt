package com.x1colegal.browserengine

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import org.mozilla.geckoview.GeckoWebExecutor
import org.mozilla.geckoview.WebRequest
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

internal const val HOME_URL = "https://home.browserengine.x1colegal.com/"
private const val API_BASE = "https://api.browserengine.x1colegal.com"
private val CP1252 = Charset.forName("windows-1252")

internal class ApiStatus(val code: Int) : IOException("BrowserEngine API returned HTTP $code")

private fun apiExecutor(context: Context): GeckoWebExecutor {
    val runtimeTask = FutureTask { GeckoWebExecutor(BrowserRuntime.get(context.applicationContext)) }
    if (Looper.myLooper() == Looper.getMainLooper()) runtimeTask.run()
    else Handler(Looper.getMainLooper()).post(runtimeTask)
    return runtimeTask.get(12, TimeUnit.SECONDS)
}

private fun waitUntilBackoffExpires(
    backoffPrefs: android.content.SharedPreferences,
    path: String,
    untilMs: Long,
    onBackoff: ((Int) -> Unit)?
) {
    try {
        while (true) {
            val remainingMs = untilMs - System.currentTimeMillis()
            if (remainingMs <= 0L) break
            val remainingSec = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            onBackoff?.invoke(remainingSec)
            Thread.sleep(minOf(remainingMs, 1000L))
        }
        backoffPrefs.edit().remove(path).commit()
    } finally {
        onBackoff?.invoke(0)
    }
}

internal fun manifestVersionName(context: Context): String = runCatching {
    val pkg = context.packageName
    if (Build.VERSION.SDK_INT >= 33) {
        context.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0)).versionName
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(pkg, 0).versionName
    }
}.getOrNull()?.trim().orEmpty()

private fun apiRequest(
    context: Context,
    executor: GeckoWebExecutor,
    path: String,
    body: JSONObject? = null,
    headers: Map<String, String> = emptyMap(),
    onBackoff: ((Int) -> Unit)? = null
): JSONObject {
    val backoffPrefs = AppPrefs.get(context.applicationContext, "api_backoff")
    var backoffRounds = 0
    var violationRetries = 0
    while (true) {
        val now = System.currentTimeMillis()
        val savedUntil = backoffPrefs.getLong(path, 0L)
        if (savedUntil > now) {
            val cappedUntil = minOf(savedUntil, now + 60_000L)
            waitUntilBackoffExpires(backoffPrefs, path, cappedUntil, onBackoff)
        } else if (savedUntil > 0L) {
            backoffPrefs.edit().remove(path).apply()
        }
        val request = WebRequest.Builder(API_BASE + path)
            .header("Accept", "application/json; charset=windows-1252")
            .header("User-Agent", BrowserNetwork.agent(false))
        headers.forEach { (key, value) -> request.header(key, value) }
        if (body != null) {
            val payload = JSONObject(body.toString()).put("clientVersion", manifestVersionName(context))
            val bytes = payload.toString(2).toByteArray(CP1252)
            request.method("POST")
                .header("Content-Type", "application/json; charset=windows-1252")
                .body(ByteBuffer.allocateDirect(bytes.size).apply { put(bytes); flip() })
        }
        val response = try {
            BrowserNetwork.fetchBlocking(executor, request.build(), GeckoWebExecutor.FETCH_FLAGS_NO_REDIRECTS, 15_000L)
        } catch (error: TimeoutException) {
            throw IOException("BrowserEngine API timed out", error)
        }
        val input = response.body
        if (response.statusCode == 471 && violationRetries < 8) {
            input?.close()
            violationRetries++
            try {
                onBackoff?.invoke(1)
                Thread.sleep(1000L)
            } finally {
                onBackoff?.invoke(0)
            }
            continue
        }
        if (response.statusCode !in 200..299) {
            val parsedError = if (response.statusCode == 469 && input != null) {
                runCatching {
                    input.use { stream ->
                        val result = ByteArrayOutputStream()
                        val chunk = ByteArray(4096)
                        while (true) {
                            val count = stream.read(chunk)
                            if (count < 0) break
                            if (result.size() + count > 64 * 1024) break
                            result.write(chunk, 0, count)
                        }
                        JSONObject(String(result.toByteArray(), CP1252))
                    }
                }.getOrNull()
            } else {
                input?.close()
                null
            }
            if (response.statusCode == 469) ServerExperiments.recordVersionResponse(context, 469, parsedError)
            throw ApiStatus(response.statusCode)
        }
        val json = (input ?: throw IOException("Missing BrowserEngine API response body")).use {
            val result = ByteArrayOutputStream()
            val chunk = ByteArray(4096)
            while (true) {
                val count = it.read(chunk)
                if (count < 0) break
                if (result.size() + count > 512 * 1024) throw IOException("API response too large")
                result.write(chunk, 0, count)
            }
            JSONObject(String(result.toByteArray(), CP1252)).also { parsed ->
                ServerExperiments.recordVersionResponse(context, response.statusCode, parsed)
            }
        }
        val backoff = json.optInt("backoff", 0)
        if (backoff > 0 && backoffRounds < 4) {
            backoffRounds++
            val untilMs = System.currentTimeMillis() + minOf(backoff * 1000L, 60_000L)
            backoffPrefs.edit().putLong(path, untilMs).commit()
            waitUntilBackoffExpires(backoffPrefs, path, untilMs, onBackoff)
            continue
        }
        backoffPrefs.edit().remove(path).apply()
        return json
    }
}

internal object HomeImageLoader {
    private val cache = LruCache<String, ImageBitmap>(64)
    private val requests = mutableMapOf<String, Deferred<ImageBitmap?>>()
    private val imageScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val downloadSlots = Semaphore(6)

    fun cached(url: String): ImageBitmap? = cache.get(url)

    suspend fun load(executor: GeckoWebExecutor, url: String, sessionClient: HomeSessionClient): ImageBitmap? {
        val active = synchronized(requests) {
            cache.get(url)?.let { return it }
            requests[url]
        }
        if (active != null) return active.await()

        downloadSlots.acquire()
        var ownsSlot = true
        val request = try {
            synchronized(requests) {
                cache.get(url)?.let { return it }
                requests[url] ?: imageScope.async(start = CoroutineStart.LAZY) {
                    val image = fetch(executor, url, sessionClient)
                    if (image != null || !url.startsWith("$API_BASE/api/img/")) {
                        image
                    } else {
                        delay(500)
                        fetch(executor, url, sessionClient)
                    }
                }.also { pending ->
                    requests[url] = pending
                    ownsSlot = false
                    pending.invokeOnCompletion {
                        synchronized(requests) { requests.remove(url, pending) }
                        downloadSlots.release()
                    }
                    pending.start()
                }
            }
        } finally {
            if (ownsSlot) downloadSlots.release()
        }
        return request.await()
    }

    private fun fetch(executor: GeckoWebExecutor, url: String, sessionClient: HomeSessionClient): ImageBitmap? {
        cache.get(url)?.let { return it }
        if (url.toHttpUriOrNull() == null) return null
        val proxyImage = url.startsWith("$API_BASE/api/img/")
        fun logIssue(reason: String) {
            if (BuildConfig.DEBUG && proxyImage) {
                android.util.Log.d("BrowserHomeImage", reason)
            }
        }
        return runCatching {
            val response = if (proxyImage) {
                sessionClient.fetchServerImageResponse(url)
            } else {
                val request = WebRequest.Builder(url).header("User-Agent", BrowserNetwork.agent(false)).build()
                runCatching { BrowserNetwork.fetchBlocking(executor, request, timeoutMs = 10_000L) }.getOrNull()
            }
            if (response == null || response.statusCode !in 200..299 || response.body == null) {
                response?.body?.let { runCatching { it.close() } }
                logIssue("response status=${response?.statusCode ?: "none"}")
                return@runCatching null
            }
            val bytes = response.body!!.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    if (out.size() + n > 1024 * 1024) return@use null
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            } ?: run {
                logIssue("image exceeds the byte limit")
                return@runCatching null
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                logIssue("invalid image bounds bytes=${bytes.size}")
                return@runCatching null
            }
            var sample = 1
            while (bounds.outWidth / sample > 256 || bounds.outHeight / sample > 256) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()?.also {
                cache.put(url, it)
            } ?: run {
                logIssue("decode failed bytes=${bytes.size}")
                null
            }
        }.onFailure { logIssue("image read failed: ${it.javaClass.simpleName}") }.getOrNull()
    }
}

internal data class HomeCredentials(val id: String, val token: String, val expiry: Long)
internal data class WeatherLocationResult(val name: String, val display: String, val coords: String)

internal class HomeSessionClient(
    context: Context,
    private val executor: GeckoWebExecutor,
    private val useDynamicTabs: Boolean
) {
    private val appContext = context.applicationContext
    private val preferences = AppPrefs.get(appContext, "home_session")
    private val homeFeedLock = Mutex()

    fun savedWeatherLocation(): String = preferences.getString("weather_location", "").orEmpty()
    fun savedWeatherLabel(): String = preferences.getString("weather_label", "").orEmpty()

    private fun cachedSession(): HomeCredentials? {
        val cachedId = preferences.getString("id", null)
        val cachedToken = preferences.getString("token", null)
        val cachedExpiry = preferences.getLong("expires_at_epoch", 0)
        if (cachedId != null && cachedToken != null && cachedExpiry > System.currentTimeMillis() / 1000) {
            return HomeCredentials(cachedId, cachedToken, cachedExpiry)
        }
        return null
    }

    @Synchronized
    private fun getOrCreate(onBackoff: ((Int) -> Unit)? = null): HomeCredentials {
        cachedSession()?.let { return it }
        val created = apiRequest(appContext, executor, "/api/create/session", body = JSONObject(), onBackoff = onBackoff)
        val id = created.getString("id")
        val token = apiRequest(
            appContext,
            executor,
            "/api/generate/token",
            body = JSONObject().put("id", id),
            onBackoff = onBackoff
        )
        val bearer = token.getString("token")
        val expires = token.getLong("expires_at_epoch")
        if (!id.matches(Regex("[a-f0-9]{32}")) || !bearer.matches(Regex("[A-Za-z0-9_-]{43}"))) {
            throw IOException("Invalid HomeSession response")
        }
        preferences.edit()
            .putString("id", id)
            .putString("token", bearer)
            .putString("expires_at", token.getString("expires_at"))
            .putLong("expires_at_epoch", expires)
            .commit()
        return HomeCredentials(id, bearer, expires)
    }

    // Keep the lock through the blocking retry so a replacement Home load
    // cannot reuse the same session while its previous request is in backoff.
    suspend fun loadNativeHome(onBackoff: (Int) -> Unit): HomeFeedData =
        homeFeedLock.withLock { loadHomeFeed(onBackoff) }

    private fun loadHomeFeed(onBackoff: (Int) -> Unit): HomeFeedData {
        fun fetchWithSessionRefresh(): JSONObject {
            val session = getOrCreate(onBackoff)
            return try {
                fetchHomeFeed(session, onBackoff)
            } catch (error: ApiStatus) {
                if (error.code != 467 && error.code != 401) throw error
                clearSessionOnly(session)
                fetchHomeFeed(getOrCreate(onBackoff), onBackoff)
            }
        }

        val feed = try {
            fetchWithSessionRefresh()
        } catch (error: IOException) {
            if (error is ApiStatus) throw error
            fetchWithSessionRefresh()
        }
        return feed.homeFeedData(useDynamicTabs)
    }

    fun searchWeatherLocations(query: String): List<WeatherLocationResult> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()
        val session = getOrCreate()
        val body = JSONObject().put("id", session.id).put("token", session.token).put("query", clean)
        val response = try {
            apiRequest(appContext, executor, "/api/weather/search", body)
        } catch (error: ApiStatus) {
            if (error.code != 467 && error.code != 401) throw error
            clearSessionOnly(session)
            val fresh = getOrCreate()
            apiRequest(appContext, executor, "/api/weather/search", JSONObject().put("id", fresh.id).put("token", fresh.token).put("query", clean))
        }
        val array = response.optJSONArray("results") ?: return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val display = obj.optString("display").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val coords = obj.optString("coords").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            WeatherLocationResult(obj.optString("name", display), display, coords)
        }
    }

    fun updateWeather(location: String, label: String? = null, onBackoff: ((Int) -> Unit)? = null): WeatherInfo {
        val clean = location.trim()
        if (clean.isEmpty()) throw IOException("Location required")
        val cleanLabel = label?.trim()?.takeIf { it.isNotEmpty() }
        val session = getOrCreate(onBackoff)
        val response = try {
            postWeather(session, clean, cleanLabel, onBackoff)
        } catch (error: ApiStatus) {
            if (error.code != 467 && error.code != 401) throw error
            clearSessionOnly(session)
            postWeather(getOrCreate(onBackoff), clean, cleanLabel, onBackoff)
        }
        preferences.edit()
            .putString("weather_location", clean)
            .putString("weather_label", cleanLabel ?: clean)
            .apply()
        return response.getJSONObject("weather").toWeatherInfo()
            ?: throw IOException("Invalid weather response")
    }

    @Synchronized
    private fun clearSessionOnly(session: HomeCredentials) {
        if (preferences.getString("id", null) != session.id ||
            preferences.getString("token", null) != session.token
        ) return
        preferences.edit()
            .remove("id")
            .remove("token")
            .remove("expires_at")
            .remove("expires_at_epoch")
            .commit()
    }

    fun fetchServerImageResponse(url: String): org.mozilla.geckoview.WebResponse? {
        fun postImage(session: HomeCredentials): org.mozilla.geckoview.WebResponse? {
            val bytes = JSONObject()
                .put("id", session.id)
                .put("token", session.token)
                .put("clientVersion", manifestVersionName(appContext))
                .toString(2)
                .toByteArray(CP1252)
            val request = WebRequest.Builder(url)
                .method("POST")
                .header("Accept", "image/*")
                .header("User-Agent", BrowserNetwork.agent(false))
                .header("Content-Type", "application/json; charset=windows-1252")
                .body(ByteBuffer.allocateDirect(bytes.size).apply { put(bytes); flip() })
                .build()
            return runCatching {
                BrowserNetwork.fetchBlocking(executor, request, GeckoWebExecutor.FETCH_FLAGS_NO_REDIRECTS, 10_000L)
            }.getOrNull()
        }
        val session = getOrCreate()
        val first = postImage(session) ?: return null
        if (first.statusCode == 467 || first.statusCode == 401) {
            first.body?.let { runCatching { it.close() } }
            clearSessionOnly(session)
            return postImage(getOrCreate())
        }
        return first
    }

    private fun fetchHomeFeed(session: HomeCredentials, onBackoff: ((Int) -> Unit)? = null) = apiRequest(
        appContext,
        executor,
        "/api/home",
        JSONObject().put("id", session.id).put("token", session.token),
        onBackoff = onBackoff
    )

    private fun postWeather(
        session: HomeCredentials, location: String, label: String?, onBackoff: ((Int) -> Unit)?
    ) = apiRequest(
        appContext,
        executor,
        "/api/weather",
        JSONObject().put("id", session.id).put("token", session.token).put("location", location).apply {
            if (label != null) put("label", label)
        },
        onBackoff = onBackoff
    )
}

internal enum class ServerExperiment(val key: String) {
    NATIVE_HOME("native_home"),
    CERTIFICATE_DETAILS("certificate_details"),
    CERTIFICATE_WARNING("certificate_warning"),
    FORWARD_NAVIGATION("forward_navigation"),
    COMPACT_TAB_CARDS("compact_tab_cards"),
    INCOGNITO_MODE("incognito_mode"),
    ENHANCED_DOWNLOADS("enhanced_downloads"),
    CONNECTION_INFO_ICON("connection_info_icon"),
    WEATHER_LOADING_PLACEHOLDER("weather_loading_placeholder"),
    WEATHER_DETAILS("weather_details"),
    TAB_THUMBNAILS("tab_thumbnails"),
    CONTEXT_MENU_ACTIONS("context_menu_actions"),
    HOME_TABS("home_tabs"),
    PULL_TO_REFRESH("pull_to_refresh"),
    CONNECTION_INFO_START("connection_info_start")
}

internal class UnknownServerExperimentException(unknownKeys: List<String>) :
    RuntimeException("Unrecognized server experiments: ${unknownKeys.joinToString()}")

internal data class HomeTabConfig(val uiName: String, val internalName: String)

internal object ServerExperiments {
    const val FLAGS = "pending_flags"
    const val PROMPTED = "prompted"
    const val LAST_CHECK = "last_check"
    const val LAST_VERSION_CODE = "last_version_code"
    const val DISCONTINUED_VERSION = "discontinued_version"
    const val DEPRECATED_VERSION = "deprecated_version"
    private const val SUPPRESS_DEPRECATED_FOREVER = "suppress_deprecated_forever"
    private const val SUPPRESS_DEPRECATED_VERSION = "suppress_deprecated_version"
    private const val LEGACY_LINK = "legacy_link"
    private const val MODERN_LINK = "modern_link"
    private const val CHECK_INTERVAL_MINUTES = 30L
    private val fetchLock = Any()

    fun preferences(context: Context) = AppPrefs.get(context, "server_experiments")

    fun isDiscontinued(context: Context): Boolean =
        preferences(context).getString(DISCONTINUED_VERSION, null) == manifestVersionName(context)

    fun isDeprecated(context: Context): Boolean =
        !isDiscontinued(context) &&
            preferences(context).getString(DEPRECATED_VERSION, null) == manifestVersionName(context)

    fun shouldShowDeprecatedPrompt(context: Context): Boolean {
        if (!isDeprecated(context)) return false
        val settings = preferences(context)
        if (settings.getBoolean(SUPPRESS_DEPRECATED_FOREVER, false)) return false
        return settings.getString(SUPPRESS_DEPRECATED_VERSION, null) != manifestVersionName(context)
    }

    fun suppressDeprecatedForCurrentVersion(context: Context) {
        preferences(context).edit().putString(SUPPRESS_DEPRECATED_VERSION, manifestVersionName(context)).apply()
    }

    fun suppressDeprecatedForever(context: Context) {
        preferences(context).edit().putBoolean(SUPPRESS_DEPRECATED_FOREVER, true).apply()
    }

    internal fun updateApkUrl(context: Context): String? {
        val key = if (BuildConfig.FLAVOR == "legacy") LEGACY_LINK else MODERN_LINK
        return preferences(context).getString(key, null)?.trim()?.takeIf { it.toHttpUriOrNull() != null }
    }

    internal fun recordVersionResponse(context: Context, statusCode: Int, json: JSONObject? = null) {
        val editor = preferences(context).edit()
        if (json != null) {
            json.optString(LEGACY_LINK).trim().takeIf { it.toHttpUriOrNull() != null }?.let {
                editor.putString(LEGACY_LINK, it)
            }
            json.optString(MODERN_LINK).trim().takeIf { it.toHttpUriOrNull() != null }?.let {
                editor.putString(MODERN_LINK, it)
            }
        }
        val currentVersion = manifestVersionName(context)
        if (statusCode == 469) {
            editor.putString(DISCONTINUED_VERSION, currentVersion)
                .remove(DEPRECATED_VERSION)
                .apply()
            return
        }
        if (json != null) {
            editor.remove(DISCONTINUED_VERSION)
            if (json.optBoolean("version_deprecated", false)) {
                editor.putString(DEPRECATED_VERSION, currentVersion)
            } else {
                editor.remove(DEPRECATED_VERSION)
            }
            editor.apply()
        }
    }

    private var processFlags: Set<String>? = null

    @Synchronized
    fun activeForProcess(context: Context): Set<String> {
        processFlags?.let { return it }
        val flags = if (preferences(context).getBoolean(PROMPTED, false)) pending(context) else emptySet()
        return flags.also { processFlags = it }
    }

    fun pending(context: Context): Set<String> =
        preferences(context).getStringSet(FLAGS, emptySet()).orEmpty().toSet()

    fun fetch(
        context: Context,
        onlyIfDue: Boolean = false,
        onBackoff: ((Int) -> Unit)? = null
    ) = synchronized(fetchLock) {
        val settings = preferences(context)
        val versionUpdated = settings.getInt(LAST_VERSION_CODE, -1) != BuildConfig.VERSION_CODE
        if (onlyIfDue && !versionUpdated) {
            val lastCheck = settings.getLong(LAST_CHECK, 0)
            val elapsed = System.currentTimeMillis() - lastCheck
            if (lastCheck > 0 && elapsed in 0 until TimeUnit.MINUTES.toMillis(CHECK_INTERVAL_MINUTES)) {
                return@synchronized
            }
        }
        val executor = apiExecutor(context)
        val token = settings.getString("permanent_token", null) ?: run {
            val generated = apiRequest(
                context,
                executor,
                "/server/experiments/gen/token",
                body = JSONObject(),
                onBackoff = onBackoff
            ).getString("token")
            if (!generated.matches(Regex("[a-f0-9]{64}"))) throw IOException("Invalid experiment token")
            if (!settings.edit().putString("permanent_token", generated).commit()) {
                throw IOException("Could not save experiment token")
            }
            generated
        }
        val request = JSONObject().put("token", token)
        val response = apiRequest(context, executor, "/server/experiments/get", request, onBackoff = onBackoff)
        val flags = response.getJSONObject("experiment_flags")
        val knownKeys = ServerExperiment.entries.map { it.key }.toSet()
        val unknownKeys = flags.keys().asSequence().filter { it !in knownKeys }.toList()
        if (unknownKeys.isNotEmpty()) {
            val error = UnknownServerExperimentException(unknownKeys)
            android.os.Handler(android.os.Looper.getMainLooper()).post { throw error }
            throw error
        }
        val enabled = ServerExperiment.entries.filter { flags.opt(it.key) == true }.map { it.key }.toSet()
        settings.edit()
            .remove("home_tabs")
            .putStringSet(FLAGS, enabled)
            .putLong(LAST_CHECK, System.currentTimeMillis())
            .putInt(LAST_VERSION_CODE, BuildConfig.VERSION_CODE)
            .apply()
    }

    fun schedule(context: Context) {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request = PeriodicWorkRequestBuilder<ServerExperimentsWorker>(CHECK_INTERVAL_MINUTES, TimeUnit.MINUTES)
            .setConstraints(constraints).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "browserengine-server-experiments", ExistingPeriodicWorkPolicy.KEEP, request
        )
    }
}

class ServerExperimentsWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result = try {
        ServerExperiments.fetch(applicationContext, onlyIfDue = true)
        Result.success()
    } catch (error: ApiStatus) {
        if (error.code >= 500) Result.retry() else Result.failure()
    } catch (_: Exception) {
        Result.retry()
    }
}
