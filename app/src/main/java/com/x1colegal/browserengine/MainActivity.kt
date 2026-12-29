package com.x1colegal.browserengine

import android.app.PictureInPictureParams
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.inputmethod.CursorAnchorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.widget.ImageButton
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.content.Context
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.wrapContentSize
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.DefaultLoadControl
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.Tracks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.google.android.exoplayer2.MediaItem
import com.google.android.exoplayer2.PlaybackException
import com.google.android.exoplayer2.Player
import com.google.android.exoplayer2.source.DefaultMediaSourceFactory
import com.google.android.exoplayer2.ui.PlayerView
import org.json.JSONObject
import org.json.JSONArray
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoWebExecutor
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.MediaSession
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse
import androidx.compose.foundation.selection.toggleable
import androidx.core.view.doOnAttach
import android.net.Uri

class MainActivity : ComponentActivity() {
    private lateinit var browser: BrowserTabs
    private lateinit var experimentPreferences: SharedPreferences
    private var pendingDownloadPermissionCallback: ((Boolean) -> Unit)? = null
    private val storagePermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        pendingDownloadPermissionCallback?.invoke(granted)
        pendingDownloadPermissionCallback = null
    }
    private val uploadPickerLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        browser.filePicker.deliver(result.resultCode, result.data)
    }
    private var pendingExperiments by mutableStateOf<Set<String>>(emptySet())
    private lateinit var activeExperiments: Set<String>
    private var discontinued by mutableStateOf(false)
    private var deprecatedPrompt by mutableStateOf(false)
    private var deprecatedCheckedThisLaunch = false
    private var foregroundExperimentCheck: kotlinx.coroutines.Job? = null
    private val experimentListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == ServerExperiments.FLAGS) pendingExperiments = ServerExperiments.pending(this)
        if (key == ServerExperiments.DISCONTINUED_VERSION) discontinued = ServerExperiments.isDiscontinued(this)
        if (key == ServerExperiments.DEPRECATED_VERSION && !deprecatedCheckedThisLaunch &&
            ServerExperiments.shouldShowDeprecatedPrompt(this)
        ) {
            deprecatedCheckedThisLaunch = true
            deprecatedPrompt = true
        }
    }

    private var pictureInPicture by mutableStateOf(false)
    private var showOverlayPipDialog by mutableStateOf(false)
    private var pendingPipAfterOverlay = false
    private var previousOrientation: Int? = null
    private var nativePlayer: Player? = null
    private var pipAspect = Rational(16, 9)
    private val pipPlayerListener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            updatePipControls()
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updatePipControls()
        }
        override fun onAvailableCommandsChanged(availableCommands: Player.Commands) = updatePipControls()
    }
    private val pipControls = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!pictureInPicture || intent.action != PIP_CONTROL) return
            val command = PipCommand.entries.firstOrNull { it.name == intent.getStringExtra(PIP_COMMAND) } ?: return
            val tab = browser.current ?: return
            if (tab.media != null) nativePlayer?.let { command.run(it) }
            else {
                when (command) {
                    PipCommand.PLAY -> {
                        tab.sendWebPipAction("play", true)
                        tab.webMediaSession?.play()
                        updatePipControls()
                    }
                    PipCommand.PAUSE -> {
                        tab.sendWebPipAction("pause", false)
                        tab.webMediaSession?.pause()
                        updatePipControls()
                    }
                    else -> tab.webMediaSession?.let { command.run(it, tab.webFeatures) }
                }
            }
        }
    }

    private val supportsPip: Boolean
        get() = BuildConfig.FLAVOR != "legacy" &&
            Build.VERSION.SDK_INT >= 26 &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        experimentPreferences = ServerExperiments.preferences(this)
        pendingExperiments = ServerExperiments.pending(this)
        discontinued = ServerExperiments.isDiscontinued(this)
        if (ServerExperiments.shouldShowDeprecatedPrompt(this)) {
            deprecatedCheckedThisLaunch = true
            deprecatedPrompt = true
        }
        activeExperiments = ServerExperiments.activeForProcess(this)
        experimentPreferences.registerOnSharedPreferenceChangeListener(experimentListener)
        ServerExperiments.schedule(applicationContext)
        val restartState = AppPrefs.get(this, RESTART_PREFERENCES)
        val restartUrls = restartState.getString(RESTART_TABS, null)?.let { raw ->
            runCatching {
                val array = JSONArray(raw)
                List(array.length()) { array.getString(it) }
            }.getOrNull()
        }
        val restartSelected = restartState.getInt(RESTART_SELECTED_TAB, 0)
        if (restartState.contains(RESTART_TABS)) restartState.edit().clear().apply()
        browser = lastCustomNonConfigurationInstance as? BrowserTabs ?: BrowserTabs(
            applicationContext,
            restartUrls ?: savedInstanceState?.getStringArrayList("tabs")
                ?: arrayListOf(savedInstanceState?.getString("url").orEmpty()),
            if (restartUrls != null) restartSelected else savedInstanceState?.getInt("selectedTab") ?: 0,
            activeExperiments
        )
        browser.filePicker.launchPicker = { uploadPickerLauncher.launch(it) }
        browser.downloads.permissionRequester = { callback ->
            pendingDownloadPermissionCallback = callback
            storagePermissionLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        if (supportsPip) {
            pictureInPicture = isInPictureInPictureMode
            ContextCompat.registerReceiver(
                this, pipControls, IntentFilter(PIP_CONTROL), ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        if (savedInstanceState == null) {
            handleExternalIntent(intent)
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        applyStatusBarTheme(browser.dark)
        setContent {
            val dark = browser.dark
            LaunchedEffect(dark) { applyStatusBarTheme(dark) }
            val tab = browser.current
            LaunchedEffect(pictureInPicture, tab, tab?.webMediaSession, tab?.webPlaying, tab?.webFeatures) {
                updatePipControls()
            }
            val warningSettings = remember { AppPrefs.get(applicationContext, BROWSER_PREFERENCES) }
            var showLegacyWarning by rememberSaveable {
                mutableStateOf(BuildConfig.FLAVOR == "legacy" && Build.VERSION.SDK_INT >= 26 &&
                    !warningSettings.getBoolean("legacy_warning_dismissed", false))
            }
            if (showLegacyWarning && !discontinued) {
                MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                    LegacyBuildWarning(
                        onDismiss = { showLegacyWarning = false },
                        onDismissPermanently = {
                            warningSettings.edit().putBoolean("legacy_warning_dismissed", true).apply()
                            showLegacyWarning = false
                        }
                    )
                }
                return@setContent
            }
            BrowserScreen(
                browser, this, supportsPip, pictureInPicture, ::enterVideoPip,
                ::setNativePlayer, ::setVideoFullscreen, activeExperiments,
                pendingExperiments, discontinued, deprecatedPrompt, { deprecatedPrompt = false },
                ::restartBrowser, experimentPreferences
            )
            if (showOverlayPipDialog) {
                LaunchedEffect(Unit) {
                    browser.current?.session?.setActive(true)
                }
                MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                    AlertDialog(
                        onDismissRequest = {
                            showOverlayPipDialog = false
                            pendingPipAfterOverlay = false
                            PipSessionHost.keepPlayingForOverlay = false
                            experimentPreferences.edit().putBoolean("pending_pip_after_overlay", false).apply()
                        },
                        title = { Text("Overlay permission required") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "Picture-in-Picture will only open when \"Display over other apps\" (or \"Appear on top\") is enabled for BrowserEngine.",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    "How to enable:\n" +
                                        "1. Tap \"Go to Settings\"\n" +
                                        "2. Find \"Appear on top\" / \"Display over other apps\"\n" +
                                        "3. Turn it on for BrowserEngine\n" +
                                        "4. Return to BrowserEngine and PiP will open automatically",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                showOverlayPipDialog = false
                                pendingPipAfterOverlay = false
                                PipSessionHost.keepPlayingForOverlay = false
                                experimentPreferences.edit().putBoolean("pending_pip_after_overlay", false).apply()
                            }) {
                                Text("Cancel")
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showOverlayPipDialog = false
                                pendingPipAfterOverlay = true
                                PipSessionHost.keepPlayingForOverlay = true
                                experimentPreferences.edit().putBoolean("pending_pip_after_overlay", true).commit()
                                openOverlayPermissionSettings()
                            }) {
                                Text("Go to Settings")
                            }
                        }
                    )
                }
            }
        }
        PipSessionHost.onRequireOverlayPermission = {
            pendingPipAfterOverlay = true
            PipSessionHost.keepPlayingForOverlay = true
            experimentPreferences.edit().putBoolean("pending_pip_after_overlay", true).apply()
            showOverlayPipDialog = true
        }
    }

    private fun ensureOverlayPermissionForPip(): Boolean {
        if (Build.VERSION.SDK_INT < 29 || !PlatformPip.isSupported) return true
        if (android.provider.Settings.canDrawOverlays(this)) return true
        pendingPipAfterOverlay = true
        PipSessionHost.keepPlayingForOverlay = true
        experimentPreferences.edit().putBoolean("pending_pip_after_overlay", true).apply()
        showOverlayPipDialog = true
        return false
    }

    private fun openOverlayPermissionSettings() {
        val detailsIntent = Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(detailsIntent) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleExternalIntent(intent)
    }

    private fun resolveRealFilePath(uri: Uri): String? {
        if (uri.scheme.equals("file", ignoreCase = true)) return uri.path?.takeIf { it.isNotBlank() }
        if (android.provider.DocumentsContract.isDocumentUri(this, uri) &&
            uri.authority == "com.android.externalstorage.documents"
        ) {
            val docId = android.provider.DocumentsContract.getDocumentId(uri)
            val parts = docId.split(":", limit = 2)
            if (parts.size == 2 && parts[0].equals("primary", ignoreCase = true)) {
                return "/storage/emulated/0/${parts[1]}"
            }
        }
        runCatching {
            contentResolver.query(uri, arrayOf("_data"), null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex("_data")
                if (idx >= 0 && cursor.moveToFirst()) {
                    cursor.getString(idx)?.takeIf { it.startsWith("/") }?.let { return it }
                }
            }
        }
        val rawPath = uri.path.orEmpty()
        val emuIdx = rawPath.indexOf("/storage/emulated/")
        if (emuIdx >= 0) return rawPath.substring(emuIdx)
        val sdIdx = rawPath.indexOf("/sdcard/")
        if (sdIdx >= 0) return "/storage/emulated/0/" + rawPath.substring(sdIdx + "/sdcard/".length)
        return null
    }

    private fun handleExternalIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        val uriStr = uri.toString()
        val mime = intent.type?.takeIf { it.isNotBlank() && it != "*/*" }
            ?: runCatching { contentResolver.getType(uri) }.getOrNull()
            ?: BrowserNetwork.mediaMime(uriStr, null)
        val current = browser.current
        val targetTab = if (current != null && (current.nativeHome || (current.url.isEmpty() && current.media == null))) {
            current
        } else {
            browser.newTab().also { browser.select(it) }
        }
        val realPath = resolveRealFilePath(uri)
        val displayFileUri = if (realPath != null) "file://$realPath" else uriStr
        val isMedia = mime?.startsWith("video/", ignoreCase = true) == true ||
            mime?.startsWith("audio/", ignoreCase = true) == true ||
            BrowserNetwork.mediaMime(displayFileUri, mime) != null
        if (isMedia) {
            val playUri = if (realPath != null && java.io.File(realPath).canRead()) "file://$realPath" else uriStr
            targetTab.openMedia(MediaTarget(displayFileUri, mime, playUrl = playUri))
            return
        }
        if (uri.scheme.equals("http", ignoreCase = true) || uri.scheme.equals("https", ignoreCase = true)) {
            targetTab.navigate(uriStr)
            return
        }
        val bytes = runCatching { contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        if (bytes != null) {
            targetTab.openLocalHtml(bytes, displayFileUri)
        } else {
            targetTab.openLocalUri(displayFileUri)
        }
    }

    private fun restartBrowser() {
        val state = AppPrefs.get(this, RESTART_PREFERENCES)
        val urls = JSONArray().apply { browser.tabs.forEach { put(it.displayUrl) } }
        val saved = state.edit().putString(RESTART_TABS, urls.toString(2))
            .putInt(RESTART_SELECTED_TAB, browser.tabs.indexOf(browser.current)).commit()
        val flagsSaved = experimentPreferences.edit().putBoolean(ServerExperiments.PROMPTED, true).commit()
        if (!saved || !flagsSaved) {
            android.widget.Toast.makeText(this, "Couldn't save browser state", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        startActivity(Intent(this, RestartActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(RESTART_PREVIOUS_PID, android.os.Process.myPid()))
    }

    override fun onStart() {
        super.onStart()
        val forceCheck = discontinued
        foregroundExperimentCheck = lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { ServerExperiments.fetch(applicationContext, onlyIfDue = !forceCheck) }
            }
            discontinued = ServerExperiments.isDiscontinued(this@MainActivity)
            if (!deprecatedCheckedThisLaunch && ServerExperiments.shouldShowDeprecatedPrompt(this@MainActivity)) {
                deprecatedCheckedThisLaunch = true
                deprecatedPrompt = true
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Looper.getMainLooper().thread.name = packageName.takeLast(15)
        AppUpdateManager.onResume(this)
        if (Build.VERSION.SDK_INT >= 24 && pictureInPicture != isInPictureInPictureMode) {
            pictureInPicture = isInPictureInPictureMode
        }
        val pipAct = PipSessionHost.activeActivity?.get()
        val pipWindowAlive = pipAct != null && !pipAct.isFinishing && !pipAct.isDestroyed &&
            (Build.VERSION.SDK_INT < 24 || pipAct.isInPictureInPictureMode || PipSessionHost.inPipMode)
        if (!pipWindowAlive) {
            PipSessionHost.exoTabId?.let(PipSessionHost::stopExoForTab)
            browser.tabs.forEach { tab ->
                if (tab.pipSession != null || tab.pendingClonedPip) {
                    tab.exitClonedPip()
                }
            }
        }
        if ((showOverlayPipDialog || pendingPipAfterOverlay || experimentPreferences.getBoolean("pending_pip_after_overlay", false)) &&
            (Build.VERSION.SDK_INT < 29 || android.provider.Settings.canDrawOverlays(this))
        ) {
            val shouldStart = pendingPipAfterOverlay || experimentPreferences.getBoolean("pending_pip_after_overlay", false)
            android.util.Log.d("BrowserEnginePiP", "onResume overlay granted shouldStart=$shouldStart")
            showOverlayPipDialog = false
            pendingPipAfterOverlay = false
            PipSessionHost.keepPlayingForOverlay = false
            experimentPreferences.edit().putBoolean("pending_pip_after_overlay", false).apply()
            if (shouldStart) {
                window.decorView.postDelayed({
                    if (!isFinishing && !isDestroyed) {
                        val tab = browser.current
                        if (tab?.media != null || tab?.embeddedMedia?.target != null) {
                            nativePlayer?.play()
                        } else {
                            tab?.sendWebPipAction("play", true)
                            tab?.webMediaSession?.play()
                        }
                        enterCurrentVideoPip(deferLaunch = false, autoLeave = false)
                    }
                }, 250L)
            }
        }
    }

    override fun onPause() {
        browser.current?.captureThumbnail()
        super.onPause()
        if (Build.VERSION.SDK_INT >= 24 && isInPictureInPictureMode) {
            browser.current?.session?.setActive(true)
        }
    }

    override fun onStop() {
        foregroundExperimentCheck?.cancel()
        foregroundExperimentCheck = null
        if (!isInPictureInPictureMode && !isChangingConfigurations &&
            !showOverlayPipDialog && !pendingPipAfterOverlay &&
            !experimentPreferences.getBoolean("pending_pip_after_overlay", false)
        ) {
            if (!PipSessionHost.exoActive && (PipSessionHost.exoPlayer == null || PipSessionHost.exoPlayer !== nativePlayer)) {
                nativePlayer?.pause()
            }
            browser.current?.let { tab ->
                if (tab.pipSession == null && !tab.pendingClonedPip) {
                    tab.sendWebPipAction("pause", false)
                    tab.webMediaSession?.pause()
                }
            }
        }
        super.onStop()
    }

    @Suppress("DEPRECATION")
    private fun applyStatusBarTheme(dark: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
        if (Build.VERSION.SDK_INT < 35) {
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
        }
    }

    private fun setVideoFullscreen(fullscreen: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (fullscreen) {
            if (previousOrientation == null) {
                previousOrientation = requestedOrientation
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            previousOrientation?.let { requestedOrientation = it }
            previousOrientation = null
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun enterVideoPip(aspect: Rational): Boolean {
        val current = browser.current
        if (current?.media != null || current?.embeddedMedia?.target != null) return enterExoPip(current, aspect)
        if (Build.VERSION.SDK_INT < 26 || !supportsPip || isInPictureInPictureMode) return false
        pipAspect = aspect
        current?.updateWebPip(supportsPip, true)
        return runCatching { enterPictureInPictureMode(currentPipParams()) }.getOrDefault(false)
    }

    private fun enterExoPip(
        tab: BrowserSession,
        aspectOverride: Rational? = null,
        deferLaunch: Boolean = false,
        requirePlaying: Boolean = deferLaunch
    ): Boolean {
        val mediaTarget = tab.media ?: tab.embeddedMedia?.target ?: return false
        if (Build.VERSION.SDK_INT < 26 || !supportsPip || PipSessionHost.session != null || PipSessionHost.exoTabId != null) return false
        val exo = nativePlayer
        val playing = exo?.let { it.isPlaying || it.playWhenReady } ?: false
        android.util.Log.d("BrowserEnginePiP", "enterExoPip requirePlaying=$requirePlaying playing=$playing defer=$deferLaunch")
        if (requirePlaying && !playing) return false
        if (!ensureOverlayPermissionForPip()) return false
        val posMs = (exo?.currentPosition?.takeIf { it > 0L } ?: tab.mediaPositionMs).coerceAtLeast(0L)
        val isLive = exo?.let { it.isCurrentMediaItemLive || it.isCurrentMediaItemDynamic } ?: false
        val behindLiveMs = if (isLive && exo != null && exo.duration > 0L) {
            (exo.duration - exo.currentPosition).coerceAtLeast(0L)
        } else {
            -1L
        }
        tab.mediaPositionMs = posMs
        val aspect = aspectOverride ?: exo?.videoSize?.let { size ->
            if (size.width > 0 && size.height > 0) {
                videoAspect((size.width * size.pixelWidthHeightRatio).toLong(), size.height.toLong())
            } else null
        } ?: Rational(16, 9)
        PipSessionHost.aspect = aspect
        val launchId = java.util.UUID.randomUUID().toString()
        PipSessionHost.exoTabId = tab.id
        PipSessionHost.exoLaunchId = launchId
        PipSessionHost.exoPlayer = exo as? com.google.android.exoplayer2.ExoPlayer
        PipSessionHost.exoTrackSelectionParameters = exo?.trackSelectionParameters
        PipSessionHost.onExoClosed = { closedPos, wasPlaying ->
            if (closedPos > 0L) tab.mediaPositionMs = closedPos
            nativePlayer?.takeIf { browser.current === tab && (tab.media == mediaTarget || tab.embeddedMedia?.target == mediaTarget) }?.let { p ->
                if (wasPlaying) {
                    p.play()
                } else {
                    p.pause()
                }
            }
        }
        val appCtx = applicationContext
        val intent = Intent(appCtx, PipActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra("url", resolveLocalPlaybackUri(appCtx, mediaTarget.playUrl))
            putExtra("mime", mediaTarget.mime)
            putExtra("userAgent", BrowserNetwork.agent(tab.desktop))
            putExtra("referer", mediaTarget.referer)
            putExtra("exoLaunchId", launchId)
            putExtra("positionMs", posMs)
            putExtra("behindLiveMs", behindLiveMs)
            putExtra("isLive", isLive)
            putExtra("playing", playing)
        }
        fun launch(): Boolean {
            if (PipSessionHost.exoLaunchId != launchId ||
                browser.current !== tab ||
                tab !in browser.tabs ||
                (tab.media != mediaTarget && tab.embeddedMedia?.target != mediaTarget)
            ) {
                PipSessionHost.stopExoForTab(tab.id)
                return false
            }
            return runCatching { appCtx.startActivity(intent); true }.getOrElse {
                PipSessionHost.stopExoForTab(tab.id)
                if (playing) exo?.play()
                false
            }
        }
        if (deferLaunch) {
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ launch() }, 50L)
            return true
        }
        return launch()
    }

    private fun enterCurrentVideoPip(deferLaunch: Boolean = false, autoLeave: Boolean = false): Boolean {
        val tab = browser.current ?: return false
        if (tab.nativeHome || (tab.media == null && tab.embeddedMedia?.target == null && tab.url.isEmpty())) return false
        if (tab.media != null || tab.embeddedMedia?.target != null) {
            return enterExoPip(tab, deferLaunch = deferLaunch, requirePlaying = deferLaunch || autoLeave)
        }
        val eligibleWebVideo = if (autoLeave) {
            tab.webVideoPlaying || tab.webPlaying
        } else {
            tab.webVideoPlaying || tab.webPlaying || (tab.fullscreen && tab.webVideoAspect != null)
        }
        android.util.Log.d(
            "BrowserEnginePiP",
            "enterCurrentVideoPip autoLeave=$autoLeave fs=${tab.fullscreen} webVideoPlaying=${tab.webVideoPlaying} " +
                "webPlaying=${tab.webPlaying} aspect=${tab.webVideoAspect} pending=${tab.pendingClonedPip} " +
                "hasPipSession=${tab.pipSession != null} isPip=$isInPictureInPictureMode supports=$supportsPip"
        )
        if (Build.VERSION.SDK_INT < 26 || !supportsPip || isInPictureInPictureMode ||
            tab.nativeHome || tab.url.isEmpty() || !eligibleWebVideo
        ) return false
        if (tab.pendingClonedPip || tab.pipSession != null) return true
        val aspect = tab.webVideoAspect ?: tab.fullscreenAspect
        if (!PlatformPip.isSupported) return enterVideoPip(aspect)
        if (!ensureOverlayPermissionForPip()) return false
        tab.requestClonedPip(onFailure = {
            android.util.Log.d("BrowserEnginePiP", "requestClonedPip failed autoLeave=$autoLeave")
        })
        return true
    }

    @RequiresApi(26)
    private fun currentPipParams(): PictureInPictureParams {
        val tab = browser.current
        val player = nativePlayer.takeIf { tab?.media != null || tab?.embeddedMedia?.target != null }
        if (player != null) return pipParams(this, pipAspect, player.playWhenReady) { it.available(player) }
        val features = if (tab?.webMediaSession != null) tab.webFeatures
        else (MediaSession.Feature.PLAY or MediaSession.Feature.PAUSE)
        return pipParams(this, pipAspect, tab?.webPlaying == true) { it.available(features) }
    }

    private fun updatePipControls() {
        if (Build.VERSION.SDK_INT >= 26 && pictureInPicture && !isDestroyed && !isFinishing) {
            syncAndroidPipMediaSession(true)
            setPictureInPictureParams(currentPipParams())
        }
    }

    private fun setNativePlayer(player: Player?) {
        if (nativePlayer === player) return
        nativePlayer?.removeListener(pipPlayerListener)
        nativePlayer = player
        player?.addListener(pipPlayerListener)
        updatePipControls()
    }

    override fun onPictureInPictureRequested(): Boolean {
        if (PipSessionHost.session != null || PipSessionHost.exoActive) return false
        return enterCurrentVideoPip(deferLaunch = false, autoLeave = true)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (PipSessionHost.session != null || PipSessionHost.exoActive) return
        enterCurrentVideoPip(deferLaunch = false, autoLeave = true)
    }

    private var pipAndroidMediaSession: android.media.session.MediaSession? = null

    private fun syncAndroidPipMediaSession(inPip: Boolean) {
        if (!inPip) {
            pipAndroidMediaSession?.isActive = false
            pipAndroidMediaSession?.release()
            pipAndroidMediaSession = null
            return
        }
        val tab = browser.current ?: return
        val ms = pipAndroidMediaSession ?: android.media.session.MediaSession(this, "BrowserEngineWebPip").apply {
            setCallback(object : android.media.session.MediaSession.Callback() {
                override fun onPlay() {
                    browser.current?.let { t ->
                        if (t.media != null || t.embeddedMedia?.target != null) nativePlayer?.play()
                        else {
                            t.sendWebPipAction("play", true)
                            t.webMediaSession?.play()
                        }
                    }
                    updatePipControls()
                }
                override fun onPause() {
                    browser.current?.let { t ->
                        if (t.media != null || t.embeddedMedia?.target != null) nativePlayer?.pause()
                        else {
                            t.sendWebPipAction("pause", false)
                            t.webMediaSession?.pause()
                        }
                    }
                    updatePipControls()
                }
            })
            isActive = true
        }.also { pipAndroidMediaSession = it }
        val playing = if (tab.media != null) (nativePlayer?.isPlaying == true || nativePlayer?.playWhenReady == true) else tab.webPlaying
        val state = android.media.session.PlaybackState.Builder()
            .setActions(
                android.media.session.PlaybackState.ACTION_PLAY or
                    android.media.session.PlaybackState.ACTION_PAUSE or
                    android.media.session.PlaybackState.ACTION_PLAY_PAUSE
            )
            .setState(
                if (playing) android.media.session.PlaybackState.STATE_PLAYING else android.media.session.PlaybackState.STATE_PAUSED,
                0L,
                1f
            )
            .build()
        ms.setPlaybackState(state)
    }

    override fun onPictureInPictureModeChanged(inPip: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(inPip, newConfig)
        pictureInPicture = inPip
        val tab = browser.current
        tab?.updateWebPip(supportsPip, inPip)
        val session = tab?.session
        if (inPip) {
            session?.setActive(true)
            session?.setFocused(true)
            session?.setPriorityHint(org.mozilla.geckoview.GeckoSession.PRIORITY_HIGH)
            syncAndroidPipMediaSession(true)
            updatePipControls()
        } else {
            syncAndroidPipMediaSession(false)
            session?.setActive(true)
            session?.setFocused(true)
            session?.setPriorityHint(org.mozilla.geckoview.GeckoSession.PRIORITY_DEFAULT)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putStringArrayList("tabs", ArrayList(browser.tabs.map { it.displayUrl }))
        outState.putInt("selectedTab", browser.tabs.indexOf(browser.current))
        super.onSaveInstanceState(outState)
    }

    @Suppress("DEPRECATION")
    override fun onRetainCustomNonConfigurationInstance(): Any = browser

    override fun onDestroy() {
        PipSessionHost.onRequireOverlayPermission = null
        experimentPreferences.unregisterOnSharedPreferenceChangeListener(experimentListener)
        if (supportsPip) unregisterReceiver(pipControls)
        setNativePlayer(null)
        browser.filePicker.launchPicker = null
        if (!isChangingConfigurations) browser.close()
        super.onDestroy()
    }
}

private fun videoAspect(width: Long, height: Long): Rational {
    if (width <= 0 || height <= 0) return Rational(16, 9)
    val ratio = (width.toDouble() / height).coerceIn(0.42, 2.38)
    return Rational((ratio * 1000).toInt(), 1000)
}

private const val BROWSER_PREFERENCES = "browser"
// Use a new key so settings from before the cache and service worker controls were split do not carry over.
private const val DISABLE_HTTP_CACHE = "disable_http_cache"
private const val BYPASS_DOCUMENT_SERVICE_WORKER = "bypass_document_service_worker"
private const val OPEN_EXTERNAL_APPS_DIRECTLY = "open_external_apps_directly"
private const val HTTP2_ENABLED = "http2_enabled"
private const val HTTP3_ENABLED = "http3_enabled"
private const val COOKIES_ALLOWED = "cookies_allowed"

private const val THIRD_PARTY_COOKIES_ALLOWED = "third_party_cookies_allowed"

private fun cookieBehavior(enabled: Boolean, thirdPartyEnabled: Boolean) = when {
    !enabled -> ContentBlocking.CookieBehavior.ACCEPT_NONE
    thirdPartyEnabled -> ContentBlocking.CookieBehavior.ACCEPT_ALL
    else -> ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY
}

private enum class HomePresentation { Basic, NativeFeed }

private fun homePresentation(experiments: Set<String>) = when {
    ServerExperiment.NATIVE_HOME.key in experiments -> HomePresentation.NativeFeed
    else -> HomePresentation.Basic
}

internal object BrowserRuntime {
    var websiteCacheDisabled = false
        private set

    var bypassDocumentServiceWorker = true
        private set

    var http2Enabled = true
        private set
    var http3Enabled = false
        private set

    var enabledCiphers: Set<TlsCipherSuite> = emptySet()
        private set

    private var runtime: GeckoRuntime? = null

    fun get(context: Context): GeckoRuntime {
        runtime?.let { return it }
        val app = context.applicationContext
        PlaybackPreferences.load(app)
        val config = app.filesDir.resolve("geckoview.yaml")
        val preferences = AppPrefs.get(app, BROWSER_PREFERENCES)
        websiteCacheDisabled = preferences.getBoolean(DISABLE_HTTP_CACHE, false)
        bypassDocumentServiceWorker = preferences.getBoolean(BYPASS_DOCUMENT_SERVICE_WORKER, true)
        http2Enabled = preferences.getBoolean(HTTP2_ENABLED, true)
        http3Enabled = preferences.getBoolean(HTTP3_ENABLED, false)
        enabledCiphers = readEnabledCiphers(preferences)
        val defaults = app.assets.open("geckoview.yaml").bufferedReader().use { it.readText() }
        val targetYaml = buildString {
            appendLine(defaults.trimEnd())
            appendLine("  network.http.http2.enabled: $http2Enabled")
            appendLine("  network.http.http3.enable: $http3Enabled")
            appendLine("  browser.cache.disk.enable: ${!websiteCacheDisabled}")
            appendLine("  browser.cache.memory.enable: ${!websiteCacheDisabled}")
            appendLine("  browserengine.bypass_service_worker_on_document: $bypassDocumentServiceWorker")
            for (cipher in TlsCipherSuite.entries) {
                appendLine("  ${cipher.preference}: ${cipher in enabledCiphers}")
            }
            if (enabledCiphers.none { it.tls13 }) {
                appendLine("  security.tls.version.max: 3")
            }
            if (enabledCiphers.none { !it.tls13 }) {
                appendLine("  security.tls.version.min: 4")
            }
        }
        if (!config.isFile || runCatching { config.readText() }.getOrNull() != targetYaml) {
            config.writeText(targetYaml)
        }
        val settings = GeckoRuntimeSettings.Builder()
            .configFilePath(config.absolutePath)
            .contentBlocking(ContentBlocking.Settings.Builder()
                .cookieBehavior(cookieBehavior(
                    preferences.getBoolean(COOKIES_ALLOWED, true),
                    preferences.getBoolean(THIRD_PARTY_COOKIES_ALLOWED, true)
                ))
                .build())
            .build()
        return GeckoRuntime.create(app, settings).also {
            it.setAutocompleteStorageDelegate(PasswordManager.createStorageDelegate(app))
            GeckoNetworkChangeMonitor.start(app, it)
            runtime = it
            val mainHandler = Handler(Looper.getMainLooper())
            val commName = app.packageName.takeLast(15)
            val restoreProcessName = Runnable { Looper.getMainLooper().thread.name = commName }
            restoreProcessName.run()
            mainHandler.post(restoreProcessName)
            mainHandler.postDelayed(restoreProcessName, 1_500L)
            mainHandler.postDelayed(restoreProcessName, 4_000L)
        }
    }
}

private fun resolveLocalPlaybackUri(context: Context, uriStr: String): String {
    if (!uriStr.startsWith("file://", ignoreCase = true)) return uriStr
    val path = Uri.parse(uriStr).path ?: return uriStr
    if (java.io.File(path).canRead()) return uriStr
    runCatching {
        val collection = android.provider.MediaStore.Files.getContentUri("external")
        context.contentResolver.query(
            collection,
            arrayOf(android.provider.MediaStore.MediaColumns._ID),
            "${android.provider.MediaStore.MediaColumns.DATA}=?",
            arrayOf(path),
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(0)
                return android.content.ContentUris.withAppendedId(collection, id).toString()
            }
        }
    }
    return uriStr
}

private data class MediaTarget(
    val url: String,
    val mime: String?,
    val referer: String? = null,
    val playUrl: String = url
)

private data class EmbeddedMediaRect(
    val leftRatio: Float,
    val topRatio: Float,
    val widthRatio: Float,
    val heightRatio: Float,
    val visible: Boolean,
    val topLeftRadiusRatio: Float = 0f,
    val topRightRadiusRatio: Float = 0f,
    val bottomRightRadiusRatio: Float = 0f,
    val bottomLeftRadiusRatio: Float = 0f,
    val clipTopRatio: Float = topRatio,
    val clipHeightRatio: Float = heightRatio,
    val jsScrollXRatio: Float = 0f,
    val jsScrollYRatio: Float = 0f
)

private data class EmbeddedMediaState(
    val target: MediaTarget?,
    val rect: EmbeddedMediaRect
)

private fun readEnabledCiphers(preferences: SharedPreferences): Set<TlsCipherSuite> =
    TlsCipherSuite.entries.filterTo(mutableSetOf()) {
        preferences.getBoolean(it.preference, it.enabledByDefault)
    }

private sealed interface TabDestination {
    data object Home : TabDestination
    data class Page(val url: String, val failed: Boolean = false) : TabDestination
    data class LocalHtml(val bytes: ByteArray, val label: String, val mimeType: String = "text/html") : TabDestination
    data class Video(val target: MediaTarget, val certificate: java.security.cert.X509Certificate?) : TabDestination
}
private const val LOAD_ERROR_URI = "resource://android/assets/errors/load-error.html"

private fun describeHttpStatusError(statusCode: Int): String = when (statusCode) {
    400 -> "This page isn't working\nHTTP ERROR 400 — Bad Request"
    401 -> "This page isn't working\nHTTP ERROR 401 — Unauthorized"
    403 -> "Access to this site was denied\nHTTP ERROR 403 — Forbidden"
    404 -> "This page can't be found\nHTTP ERROR 404 — Not Found"
    408 -> "This page isn't working\nHTTP ERROR 408 — Request Timeout"
    429 -> "Too many requests\nHTTP ERROR 429"
    500 -> "This page isn't working\nHTTP ERROR 500 — Internal Server Error"
    502 -> "This page isn't working\nHTTP ERROR 502 — Bad Gateway"
    503 -> "This page isn't working\nHTTP ERROR 503 — Service Unavailable"
    504 -> "This page isn't working\nHTTP ERROR 504 — Gateway Timeout"
    else -> "This page isn't working\nHTTP ERROR $statusCode"
}

private fun describeWebRequestError(error: WebRequestError): String = when (error.code) {
    WebRequestError.ERROR_UNKNOWN_HOST -> "Could not load this site\nDomain doesn't exist."
    WebRequestError.ERROR_CONNECTION_REFUSED -> "Could not load this site\nConnection was refused."
    WebRequestError.ERROR_NET_RESET -> "Could not load this site\nServer returned an empty response."
    WebRequestError.ERROR_NET_INTERRUPT -> "Could not load this site\nConnection was interrupted."
    WebRequestError.ERROR_NET_TIMEOUT -> "Could not load this site\nThe connection timed out."
    WebRequestError.ERROR_OFFLINE -> "Could not load this site\nDevice is offline."
    WebRequestError.ERROR_REDIRECT_LOOP -> "Could not load this site\nToo many redirects."
    WebRequestError.ERROR_PORT_BLOCKED -> "Could not load this site\nPort is blocked."
    WebRequestError.ERROR_UNKNOWN_SOCKET_TYPE -> "Could not load this site\nNetwork socket error."
    WebRequestError.ERROR_HTTPS_ONLY -> "Could not load this site\nHTTPS-Only mode blocked an insecure connection."
    WebRequestError.ERROR_CORRUPTED_CONTENT -> "Could not load this site\nCorrupted response."
    WebRequestError.ERROR_CONTENT_CRASHED -> "Could not load this site\nPage crashed while loading."
    WebRequestError.ERROR_INVALID_CONTENT_ENCODING -> "Could not load this site\nUnsupported content encoding."
    WebRequestError.ERROR_UNSAFE_CONTENT_TYPE -> "Could not load this site\nUnsafe content type."
    WebRequestError.ERROR_MALFORMED_URI -> "Could not load this site\nInvalid web address."
    WebRequestError.ERROR_UNKNOWN_PROTOCOL -> "Could not load this site\nUnsupported protocol."
    WebRequestError.ERROR_FILE_NOT_FOUND -> "Could not load this site\nFile not found."
    WebRequestError.ERROR_FILE_ACCESS_DENIED -> "Could not load this site\nFile access denied."
    WebRequestError.ERROR_DATA_URI_TOO_LONG -> "Could not load this site\nData URI is too long."
    WebRequestError.ERROR_PROXY_CONNECTION_REFUSED -> "Could not load this site\nProxy connection was refused."
    WebRequestError.ERROR_UNKNOWN_PROXY_HOST -> "Could not load this site\nProxy host doesn't exist."
    WebRequestError.ERROR_SAFEBROWSING_MALWARE_URI,
    WebRequestError.ERROR_SAFEBROWSING_UNWANTED_URI,
    WebRequestError.ERROR_SAFEBROWSING_HARMFUL_URI,
    WebRequestError.ERROR_SAFEBROWSING_PHISHING_URI -> "Could not load this site\nBlocked as potentially unsafe."
    else -> "Could not load this site"
}

private class BrowserTabs(
    context: Context,
    urls: List<String>,
    selected: Int,
    activeExperiments: Set<String>
) {
    private val appContext = context.applicationContext
    private val preferences = AppPrefs.get(context, BROWSER_PREFERENCES)
    private val runtime = BrowserRuntime.get(context)
    val executor = GeckoWebExecutor(runtime)
    val downloads = BrowserDownloads.get(context)
    val history = BrowserHistory.get(context)
    private val homePresentation = homePresentation(activeExperiments)
    private val customCertificateWarning = ServerExperiment.CERTIFICATE_WARNING.key in activeExperiments
    val homeClient = HomeSessionClient(context, executor, ServerExperiment.HOME_TABS.key in activeExperiments)
    private val homeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val filePicker = BrowserFilePicker(context.applicationContext, homeScope)
    private val homeRequests = mutableMapOf<BrowserSession, kotlinx.coroutines.Job>()
    var nativeHomeSections by mutableStateOf<List<HomeSection>?>(null)
        private set
    var nativeHomeWeather by mutableStateOf<WeatherInfo?>(null)
        private set
    var weatherUpdating by mutableStateOf(false)
        private set
    var weatherBackoffSeconds by mutableIntStateOf(0)
        private set
    private var failedWeatherLocation: Pair<String, String?>? = null
    var weatherError by mutableStateOf<String?>(null)
        private set
    val incognito get() = current?.incognito == true
    val savedWeatherLocation get() = homeClient.savedWeatherLocation()
    var cookiesAllowed by mutableStateOf(preferences.getBoolean(COOKIES_ALLOWED, true))
        private set
    var thirdPartyCookiesAllowed by mutableStateOf(preferences.getBoolean(THIRD_PARTY_COOKIES_ALLOWED, true))
        private set
    var websiteCacheDisabled by mutableStateOf(preferences.getBoolean(DISABLE_HTTP_CACHE, false))
        private set
    val cacheChangePending get() = websiteCacheDisabled != BrowserRuntime.websiteCacheDisabled

    var bypassDocumentServiceWorker by mutableStateOf(preferences.getBoolean(BYPASS_DOCUMENT_SERVICE_WORKER, true))
        private set
    val documentWorkerChangePending get() = bypassDocumentServiceWorker != BrowserRuntime.bypassDocumentServiceWorker
    var openExternalAppsDirectly by mutableStateOf(preferences.getBoolean(OPEN_EXTERNAL_APPS_DIRECTLY, false))
        private set
    fun updateOpenExternalAppsDirectly(value: Boolean) {
        openExternalAppsDirectly = value
        preferences.edit().putBoolean(OPEN_EXTERNAL_APPS_DIRECTLY, value).apply()
    }
    val tabs = mutableStateListOf<BrowserSession>()
    var current by mutableStateOf<BrowserSession?>(null)
        private set
    var http2Enabled by mutableStateOf(preferences.getBoolean(HTTP2_ENABLED, true))
        private set
    var http3Enabled by mutableStateOf(preferences.getBoolean(HTTP3_ENABLED, false))
        private set
    val httpChangePending get() = http2Enabled != BrowserRuntime.http2Enabled ||
        http3Enabled != BrowserRuntime.http3Enabled
    var enabledCiphers by mutableStateOf(readEnabledCiphers(preferences))
        private set
    val cipherChangePending get() = enabledCiphers != BrowserRuntime.enabledCiphers
    var dark by mutableStateOf(preferences.getBoolean("dark", true))
        private set
    private var extensionReady = false
    private var inspector: WebExtension? = null
    private var mediaInspectorPort: WebExtension.Port? = null
    private var closed = false
    private var nextTabId = 0L

    fun probeMediaConnection(url: String) {
        if (url.toHttpUriOrNull() == null) return
        runCatching {
            mediaInspectorPort?.postMessage(JSONObject().put("action", "probe").put("url", url))
        }
    }

    init {
        urls.forEach { newTab(it) }
        tabs.getOrNull(selected)?.let(::select)
        runtime.webExtensionController.ensureBuiltIn(
            "resource://android/assets/inspection/", "connection@browserengine.local"
        ).accept(::startInspector, { startInspector(null) })
    }

    private fun startInspector(extension: WebExtension?) {
        if (closed) return
        inspector = extension
        fun finishStartup() {
            if (closed || extensionReady) return
            extensionReady = true
            tabs.forEach { it.startInspector(extension) }
        }
        if (extension == null) {
            finishStartup()
            return
        }
        extension.setMessageDelegate(object : WebExtension.MessageDelegate {
            override fun onConnect(port: WebExtension.Port) {
                mediaInspectorPort = port
                port.setDelegate(object : WebExtension.PortDelegate {
                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                        if (message !is JSONObject) return
                        if (message.optString("action") == "open_media_document" || message.optString("event") == "open_media_document") {
                            val mediaUrl = message.optString("url")
                            val rawMime = message.optString("mime").substringBefore(';').trim().takeIf { it.isNotBlank() }
                            val referer = message.optString("referer").takeIf { it.isNotBlank() }
                            if (mediaUrl.toHttpUriOrNull() != null) {
                                val targetTab = tabs.firstOrNull { it.matchesPendingMediaUrl(mediaUrl) } ?: current
                                if (targetTab != null && targetTab.media == null) {
                                    val resolvedMime = BrowserNetwork.mediaMime(mediaUrl, rawMime) ?: rawMime
                                    targetTab.openMedia(MediaTarget(mediaUrl, resolvedMime, referer))
                                }
                            }
                            return
                        }
                        val reportUrl = message.optString("url")
                        if (reportUrl.isEmpty()) return
                        if (message.optString("http").isNotEmpty() || message.optString("tls").isNotEmpty() ||
                            message.optString("cipher").isNotEmpty() || message.optString("ip").isNotEmpty()
                        ) {
                            tabs.forEach { tab ->
                                val mediaUrl = tab.media?.url ?: return@forEach
                                if (reportUrl.sameOriginAs(mediaUrl)) {
                                    tab.updateMediaSecurity(message)
                                }
                            }
                        }
                    }

                    override fun onDisconnect(port: WebExtension.Port) {
                        if (mediaInspectorPort === port) mediaInspectorPort = null
                    }
                })
                finishStartup()
                tabs.mapNotNull { it.media?.url }.distinct().forEach(::probeMediaConnection)
            }
        }, "media_connection")
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(::finishStartup, 1_500L)
    }

    fun newTab(url: String = "", popup: Boolean = false, parentTabId: Long? = null, incognito: Boolean = false): BrowserSession {
        val mediaMime = if (!popup && (url.startsWith("file://", ignoreCase = true) || url.startsWith("content://", ignoreCase = true))) {
            BrowserNetwork.mediaMime(url, null)
        } else null
        val home = !popup && mediaMime == null && (url.isEmpty() || url.substringBefore('#') == HOME_URL)
        val tabId = nextTabId++
        var createdTab: BrowserSession? = null
        val tab = BrowserSession(
            tabId, appContext, runtime, preferences, if (home || mediaMime != null) "" else url, popup, parentTabId, downloads, history, executor,
            incognito, filePicker, { customCertificateWarning }, ::showHome
        ) { destination ->
            newTab(
                url = destination,
                popup = true,
                parentTabId = tabId,
                incognito = createdTab?.incognito ?: incognito
            ).session
        }
        createdTab = tab
        tabs.add(tab)
        if (extensionReady) tab.startInspector(inspector)
        select(tab)
        if (mediaMime != null) {
            tab.openMedia(MediaTarget(url, mediaMime, playUrl = url))
        } else if (home) {
            // A new tab has no web history to mark. Start on the native Home directly.
            showHome(tab)
        }
        return tab
    }

    fun toggleIncognito() {
        val active = current ?: return
        active.updateIncognito(!active.incognito)
    }

    fun openHome(tab: BrowserSession) {
        tab.openHomeEntry()
    }

    private fun showHome(tab: BrowserSession) {
        homeRequests.remove(tab)?.cancel()
        tab.showHome(homePresentation == HomePresentation.NativeFeed)
        if (homePresentation == HomePresentation.NativeFeed) {
            loadNativeHome(tab)
            if (nativeHomeWeather == null) refreshWeather()
        }
    }

    private fun loadNativeHome(tab: BrowserSession, manualReload: Boolean = false) {
        tab.beginHomeLoading(manualReload)
        val job = homeScope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            val requestJob = coroutineContext[kotlinx.coroutines.Job]
            try {
                val data = withContext(Dispatchers.IO) {
                    runCatching {
                        homeClient.loadNativeHome { seconds ->
                            homeScope.launch {
                                if (homeRequests[tab] === requestJob) {
                                    tab.homeBackoffSeconds = seconds
                                    if (seconds > 0) tab.stopHomeReloadSpinner()
                                }
                            }
                        }
                    }.onFailure {
                        if (it is kotlinx.coroutines.CancellationException) throw it
                        android.util.Log.e("BrowserHome", "Failed to load native home: ${it.javaClass.simpleName}")
                    }.getOrNull()
                }
                if (homeRequests[tab] !== requestJob || !tabs.contains(tab) || !tab.nativeHome) return@launch
                if (data != null) {
                    nativeHomeSections = data.sections
                }
                tab.finishHomeLoading()
            } finally {
                if (homeRequests[tab] === coroutineContext[kotlinx.coroutines.Job]) {
                    homeRequests.remove(tab)
                    if (tab.nativeHome) tab.finishHomeLoading()
                }
            }
        }
        homeRequests[tab] = job
        job.start()
    }

    suspend fun searchWeatherLocations(query: String): List<WeatherLocationResult> =
        withContext(Dispatchers.IO) { homeClient.searchWeatherLocations(query) }

    fun updateWeather(location: String, label: String? = null) {
        if (weatherUpdating) return
        weatherUpdating = true
        weatherError = null
        failedWeatherLocation = null
        homeScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) {
                    runCatching {
                        homeClient.updateWeather(location, label) { seconds ->
                            homeScope.launch { weatherBackoffSeconds = seconds }
                        }
                    }
                }
                updated.onSuccess { nativeHomeWeather = it }
                updated.onFailure {
                    failedWeatherLocation = location to label
                    weatherError = "Could not load weather for \"${label ?: location}\"."
                }
            } finally {
                weatherBackoffSeconds = 0
                weatherUpdating = false
            }
        }
    }

    fun refreshWeather() {
        failedWeatherLocation?.let { (location, label) ->
            updateWeather(location, label)
            return
        }
        val saved = homeClient.savedWeatherLocation()
        if (saved.isBlank()) return
        updateWeather(saved, homeClient.savedWeatherLabel().takeIf { it.isNotBlank() })
    }

    fun canReload(tab: BrowserSession): Boolean =
        tab.media != null || !tab.nativeHome || (!tab.homeLoading && !tab.homeReloading && tab.homeBackoffSeconds <= 0)

    fun reload(tab: BrowserSession) {
        if (!canReload(tab)) return
        if (tab.media == null && tab.nativeHome) {
            homeRequests.remove(tab)?.cancel()
            nativeHomeSections = null
            if (!weatherUpdating) nativeHomeWeather = null
            loadNativeHome(tab, manualReload = true)
            refreshWeather()
        } else {
            tab.reload()
        }
    }

    fun select(tab: BrowserSession) {
        if (current !== tab) {
            current?.captureThumbnail()
            current?.mediaChoice = null
            current?.downloadChoice = null
            current = tab
        }
    }

    fun closeTab(tab: BrowserSession) {
        val index = tabs.indexOf(tab)
        if (index < 0) return
        homeRequests.remove(tab)?.cancel()
        tabs.removeAt(index)
        if (current === tab) {
            if (tabs.isEmpty()) current = null
            else {
                val parent = tab.openedFromTabId?.let { pid -> tabs.firstOrNull { it.id == pid } }
                select(parent ?: tabs[minOf(index, tabs.lastIndex)])
            }
        }
        tab.close()
    }

    fun close() {
        closed = true
        homeScope.cancel()
        tabs.forEach { it.close() }
        tabs.clear()
        current = null
    }

    fun updateWebsiteCache(disabled: Boolean) {
        websiteCacheDisabled = disabled
        preferences.edit().putBoolean(DISABLE_HTTP_CACHE, disabled).apply()
    }

    fun updateDocumentWorkerBypass(enabled: Boolean) {
        bypassDocumentServiceWorker = enabled
        preferences.edit().putBoolean(BYPASS_DOCUMENT_SERVICE_WORKER, enabled).apply()
    }

    fun setHttp2(value: Boolean) {
        http2Enabled = value
        preferences.edit().putBoolean(HTTP2_ENABLED, value).apply()
    }

    fun setHttp3(value: Boolean) {
        http3Enabled = value
        preferences.edit().putBoolean(HTTP3_ENABLED, value).apply()
    }

    fun setTheme(value: Boolean) {
        dark = value
        preferences.edit().putBoolean("dark", value).apply()
    }

    fun updateCookiePolicy(allowed: Boolean) {
        cookiesAllowed = allowed
        preferences.edit().putBoolean(COOKIES_ALLOWED, allowed).apply()
        applyCookiePolicy()
    }

    fun updateThirdPartyCookiePolicy(allowed: Boolean) {
        thirdPartyCookiesAllowed = allowed
        preferences.edit().putBoolean(THIRD_PARTY_COOKIES_ALLOWED, allowed).apply()
        applyCookiePolicy()
    }

    private fun applyCookiePolicy() {
        runtime.settings.contentBlocking.setCookieBehavior(cookieBehavior(cookiesAllowed, thirdPartyCookiesAllowed))
    }

    fun clearCookies(result: (Boolean) -> Unit) {
        runtime.storageController.clearData(StorageController.ClearFlags.COOKIES)
            .accept({ result(true) }, { result(false) })
    }

    fun toggleCipher(cipher: TlsCipherSuite) {
        val wasEnabled = cipher in enabledCiphers
        if (wasEnabled && enabledCiphers.size == 1) return
        enabledCiphers = if (wasEnabled) enabledCiphers - cipher else enabledCiphers + cipher
        preferences.edit().putBoolean(cipher.preference, !wasEnabled).apply()
    }

    fun resetCiphers() {
        preferences.edit().apply {
            TlsCipherSuite.entries.forEach { remove(it.preference) }
        }.apply()
        enabledCiphers = readEnabledCiphers(preferences)
    }
}

private class BrowserGeckoView(context: Context) : GeckoView(context) {
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var pressStartedAt = -1L
    private var pressX = 0f
    private var pressY = 0f

    var pullEnabled = false
    var isAtTop = true
    var isRefreshing = false
    var pullTriggerThresholdPx = 0f
    var onPullProgress: ((Float) -> Unit)? = null
    var onPullRelease: ((Boolean) -> Unit)? = null

    private var pullTracking = false
    private var pullActive = false
    private var pullStartX = 0f
    private var pullStartY = 0f
    private var pullStartTime = 0L
    private var currentPullPx = 0f
    var onTouchEnd: (() -> Unit)? = null
    private val touchEndRunnable = Runnable { onTouchEnd?.invoke() }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                removeCallbacks(touchEndRunnable)
                pressStartedAt = event.eventTime
                pressX = event.x
                pressY = event.y
                pullTracking = pullEnabled && !isRefreshing && event.pointerCount == 1
                pullActive = false
                pullStartX = event.x
                pullStartY = event.y
                pullStartTime = event.eventTime
                currentPullPx = 0f
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - pressX
                val dy = event.y - pressY
                if (dx * dx + dy * dy > touchSlop * touchSlop) resetContextPress()

                if (pullTracking && event.pointerCount == 1) {
                    val pullDy = event.y - pullStartY
                    val pullDx = event.x - pullStartX
                    if (!pullActive) {
                        val activationSlop = touchSlop * 1.5f
                        val elapsed = event.eventTime - pullStartTime
                        if (elapsed > 380L) {
                            pullTracking = false
                        } else if (pullDy < -touchSlop || abs(pullDx) > touchSlop * 1.5f) {
                            pullTracking = false
                        } else if (elapsed >= 40L && pullDy > activationSlop && pullDy > abs(pullDx) * 1.5f) {
                            if (!isAtTop) {
                                pullTracking = false
                            } else {
                                pullActive = true
                                resetContextPress()
                                val cancel = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
                                super.dispatchTouchEvent(cancel)
                                cancel.recycle()
                            }
                        }
                    }
                    if (pullActive) {
                        currentPullPx = ((pullDy - touchSlop * 1.5f).coerceAtLeast(0f)) * 0.5f
                        onPullProgress?.invoke(currentPullPx)
                        return true
                    }
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                resetContextPress()
                if (pullActive) {
                    pullActive = false
                    pullTracking = false
                    currentPullPx = 0f
                    onPullRelease?.invoke(false)
                    return true
                }
                pullTracking = false
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                resetContextPress()
                removeCallbacks(touchEndRunnable)
                postDelayed(touchEndRunnable, 120L)
                if (pullActive) {
                    val triggered = event.actionMasked == MotionEvent.ACTION_UP &&
                        pullTriggerThresholdPx > 0f &&
                        currentPullPx >= pullTriggerThresholdPx
                    pullActive = false
                    pullTracking = false
                    currentPullPx = 0f
                    onPullRelease?.invoke(triggered)
                    return true
                }
                pullTracking = false
            }
        }
        return super.dispatchTouchEvent(event)
    }

    fun resetContextPress() {
        pressStartedAt = -1L
    }

    fun consumeContextPress(): Boolean {
        val minHoldMs = minOf(380L, ViewConfiguration.getLongPressTimeout().toLong())
        if (!isShown || !hasWindowFocus() || pressStartedAt < 0 ||
            android.os.SystemClock.uptimeMillis() - pressStartedAt < minHoldMs
        ) return false
        resetContextPress()
        return true
    }
}

internal data class ContextMenuTarget(val imageUrl: String? = null, val linkUrl: String? = null)
internal data class ExternalAppTarget(
    val appLabel: String,
    val intent: Intent,
    val fallbackUrl: String? = null
)

private sealed interface ExternalNavigationResult {
    data class Prompt(val target: ExternalAppTarget) : ExternalNavigationResult
    data class Fallback(val url: String) : ExternalNavigationResult
    data object Deny : ExternalNavigationResult
}

private fun resolveExternalNavigation(
    context: Context,
    requestUri: String,
    currentPageUrl: String,
    triggerUri: String?,
    hasUserGesture: Boolean,
    bypassUrl: String?
): ExternalNavigationResult? {
    val parsed = runCatching { Uri.parse(requestUri) }.getOrNull() ?: return null
    val scheme = parsed.scheme?.lowercase().orEmpty()
    if (scheme in setOf("about", "blob", "data", "file", "javascript", "resource", "moz-extension")) return null
    val pm = context.packageManager

    fun queryViewActivities(intent: Intent): List<android.content.pm.ResolveInfo> {
        val flags = if (Build.VERSION.SDK_INT >= 23) android.content.pm.PackageManager.MATCH_ALL
        else android.content.pm.PackageManager.MATCH_DEFAULT_ONLY
        return runCatching { pm.queryIntentActivities(intent, flags) }.getOrDefault(emptyList())
    }

    val genericBrowsers = queryViewActivities(
        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.example.com")).addCategory(Intent.CATEGORY_BROWSABLE)
    ).mapNotNull { it.activityInfo?.packageName }.toSet()

    fun specializedTarget(intent: Intent, fallbackUrl: String?): ExternalAppTarget? {
        val match = queryViewActivities(intent).firstOrNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@firstOrNull false
            pkg != context.packageName && pkg !in genericBrowsers
        } ?: return null
        val pkg = match.activityInfo.packageName
        val cls = match.activityInfo.name
        val label = runCatching { match.activityInfo.applicationInfo.loadLabel(pm).toString() }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: runCatching { match.loadLabel(pm).toString() }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: pkg
        val launchIntent = Intent(intent).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            component = android.content.ComponentName(pkg, cls)
        }
        return ExternalAppTarget(label, launchIntent, fallbackUrl)
    }

    if (scheme == "intent") {
        val parsedIntent = runCatching { Intent.parseUri(requestUri, Intent.URI_INTENT_SCHEME) }.getOrNull()
            ?: return ExternalNavigationResult.Deny
        parsedIntent.addCategory(Intent.CATEGORY_BROWSABLE)
        parsedIntent.component = null
        parsedIntent.selector = null
        val fallbackUrl = parsedIntent.getStringExtra("browser_fallback_url")?.takeIf { it.toHttpUriOrNull() != null }
        specializedTarget(parsedIntent, fallbackUrl)?.let { return ExternalNavigationResult.Prompt(it) }
        if (fallbackUrl != null) return ExternalNavigationResult.Fallback(fallbackUrl)
        val targetPackage = parsedIntent.`package`?.takeIf { it.isNotBlank() }
        if (targetPackage != null) {
            val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$targetPackage"))
                .addCategory(Intent.CATEGORY_BROWSABLE)
            val storeFallback = "https://play.google.com/store/apps/details?id=$targetPackage"
            specializedTarget(marketIntent, storeFallback)?.let { return ExternalNavigationResult.Prompt(it) }
            return ExternalNavigationResult.Fallback(storeFallback)
        }
        return ExternalNavigationResult.Deny
    }

    if (scheme != "http" && scheme != "https") {
        val viewIntent = Intent(Intent.ACTION_VIEW, parsed).addCategory(Intent.CATEGORY_BROWSABLE)
        specializedTarget(viewIntent, fallbackUrl = null)?.let { return ExternalNavigationResult.Prompt(it) }
        return ExternalNavigationResult.Deny
    }

    if (requestUri == bypassUrl) return null
    val host = parsed.httpHost?.normalizedHost().orEmpty()
    val isPlayStore = host == "play.google.com" && parsed.path.orEmpty().startsWith("/store/")
    if (!hasUserGesture && !isPlayStore) return null
    val currentHost = currentPageUrl.toHttpUriOrNull()?.httpHost?.normalizedHost().orEmpty()
    val triggerHost = triggerUri?.toHttpUriOrNull()?.httpHost?.normalizedHost().orEmpty()
    if (!isPlayStore && currentHost.isNotEmpty() && currentHost == host && (triggerHost.isEmpty() || triggerHost == host)) {
        return null
    }
    val viewIntent = Intent(Intent.ACTION_VIEW, parsed).addCategory(Intent.CATEGORY_BROWSABLE)
    return specializedTarget(viewIntent, fallbackUrl = requestUri)?.let { ExternalNavigationResult.Prompt(it) }
}

private fun launchClonedPip(context: Context, sourceTab: BrowserSession, cloned: GeckoSession) {
    if (PipSessionHost.session === cloned) return
    PipSessionHost.session = cloned
    PipSessionHost.aspect = sourceTab.webVideoAspect ?: sourceTab.fullscreenAspect
    PipSessionHost.playing = sourceTab.webPlaying
    PipSessionHost.onAction = { playing ->
        sourceTab.sendWebPipAction(if (playing) "play" else "pause", playing)
        if (playing) sourceTab.webMediaSession?.play() else sourceTab.webMediaSession?.pause()
    }
    PipSessionHost.onWebPipEntered = { sourceTab.confirmClonedPip(cloned) }
    PipSessionHost.onClosed = { pause ->
        if (pause) {
            sourceTab.sendWebPipAction("pause", false)
            sourceTab.webMediaSession?.pause()
        } else {
            sourceTab.sendWebPipAction("play", true)
            sourceTab.webMediaSession?.play()
        }
        sourceTab.exitClonedPip()
    }
    val attach = PipSessionHost.onAttachClonedSession
    if (attach != null) {
        attach(cloned)
        return
    }
    val intent = Intent(context, PipActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }.onFailure { err ->
        android.util.Log.w("BrowserEnginePiP", "startActivity(PipActivity) failed", err)
        sourceTab.rejectPageVideoPip()
        sourceTab.exitClonedPip()
    }
}

private class BrowserSession(
    val id: Long,
    private val appContext: Context,
    private val runtime: GeckoRuntime,
    private val preferences: SharedPreferences,
    restore: String,
    val popup: Boolean,
    val openedFromTabId: Long? = null,
    private val downloads: BrowserDownloads,
    private val history: BrowserHistory,
    private val executor: GeckoWebExecutor,
    initialIncognito: Boolean,
    private val filePicker: BrowserFilePicker,
    private val useCustomCertificateWarning: () -> Boolean,
    private val onHomeVisited: (BrowserSession) -> Unit,
    private val openPopup: (String) -> GeckoSession
) {
    var incognito by mutableStateOf(initialIncognito)
        private set

    fun updateIncognito(enabled: Boolean) {
        if (incognito == enabled) return
        incognito = enabled
        replaceWebSession()
        if (media == null && url.isNotEmpty()) {
            reload()
        }
    }

    var desktop by mutableStateOf(popup && desktopModeFor(restore))
        private set
    var url by mutableStateOf("")
        private set
    var title by mutableStateOf("")
        private set
    var progress by mutableIntStateOf(if (popup) 0 else 100)
        private set
    private var pageLoading = false
    var findDocument by mutableIntStateOf(0)
        private set
    val canFindInPage get() = !homeEntryActive && media == null && failure == null && url.isNotEmpty()
    private var homeEntryActive = false
    private var navigationHistory by mutableStateOf(TabNavigationHistory<TabDestination>())
    private var replaceNextWebLocation = false
    private var ignoredPreviousLocation: String? = null
    private data class PageSnapshot(
        val url: String,
        val title: String,
        val thumbnail: Bitmap?,
        val geckoLocation: String?,
        val navigationHistory: TabNavigationHistory<TabDestination>,
        val security: JSONObject?,
        val pageCertificate: GeckoSession.ProgressDelegate.SecurityInformation?
    )
    private var preDownloadSnapshot: PageSnapshot? = null

    private fun capturePreDownloadSnapshot() {
        if (preDownloadSnapshot != null || url.isEmpty()) return
        preDownloadSnapshot = PageSnapshot(
            url = url,
            title = title,
            thumbnail = thumbnail,
            geckoLocation = geckoLocation,
            navigationHistory = navigationHistory,
            security = security,
            pageCertificate = pageCertificate
        )
    }

    private fun restorePreDownloadSnapshot() {
        val snapshot = preDownloadSnapshot ?: return
        preDownloadSnapshot = null
        url = snapshot.url
        title = snapshot.title
        thumbnail = snapshot.thumbnail
        geckoLocation = snapshot.geckoLocation
        navigationHistory = snapshot.navigationHistory
        security = snapshot.security
        pageCertificate = snapshot.pageCertificate
        replaceNextWebLocation = false
        ignoredPreviousLocation = null
        pageLoading = false
        progress = 100
    }

    private var automaticWebRedirect: String? = null
    private var redirectChainFromUserGesture = false
    private var webLocationObserved = false
    var awaitingPageFrame by mutableStateOf(false)
        private set
    private var pageFrameGeneration = 0L
    private var pageFrameLocationSeen = false
    private var restoringGeckoHistory = false
    private val pageFrameHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private fun coverPage() {
        pageFrameGeneration++
        pageFrameLocationSeen = false
        restoringGeckoHistory = false
        awaitingPageFrame = true
        val generation = pageFrameGeneration
        pageFrameHandler.postDelayed({
            if (pageFrameGeneration == generation) awaitingPageFrame = false
        }, 3_000L)
    }

    private fun notePageFrameLocation() {
        if (pageFrameLocationSeen) return
        pageFrameLocationSeen = true
        if (!awaitingPageFrame) return
        val generation = pageFrameGeneration
        // A restored document can omit paint callbacks or deliver them before its location.
        pageFrameHandler.postDelayed({
            if (pageFrameGeneration == generation && pageFrameLocationSeen) awaitingPageFrame = false
        }, 2_000L)
    }

    private fun revealPageAfterFrame() {
        if (!awaitingPageFrame || !pageFrameLocationSeen) return
        val generation = pageFrameGeneration
        val view = attachedWebView
        if (view == null || !view.isAttachedToWindow) {
            awaitingPageFrame = false
        } else {
            view.postOnAnimation {
                if (pageFrameGeneration == generation) awaitingPageFrame = false
            }
        }
    }


    private fun recordWebDestination(target: String, failed: Boolean = false) {
        val current = navigationHistory.current as? TabDestination.Page
        if (target == ignoredPreviousLocation && current?.url != target) return
        if (current?.failed == true && !replaceNextWebLocation && target != current.url && !failed) return
        if (replaceNextWebLocation) {
            // A load or traversal already selected this entry. Gecko callbacks report the
            // document being displayed and must not change the address used to revisit it.
            if (current != null && current.failed != failed) {
                navigationHistory = navigationHistory.replaceCurrent(current.copy(failed = failed))
            }
        } else if (current?.url == target) {
            navigationHistory = navigationHistory.replaceCurrent(current.copy(failed = failed))
        } else {
            navigationHistory = navigationHistory.visit(TabDestination.Page(target, failed))
        }
    }
    private var geckoLocation: String? = null
    private var historyPosition: GeckoSession.HistoryDelegate.HistoryList? = null
    private var pendingLoadFlags = GeckoSession.LOAD_FLAGS_NONE
    var security by mutableStateOf<JSONObject?>(null)
        private set
    private val originSecurity = mutableMapOf<String, JSONObject>()
    fun securityFor(targetUrl: String): JSONObject? {
        val direct = security?.takeIf { it.optString("url").sameOriginAs(targetUrl) }
        if (direct != null) return direct
        val key = targetUrl.toHttpUriOrNull()?.httpOriginKey() ?: return null
        return originSecurity[key]
    }
    var mediaSecurity by mutableStateOf<JSONObject?>(null)
        private set
    private var pageCertificate by mutableStateOf<GeckoSession.ProgressDelegate.SecurityInformation?>(null)
    private var mediaCertificate by mutableStateOf<Pair<String, java.security.cert.X509Certificate>?>(null)
    private var rejectedCertificate by mutableStateOf<Pair<String, java.security.cert.X509Certificate>?>(null)
    var untrustedCertificateScreen by mutableStateOf(false)
        private set
    private var lastAcceptedCertificate by mutableStateOf<Pair<String, java.security.cert.X509Certificate>?>(null)
    val certificateRejected get() = rejectedCertificate?.first == displayUrl.substringBefore('#')
    val certificate get(): java.security.cert.X509Certificate? {
        if (certificateRejected) return rejectedCertificate?.second
        val currentHost = displayUrl.toHttpUriOrNull()?.httpHost?.normalizedHost().orEmpty()
        if (currentHost.isEmpty()) return null
        if (media != null) {
            return mediaCertificate?.takeIf { it.first == currentHost }?.second
                ?: lastAcceptedCertificate?.takeIf { it.first == currentHost }?.second
        }
        return pageCertificate?.takeIf {
            (it.origin?.toHttpUriOrNull()?.httpHost ?: (it.host as String?)).orEmpty().normalizedHost() == currentHost
        }?.certificate
            ?: lastAcceptedCertificate?.takeIf { it.first == currentHost }?.second
    }

    fun updateMediaSecurity(info: JSONObject) {
        mediaSecurity = info
    }

    fun updateMediaCertificate(responseUrl: String, cert: java.security.cert.X509Certificate?) {
        if (cert == null) return
        val certHost = responseUrl.toHttpUriOrNull()?.httpHost?.normalizedHost().orEmpty()
        if (certHost.isNotEmpty()) {
            mediaCertificate = certHost to cert
            lastAcceptedCertificate = certHost to cert
        }
    }

    fun openMedia(target: MediaTarget, cert: java.security.cert.X509Certificate? = null) {
        val entry = TabDestination.Video(target, cert)
        val requestedPage = navigationHistory.current as? TabDestination.Page
        navigationHistory = if (replaceNextWebLocation && requestedPage?.url == target.url) {
            navigationHistory.replaceCurrent(entry)
        } else navigationHistory.visitFromStartPage(TabDestination.Home, entry)
        presentMedia(entry)
    }

    private fun presentMedia(entry: TabDestination.Video) {
        val target = entry.target
        replaceNextWebLocation = false
        pendingUrl = null
        pendingHtml = null
        if (pipSession != null || pendingClonedPip) {
            exitClonedPip()
        }
        sendWebPipAction("pause", false)
        webMediaSession?.pause()
        session.setActive(false)
        applyDesktopSettings(desktopModeFor(target.url))
        media = target
        nativeHome = false
        mediaPositionMs = 0L
        mediaSecurity = null
        mediaCertificate = null
        updateMediaCertificate(target.url, entry.certificate)
        val uri = target.url.toHttpUriOrNull()
        if (uri != null) {
            val mediaTitle = uri.lastPathSegment?.takeIf { it.isNotBlank() }.orEmpty()
            history.recordSite(target.url, mediaTitle, executor, incognito)
        }
    }
    var failure by mutableStateOf<String?>(null)
        private set
    val hasBackEntry get() = navigationHistory.canGoBack
    val hasForwardEntry get() = navigationHistory.canGoForward

    private var mediaTarget by mutableStateOf<MediaTarget?>(null)
    var mediaPositionMs by mutableLongStateOf(0L)
    var embeddedMedia by mutableStateOf<EmbeddedMediaState?>(null)
    var pageMedia by mutableStateOf<MediaTarget?>(null)
    var pageMediaPositionMs by mutableLongStateOf(0L)

    fun updateEmbeddedMedia(payload: JSONObject) {
        val action = payload.optString("action")
        if (action == "clear") {
            embeddedMedia = null
            return
        }
        val rectObj = payload.optJSONObject("rect")
        val rect = if (rectObj != null) {
            val topRatio = rectObj.optDouble("topRatio", 0.0).toFloat()
            val heightRatio = rectObj.optDouble("heightRatio", 0.35).toFloat().coerceAtLeast(0.05f)
            EmbeddedMediaRect(
                leftRatio = rectObj.optDouble("leftRatio", 0.0).toFloat(),
                topRatio = topRatio,
                widthRatio = rectObj.optDouble("widthRatio", 1.0).toFloat().coerceAtLeast(0.05f),
                heightRatio = heightRatio,
                visible = rectObj.optBoolean("visible", true),
                topLeftRadiusRatio = rectObj.optDouble("topLeftRadiusRatio", 0.0).toFloat().coerceAtLeast(0f),
                topRightRadiusRatio = rectObj.optDouble("topRightRadiusRatio", 0.0).toFloat().coerceAtLeast(0f),
                bottomRightRadiusRatio = rectObj.optDouble("bottomRightRadiusRatio", 0.0).toFloat().coerceAtLeast(0f),
                bottomLeftRadiusRatio = rectObj.optDouble("bottomLeftRadiusRatio", 0.0).toFloat().coerceAtLeast(0f),
                clipTopRatio = rectObj.optDouble("clipTopRatio", topRatio.toDouble()).toFloat(),
                clipHeightRatio = rectObj.optDouble("clipHeightRatio", heightRatio.toDouble()).toFloat().coerceAtLeast(0f),
                jsScrollXRatio = rectObj.optDouble("jsScrollXRatio", 0.0).toFloat(),
                jsScrollYRatio = rectObj.optDouble("jsScrollYRatio", 0.0).toFloat()
            )
        } else {
            embeddedMedia?.rect ?: EmbeddedMediaRect(0f, 0.25f, 1f, 0.35f, true)
        }
        val mediaUrl = payload.optString("url")
        if (mediaUrl.toHttpUriOrNull() != null) {
            val rawMime = payload.optString("mime").takeIf { it.isNotBlank() }
            val referer = payload.optString("referer").takeIf { it.isNotBlank() }
            val resolvedMime = BrowserNetwork.mediaMime(mediaUrl, rawMime) ?: rawMime
            embeddedMedia = EmbeddedMediaState(MediaTarget(mediaUrl, resolvedMime, referer), rect)
        } else {
            embeddedMedia = EmbeddedMediaState(embeddedMedia?.target, rect)
        }
    }
    var media: MediaTarget?
        get() = mediaTarget
        set(value) {
            if (mediaTarget != null && mediaTarget != value) PipSessionHost.stopExoForTab(id)
            mediaTarget = value
        }
    val displayUrl get() = media?.url ?: url
    var mediaReload by mutableIntStateOf(0)
        private set
    val closeOnBack: Boolean = popup || openedFromTabId != null
    var mediaChoice by mutableStateOf<MediaTarget?>(null)
    var downloadChoice by mutableStateOf<ContextMenuTarget?>(null)
    var externalAppChoice by mutableStateOf<ExternalAppTarget?>(null)
    private var bypassExternalAppUrl: String? = null
    var fullscreen by mutableStateOf(false)
        private set
    var webPlaying by mutableStateOf(false)
        private set
    var webVideoPlaying by mutableStateOf(false)
        private set
    var webVideoAspect: Rational? = null
        private set
    var webPipExitRequested by mutableStateOf(false)
    var pageVideoPipRequested = false
    var webMediaSession by mutableStateOf<MediaSession?>(null)
        private set
    var webFeatures by mutableLongStateOf(MediaSession.Feature.NONE)
        private set
    var fullscreenAspect by mutableStateOf(Rational(16, 9))
        private set
    var videoPort by mutableStateOf<WebExtension.Port?>(null)
        private set
    var webPipRequested by mutableStateOf(false)
    var webPipUrl by mutableStateOf<Pair<String, Long>?>(null)
    var thumbnail by mutableStateOf<Bitmap?>(null)
        private set
    var webPipReturnTick by mutableIntStateOf(0)
    private var attachedWebView: BrowserGeckoView? = null
    private var allowNewSession = false
    private val pendingNavigationUrls = mutableListOf<String>()
    fun matchesPendingMediaUrl(targetUrl: String): Boolean =
        url == targetUrl || targetUrl in pendingNavigationUrls
    private var extensionReady = false
    private var pendingUrl: String? = null
    private var pendingHtml: ByteArray? = null
    private var pendingHtmlMime: String = "text/html"
    private var modeChangeUrl: String? = null
    private var modeTrace = 0

    private fun traceConnection(message: String) {
        if (BuildConfig.DEBUG) android.util.Log.d("BrowserEngineConnection", "tab=$id $message")
    }

    private fun traceMode(message: String) {
        if (BuildConfig.DEBUG && modeTrace > 0) android.util.Log.d("BrowserEngineMode", "tab=$id switch=$modeTrace $message")
    }
    private var mobilePageUrl: String? = null
    private var firstDesktopPage: String? = null
    private var modePageStarted = false

    var nativeHome by mutableStateOf(false)
        private set
    var focusedInputBottomRatio by mutableStateOf<Float?>(null)
        private set
    var atTop by mutableStateOf(true)
    var geckoScrollX by mutableIntStateOf(0)
    var geckoScrollY by mutableIntStateOf(0)
        private set
    var hasTextSelection by mutableStateOf(false)
    private var inspector: WebExtension? = null
    var homeLoading by mutableStateOf(false)
        private set

    private fun createSession() = GeckoSession(GeckoSessionSettings.Builder()
        .usePrivateMode(incognito)
        .viewportMode(viewport())
        .userAgentMode(userAgentMode())
        .userAgentOverride(BrowserNetwork.agent(desktop))
        .build())

    var session by mutableStateOf(createSession())
        private set
    var pipSession by mutableStateOf<GeckoSession?>(null)
        private set
    var pendingClonedPip by mutableStateOf(false)
        private set

    fun clearPipSession() {
        pendingClonedPip = false
        clonedPipVisible = false
        val old = pipSession
        pipSession = null
        if (old != null && PipSessionHost.session === old) {
            PipSessionHost.session = null
            PipSessionHost.closePip?.invoke()
        }
        if (old != null && old.isOpen) old.close()
    }

    private var discardClonedPip = false
    private var clonedPipVisible = false

    fun confirmClonedPip(cloned: GeckoSession) {
        if (pipSession !== cloned) return
        clonedPipVisible = true
        updateWebPip(supported = true, inPip = false)
    }

    private fun cancelClonedPipRequest() {
        discardClonedPip = true
        webPipRequested = false
    }

    fun requestClonedPip(onFailure: () -> Unit = {}) {
        if (pendingClonedPip || pipSession != null) return
        discardClonedPip = false
        pendingClonedPip = true
        updateWebPip(supported = true, inPip = false, clonedPip = true)
        PlatformPip.request(session) {
            if (!pendingClonedPip) return@request
            pendingClonedPip = false
            updateWebPip(supported = true, inPip = false, clonedPip = false)
            onFailure()
        }
    }

    fun exitClonedPip() {
        pendingClonedPip = false
        PlatformPip.exit(session) {
            clearPipSession()
        }
    }

    init {
        configureSession()
        PlatformPip.configure(session, runtime, onEnter = { cloned ->
            if (discardClonedPip) {
                cloned.close()
            } else {
                clearPipSession()
                pipSession = cloned
                launchClonedPip(appContext, this, cloned)
            }
        }, onExit = {
            clearPipSession()
        })
        if (!popup) {
            session.open(runtime)
            disableGeckoPictureInPicture(session)
        }
        if (!closeOnBack) navigationHistory = navigationHistory.visit(TabDestination.Home)
        if (!popup && restore.toHttpUriOrNull() != null) navigate(restore)
    }

    private fun disableGeckoPictureInPicture(targetSession: GeckoSession) {
        // GeckoView Nightly 164's default mPictureInPictureHandler can throw NPE in
        // VideoDetails(GeckoBundle) when Gecko omits the videoDetails bundle.
        // Wrap the BundleEventListener instead of unregistering it so PlatformPip still works.
        runCatching {
            val handlerField = targetSession.javaClass.getDeclaredField("mPictureInPictureHandler")
                .apply { isAccessible = true }
            val handler = handlerField.get(targetSession) ?: return
            if (java.lang.reflect.Proxy.isProxyClass(handler.javaClass)) return
            val dispatcher = runCatching {
                targetSession.javaClass.getDeclaredMethod("getEventDispatcher")
                    .apply { isAccessible = true }
                    .invoke(targetSession)
            }.getOrElse {
                targetSession.javaClass.getDeclaredField("mEventDispatcher")
                    .apply { isAccessible = true }
                    .get(targetSession)
            }
            val listenerClass = Class.forName("org.mozilla.gecko.util.BundleEventListener")
            val events = arrayOf(
                "GeckoView:PictureInPicture:Launch",
                "GeckoView:PictureInPicture:Close",
                "GeckoView:PictureInPicture:Available",
                "GeckoView:PictureInPicture:Resize"
            )
            val safeProxy = java.lang.reflect.Proxy.newProxyInstance(
                listenerClass.classLoader,
                arrayOf(listenerClass)
            ) { _, method, args ->
                if (method.name == "handleMessage") {
                    val eventName = args?.getOrNull(0) as? String
                    val bundle = args?.getOrNull(1)
                    if ((eventName == "GeckoView:PictureInPicture:Launch" ||
                            eventName == "GeckoView:PictureInPicture:Resize") && bundle != null
                    ) {
                        runCatching {
                            val existing = bundle.javaClass.getMethod("getBundle", String::class.java)
                                .invoke(bundle, "videoDetails")
                            if (existing == null) {
                                val dummy = bundle.javaClass.getConstructor().newInstance()
                                bundle.javaClass.getMethod("putBundle", String::class.java, dummy.javaClass)
                                    .invoke(bundle, "videoDetails", dummy)
                            }
                        }
                    }
                    try {
                        method.invoke(handler, *(args ?: emptyArray()))
                    } catch (e: java.lang.reflect.InvocationTargetException) {
                        if (e.cause !is NullPointerException) throw e.cause ?: e
                        android.util.Log.w("BrowserEnginePiP", "Ignored GeckoView PiP NPE", e.cause)
                    }
                    null
                } else {
                    method.invoke(handler, *(args ?: emptyArray()))
                }
            }
            dispatcher.javaClass.getMethod(
                "unregisterUiThreadListener",
                listenerClass,
                Array<String>::class.java
            ).invoke(dispatcher, handler, events)
            dispatcher.javaClass.getMethod(
                "registerUiThreadListener",
                listenerClass,
                Array<String>::class.java
            ).invoke(dispatcher, safeProxy, events)
            handlerField.set(targetSession, safeProxy)
        }
    }

    private fun configureSession() {
        session.historyDelegate = object : GeckoSession.HistoryDelegate {
            override fun onHistoryStateChange(
                session: GeckoSession, history: GeckoSession.HistoryDelegate.HistoryList
            ) {
                if (session !== this@BrowserSession.session) return
                historyPosition = history.takeIf { it.currentIndex in it.indices }
                traceConnection("history position=${history.currentIndex} entries=${history.size}")
            }
        }
        session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onAuthPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AuthPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val host = prompt.authOptions.uri?.toHttpUriOrNull()?.httpHost
                    ?: url.toHttpUriOrNull()?.httpHost
                    ?: "site"
                val message = prompt.message.orEmpty()
                val key = host
                pendingHttpAuth = PendingHttpAuth(
                    key = key,
                    host = host,
                    message = message,
                    initialUser = prompt.authOptions.username.orEmpty(),
                    initialPass = prompt.authOptions.password.orEmpty(),
                    onConfirm = { user, pass ->
                        result.complete(prompt.confirm(user, pass))
                    },
                    onDismiss = {
                        result.complete(prompt.dismiss())
                    }
                )
                return result
            }

            override fun onAlertPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AlertPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val host = url.toHttpUriOrNull()?.httpHost ?: "This page"
                pendingSiteDialog = PendingSiteDialog(
                    title = formatPromptTitle(prompt.title, host),
                    message = prompt.message.orEmpty(),
                    showCancel = false,
                    onConfirm = { result.complete(prompt.dismiss()) },
                    onDismiss = { result.complete(prompt.dismiss()) }
                )
                return result
            }

            override fun onButtonPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ButtonPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val host = url.toHttpUriOrNull()?.httpHost ?: "This page"
                pendingSiteDialog = PendingSiteDialog(
                    title = formatPromptTitle(prompt.title, host),
                    message = prompt.message.orEmpty(),
                    showCancel = true,
                    onConfirm = { result.complete(prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE)) },
                    onDismiss = { result.complete(prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE)) }
                )
                return result
            }

            override fun onTextPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.TextPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                if (prompt.message == "__be_exo__") {
                    val payload = runCatching { JSONObject(prompt.defaultValue.orEmpty()) }.getOrNull()
                    if (payload != null) {
                        traceConnection("exo_handoff action=${payload.optString("action")} url=${payload.optString("url")}")
                        if (payload.optBoolean("embedded", false) || payload.optString("action") == "rect" || payload.optString("action") == "clear") {
                            updateEmbeddedMedia(payload)
                        } else {
                            val mediaUrl = payload.optString("url")
                            val rawMime = payload.optString("mime").takeIf { it.isNotBlank() }
                            val referer = payload.optString("referer").takeIf { it.isNotBlank() }
                            if (mediaUrl.toHttpUriOrNull() != null && media == null) {
                                val resolvedMime = BrowserNetwork.mediaMime(mediaUrl, rawMime) ?: rawMime
                                openMedia(MediaTarget(mediaUrl, resolvedMime, referer))
                            }
                        }
                    }
                    return GeckoResult.fromValue(prompt.confirm(""))
                }
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val host = url.toHttpUriOrNull()?.httpHost ?: "This page"
                pendingSiteDialog = PendingSiteDialog(
                    title = formatPromptTitle(prompt.title, host),
                    message = prompt.message.orEmpty(),
                    showCancel = true,
                    isTextInput = true,
                    initialText = prompt.defaultValue.orEmpty(),
                    onConfirm = { text -> result.complete(prompt.confirm(text)) },
                    onDismiss = { result.complete(prompt.dismiss()) }
                )
                return result
            }

            override fun onFilePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.FilePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> = filePicker.open(prompt)

            override fun onChoicePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ChoicePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val flat = buildList {
                    fun addChoices(arr: Array<out GeckoSession.PromptDelegate.ChoicePrompt.Choice>?, indent: Boolean = false) {
                        if (arr == null) return
                        for (c in arr) {
                            when {
                                c.separator -> add(ChoiceOption("", "", false, true, isSeparator = true))
                                !c.items.isNullOrEmpty() -> {
                                    add(ChoiceOption("", c.label.orEmpty(), false, true, isGroupHeader = true))
                                    addChoices(c.items, indent = true)
                                }
                                else -> add(
                                    ChoiceOption(
                                        id = c.id.orEmpty(),
                                        label = (if (indent) "  " else "") + c.label.orEmpty(),
                                        selected = c.selected,
                                        disabled = c.disabled
                                    )
                                )
                            }
                        }
                    }
                    addChoices(prompt.choices)
                }
                val multiple = prompt.type == GeckoSession.PromptDelegate.ChoicePrompt.Type.MULTIPLE
                pendingChoicePrompt = PendingChoicePrompt(
                    title = formatPromptTitle(prompt.title?.takeIf { it.isNotBlank() } ?: prompt.message, "Select an option"),
                    multiple = multiple,
                    options = flat,
                    onConfirmSingle = { id -> result.complete(prompt.confirm(id)) },
                    onConfirmMultiple = { ids -> result.complete(prompt.confirm(ids)) },
                    onDismiss = { result.complete(prompt.dismiss()) }
                )
                return result
            }
        }
        disableGeckoPictureInPicture(session)
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession, url: String?, perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                if (session !== this@BrowserSession.session) return
                val previousLocation = geckoLocation
                geckoLocation = url
                if (homeEntryActive || media != null) return
                if (url != null && (url == this@BrowserSession.url || url != ignoredPreviousLocation && url != "about:blank")) {
                    notePageFrameLocation()
                    if (restoringGeckoHistory && url == this@BrowserSession.url) {
                        restoringGeckoHistory = false
                        revealPageAfterFrame()
                    }
                }
                if (url?.toHttpUriOrNull() == null) return
                val current = navigationHistory.current as? TabDestination.Page
                if (url == ignoredPreviousLocation && current?.url != url) return
                if (current?.failed == true && !replaceNextWebLocation) return
                if (automaticWebRedirect == url && current != null) {
                    // Redirecting documents must not remain between the user and the previous page.
                    navigationHistory = navigationHistory.replaceCurrent(TabDestination.Page(url))
                    automaticWebRedirect = null
                } else {
                    recordWebDestination(url)
                }
                redirectChainFromUserGesture = false
                if (desktopPreference(previousLocation.orEmpty()) != desktopPreference(url)) {
                    applyDesktopSettings(desktopModeFor(url))
                }
                webLocationObserved = true
                if (pageLoading) replaceNextWebLocation = true
                val changed = this@BrowserSession.url != url
                this@BrowserSession.url = url
                PasswordManager.activeSuggestions = emptyList()
                if (changed) {
                    pendingNavigationUrls.add(url)
                    attachedWebView?.postDelayed({ captureThumbnail() }, 600)
                }
            }

            override fun onLoadRequest(
                session: GeckoSession, request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<org.mozilla.geckoview.AllowOrDeny>? {
                if (session !== this@BrowserSession.session) {
                    return GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                }
                if (homeEntryActive) return GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                if (request.uri.startsWith("https://browserengine.exo/")) {
                    val payload = runCatching {
                        val raw = Uri.parse(request.uri).getQueryParameter("p").orEmpty()
                        JSONObject(raw)
                    }.getOrNull()
                    if (payload != null) {
                        traceConnection("exo_handoff action=${payload.optString("action")} url=${payload.optString("url")}")
                        if (payload.optBoolean("embedded", false) || payload.optString("action") == "rect" || payload.optString("action") == "clear") {
                            updateEmbeddedMedia(payload)
                        } else {
                            val mediaUrl = payload.optString("url")
                            val rawMime = payload.optString("mime").takeIf { it.isNotBlank() }
                            val referer = payload.optString("referer").takeIf { it.isNotBlank() }
                            if (mediaUrl.toHttpUriOrNull() != null && media == null) {
                                val resolvedMime = BrowserNetwork.mediaMime(mediaUrl, rawMime) ?: rawMime
                                openMedia(MediaTarget(mediaUrl, resolvedMime, referer))
                            }
                        }
                    }
                    return GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                }
                if (request.uri == bypassExternalAppUrl) {
                    bypassExternalAppUrl = null
                } else {
                    when (val external = resolveExternalNavigation(
                        appContext, request.uri, url, request.triggerUri, request.hasUserGesture, bypassExternalAppUrl
                    )) {
                        is ExternalNavigationResult.Prompt -> {
                            val target = external.target
                            if (preferences.getBoolean(OPEN_EXTERNAL_APPS_DIRECTLY, false)) {
                                val launched = runCatching { appContext.startActivity(target.intent) }.isSuccess
                                if (launched) {
                                    return GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                                }
                                if (target.fallbackUrl != null && request.uri.toHttpUriOrNull() == null) {
                                    bypassExternalAppUrl = target.fallbackUrl
                                    session.loadUri(target.fallbackUrl)
                                    return GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                                }
                            } else {
                                externalAppChoice = target
                                if (request.uri.toHttpUriOrNull() == null) {
                                    if (target.fallbackUrl != null) {
                                        bypassExternalAppUrl = target.fallbackUrl
                                        session.loadUri(target.fallbackUrl)
                                    }
                                    return GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                                }
                            }
                        }
                        is ExternalNavigationResult.Fallback -> {
                            bypassExternalAppUrl = external.url
                            session.loadUri(external.url)
                            return GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                        }
                        ExternalNavigationResult.Deny -> {
                            return GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                        }
                        null -> Unit
                    }
                }
                if (request.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_NEW) {
                    traceConnection("onLoadRequest new_win gesture=${request.hasUserGesture} redirect=${request.isRedirect} uri=${request.uri}")
                    allowNewSession = request.hasUserGesture
                    if (!allowNewSession) {
                        traceConnection("new_window no_gesture uri=${request.uri}")
                        if (request.uri.toHttpUriOrNull() != null && redirectChainFromUserGesture) {
                            session.loadUri(request.uri)
                        }
                        return GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                    }
                } else {
                    allowNewSession = false
                    val source = geckoLocation
                    val currentPage = navigationHistory.current as? TabDestination.Page
                    if (!request.isRedirect) {
                        redirectChainFromUserGesture = request.hasUserGesture
                        automaticWebRedirect = null
                    } else {
                        automaticWebRedirect = request.uri.takeIf { target ->
                            !redirectChainFromUserGesture && !request.hasUserGesture && target.toHttpUriOrNull() != null &&
                                (automaticWebRedirect != null || source != null && source != target && currentPage?.url == source)
                        }
                    }
                    if (!request.isRedirect) pendingNavigationUrls.clear()
                    pendingNavigationUrls.add(request.uri)
                    if (request.uri.toHttpUriOrNull() != null) {
                        applyDesktopSettings(desktopModeFor(request.uri))
                    }
                }
                val isStreamPlaylist = request.uri.substringBefore('?').substringBefore('#').let { p ->
                    p.endsWith(".m3u8", ignoreCase = true) || p.endsWith(".mpd", ignoreCase = true)
                }
                if (isStreamPlaylist && request.uri.toHttpUriOrNull() != null) {
                    val mime = BrowserNetwork.mediaMime(request.uri, null)
                    openMedia(MediaTarget(request.uri, mime, request.triggerUri))
                    return GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                }
                return null
            }

            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                val allowed = allowNewSession
                allowNewSession = false
                traceConnection("onNewSession allowed=$allowed uri=$uri")
                if (!allowed) return null
                return GeckoResult.fromValue(openPopup(uri))
            }

            override fun onLoadError(session: GeckoSession, uri: String?, error: WebRequestError): GeckoResult<String>? {
                if (session !== this@BrowserSession.session) return null
                if (homeEntryActive || media != null) return null
                if (uri?.toHttpUriOrNull() != null) {
                    val current = navigationHistory.current as? TabDestination.Page
                    if (uri == ignoredPreviousLocation && uri != current?.url) return null
                    recordWebDestination(uri, failed = true)
                    replaceNextWebLocation = false
                    ignoredPreviousLocation = null
                    url = uri
                    applyDesktopSettings(desktopModeFor(uri))
                    pageFrameLocationSeen = true
                    traceConnection("navigation error code=${error.code}")
                }
                preDownloadSnapshot = null
                rejectedCertificate = uri
                    ?.takeIf { it.toHttpUriOrNull()?.scheme.equals("https", true) }
                    ?.let { failedUrl -> error.certificate?.let { failedUrl.substringBefore('#') to it } }
                val certHost = uri?.toHttpUriOrNull()?.httpHost?.normalizedHost().orEmpty()
                if (certHost.isNotEmpty() && error.certificate != null) {
                    lastAcceptedCertificate = certHost to error.certificate!!
                }
                finishHomeLoading()
                security = null
                return when (error.code) {
                    WebRequestError.ERROR_SECURITY_BAD_CERT, WebRequestError.ERROR_BAD_HSTS_CERT -> {
                        untrustedCertificateScreen = true
                        val query = if (error.code == WebRequestError.ERROR_BAD_HSTS_CERT) "?hsts" else ""
                        val page = if (useCustomCertificateWarning()) "certificate-warning.html" else "certificate.html"
                        GeckoResult.fromValue("resource://android/assets/errors/$page$query")
                    }
                    WebRequestError.ERROR_SECURITY_SSL -> {
                        if (useCustomCertificateWarning()) {
                            GeckoResult.fromValue("resource://android/assets/errors/certificate-warning.html?tls")
                        } else {
                            failure = "A secure connection could not be established."
                            GeckoResult.fromValue(LOAD_ERROR_URI)
                        }
                    }
                    else -> {
                        failure = describeWebRequestError(error)
                        GeckoResult.fromValue(LOAD_ERROR_URI)
                    }
                }
            }
        }

        session.scrollDelegate = object : GeckoSession.ScrollDelegate {
            override fun onScrollChanged(session: GeckoSession, scrollX: Int, scrollY: Int) {
                if (session === this@BrowserSession.session) {
                    geckoScrollX = scrollX
                    geckoScrollY = scrollY
                    if (scrollY > 2) atTop = false
                }
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (session === this@BrowserSession.session && !homeEntryActive && media == null) findDocument++
                if (session === this@BrowserSession.session && !homeEntryActive && media == null && url.toHttpUriOrNull() != null) {
                    val current = navigationHistory.current as? TabDestination.Page
                    if (url == ignoredPreviousLocation && current?.url != url) return
                    if (current?.failed == true && current.url == url) replaceNextWebLocation = true
                    rejectedCertificate = null
                    untrustedCertificateScreen = false
                    modePageStarted = true
                    attachedWebView?.resetContextPress()
                    downloadChoice = null
                    mediaChoice = null
                    traceConnection("start")
                    traceMode("pageStart")
                    capturePreDownloadSnapshot()
                    this@BrowserSession.url = url
                    embeddedMedia = null
                    pageMedia = null
                    pageMediaPositionMs = 0L
                    PasswordManager.activeSuggestions = emptyList()
                    title = ""
                    thumbnail = null
                    fullscreen = false
                    webPipRequested = false
                    webPlaying = false
                    focusedInputBottomRatio = null
                    atTop = true
                    geckoScrollX = 0
                    geckoScrollY = 0
                    hasTextSelection = false
                    webVideoPlaying = false
                    webVideoAspect = null
                    webMediaSession = null
                    webFeatures = MediaSession.Feature.NONE
                    fullscreenAspect = Rational(16, 9)
                    security = security?.takeIf { it.optString("url").sameOriginAs(url) }
                    failure = null
                    pageLoading = true
                    progress = 0
                }
            }

            override fun onSecurityChange(
                session: GeckoSession, securityInfo: GeckoSession.ProgressDelegate.SecurityInformation
            ) {
                if (session === this@BrowserSession.session && !nativeHome) pageCertificate = securityInfo
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                if (session === this@BrowserSession.session && pageLoading) {
                    this@BrowserSession.progress = progress
                }
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                if (session !== this@BrowserSession.session) return
                if (homeEntryActive || media != null) return
                traceConnection("stop success=$success hasReport=${securityFor(url) != null}")
                traceMode("pageStop success=$success hasInspectorReport=${security != null}")
                if (success && modePageStarted && desktop && mobilePageUrl != null && firstDesktopPage == null) {
                    firstDesktopPage = url.substringBefore('#')
                }
                if (success && url.toHttpUriOrNull() != null) {
                    history.recordSite(url, title, executor, incognito)
                }
                if (success && (!replaceNextWebLocation || webLocationObserved)) {
                    pendingNavigationUrls.clear()
                    replaceNextWebLocation = false
                    ignoredPreviousLocation = null
                }
                preDownloadSnapshot = null
                pageLoading = false
                progress = 100
                revealPageAfterFrame()
                if (success) {
                    attachedWebView?.post { captureThumbnail() }
                    attachedWebView?.postDelayed({ captureThumbnail() }, 350)
                }
            }
        }

        session.mediaSessionDelegate = object : MediaSession.Delegate {
            override fun onActivated(session: GeckoSession, mediaSession: MediaSession) {
                webMediaSession = mediaSession
            }

            override fun onDeactivated(session: GeckoSession, mediaSession: MediaSession) {
                if (webMediaSession !== mediaSession) return
                webMediaSession = null
                webPlaying = false
                webFeatures = MediaSession.Feature.NONE
            }

            override fun onFeatures(session: GeckoSession, mediaSession: MediaSession, features: Long) {
                webMediaSession = mediaSession
                webFeatures = features
            }

            override fun onPlay(session: GeckoSession, mediaSession: MediaSession) { webPlaying = true }
            override fun onPause(session: GeckoSession, mediaSession: MediaSession) { webPlaying = false }
            override fun onStop(session: GeckoSession, mediaSession: MediaSession) { webPlaying = false }

            override fun onFullscreen(
                session: GeckoSession, mediaSession: MediaSession, enabled: Boolean, meta: MediaSession.ElementMetadata?
            ) {
                fullscreenAspect = if (enabled && meta != null) videoAspect(meta.width, meta.height)
                else Rational(16, 9)
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onFirstComposite(session: GeckoSession) {
                if (session === this@BrowserSession.session && !homeEntryActive && media == null && !pageLoading) {
                    revealPageAfterFrame()
                }
            }

            override fun onFirstContentfulPaint(session: GeckoSession) {
                if (session === this@BrowserSession.session && !homeEntryActive && media == null) {
                    revealPageAfterFrame()
                }
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                fullscreen = fullScreen
            }

            override fun onTitleChange(session: GeckoSession, title: String?) {
                this@BrowserSession.title = title.orEmpty()
                if (!nativeHome && !title.isNullOrBlank() && url.toHttpUriOrNull() != null) {
                    history.recordSite(url, title, executor, incognito)
                }
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                val rawType = response.headers.entries
                    .firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }
                    ?.value?.substringBefore(';')?.trim()?.lowercase()
                val disposition = response.headers.entries
                    .firstOrNull { it.key.equals("Content-Disposition", ignoreCase = true) }
                    ?.value
                val mime = BrowserNetwork.mediaMime(response.uri, rawType)
                val attachment = disposition?.substringBefore(';')?.trim()?.equals("attachment", ignoreCase = true) == true
                val forcedDownload = attachment ||
                    rawType == "application/octet-stream" ||
                    rawType == "application/force-download"
                traceConnection("onExternalResponse status=${response.statusCode} type=$rawType disp=$disposition forced=$forcedDownload uri=${response.uri}")
                val isDataOrBlob = response.uri.startsWith("data:", ignoreCase = true) ||
                    response.uri.startsWith("blob:", ignoreCase = true)
                if (!forcedDownload && mime != null && response.uri.toHttpUriOrNull() != null) {
                    response.body?.let { runCatching { it.close() } }
                    pendingNavigationUrls.clear()
                    restorePreDownloadSnapshot()
                    openMedia(MediaTarget(response.uri, mime), response.certificate)
                } else if ((response.statusCode in 200..299 || (isDataOrBlob && response.statusCode == 0)) && response.body != null) {
                    history.suppressDownloadUrl(response.uri)
                    pendingNavigationUrls.forEach(history::suppressDownloadUrl)
                    pendingNavigationUrls.clear()
                    restorePreDownloadSnapshot()
                    downloads.receive(response, incognito)
                } else {
                    response.body?.let { runCatching { it.close() } }
                }
            }

            override fun onContextMenu(
                session: GeckoSession, screenX: Int, screenY: Int,
                element: GeckoSession.ContentDelegate.ContextElement
            ) {
                if (session !== this@BrowserSession.session || homeEntryActive || media != null ||
                    attachedWebView?.consumeContextPress() != true
                ) return
                val source = element.srcUri?.takeIf { it.toHttpUriOrNull() != null }
                if (source != null && (element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_VIDEO ||
                    element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_AUDIO)
                ) {
                    mediaChoice = MediaTarget(source, BrowserNetwork.mediaMime(source, null), element.baseUri)
                } else {
                    val imageUrl = source?.takeIf {
                        element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE
                    }
                    val linkUrl = element.linkUri?.takeIf { it.toHttpUriOrNull() != null }
                    if (imageUrl != null || linkUrl != null) {
                        downloadChoice = ContextMenuTarget(imageUrl = imageUrl, linkUrl = linkUrl)
                    } else if (source != null) {
                        downloadChoice = ContextMenuTarget(linkUrl = source)
                    }
                }
            }
        }

    }

    fun startInspector(extension: WebExtension?) {
        inspector = extension
        if (extension != null) {
            val inspectedSession = session
            inspectedSession.webExtensionController.setMessageDelegate(extension, object : WebExtension.MessageDelegate {
                override fun onMessage(nativeApp: String, message: Any, sender: WebExtension.MessageSender): GeckoResult<Any>? {
                    if (session !== inspectedSession || nativeHome || message !is JSONObject) return null
                    if (message.optString("event") == "pageshow") {
                        traceConnection(
                            "pageshow protocol=${message.optString("nextHopProtocol")} " +
                                "serviceWorker=${message.optBoolean("serviceWorker")}"
                        )
                        traceMode(
                            "pageshow jsUa=${message.optString("userAgent")} " +
                                "width=${message.optInt("width")} screenWidth=${message.optInt("screenWidth")} " +
                                "viewport=${message.optString("viewport")} protocol=${message.optString("nextHopProtocol")} " +
                                "serviceWorker=${message.optBoolean("serviceWorker")} workerStart=${message.optDouble("workerStart", 0.0)}"
                        )
                    } else if (message.optString("event") == "empty_http_error") {
                        val code = message.optInt("statusCode", 0)
                        if (code >= 400 && failure == null) {
                            failure = describeHttpStatusError(code)
                        }
                    } else if (message.optString("event") == "pull_state") {
                        atTop = message.optBoolean("atTop", true)
                    } else if (message.optString("event") == "embedded_media") {
                        updateEmbeddedMedia(message)
                    } else if (message.optString("event") == "page_media") {
                        val mediaUrl = message.optString("url")
                        val rawMime = message.optString("mime").takeIf { it.isNotBlank() }
                        val referer = message.optString("referer").takeIf { it.isNotBlank() }
                        if (mediaUrl.toHttpUriOrNull() != null && media == null) {
                            val resolvedMime = BrowserNetwork.mediaMime(mediaUrl, rawMime) ?: rawMime
                            pageMedia = MediaTarget(mediaUrl, resolvedMime, referer)
                            pageMediaPositionMs = message.optLong("positionMs", 0L).coerceAtLeast(0L)
                        }
                    } else if (message.optString("event") == "open_media_document") {
                        val mediaUrl = message.optString("url")
                        val rawMime = message.optString("mime").takeIf { it.isNotBlank() }
                        val referer = message.optString("referer").takeIf { it.isNotBlank() }
                        val fromElement = message.optBoolean("fromElement", false)
                        if (mediaUrl.toHttpUriOrNull() != null && media == null) {
                            val resolvedMime = BrowserNetwork.mediaMime(mediaUrl, rawMime) ?: rawMime
                            if (!fromElement) {
                                if (navigationHistory.canGoBack) {
                                    session.goBack()
                                } else {
                                    session.stop()
                                }
                                replaceNextWebLocation = true
                            }
                            openMedia(MediaTarget(mediaUrl, resolvedMime, referer))
                        }
                    } else if (message.optString("event") == "focused_rect") {
                        focusedInputBottomRatio = if (message.optBoolean("active", false)) {
                            message.optDouble("bottomRatio", Double.NaN)
                                .takeIf { !it.isNaN() }
                                ?.toFloat()
                                ?.coerceIn(0f, 1f)
                        } else {
                            null
                        }
                    } else {
                        traceConnection(
                            "${message.optString("event").ifBlank { "report" }} " +
                                "redirects=${message.optInt("redirects")} status=${message.optInt("statusCode").takeIf { it > 0 } ?: "unknown"} " +
                                "events=${message.optJSONArray("stages")} http=${message.optString("http")} " +
                                "tls=${message.optString("tls")} hasIp=${message.optString("ip").isNotEmpty()} " +
                                "fromCache=${message.optBoolean("fromCache")}"
                        )
                        traceMode(
                            "request requestUa=${message.optString("requestUserAgent")} http=${message.optString("http")} " +
                                "tls=${message.optString("tls")} hasIp=${message.optString("ip").isNotEmpty()} " +
                                "fromCache=${message.optBoolean("fromCache")}"
                        )
                        if (message.optString("http").isNotEmpty() || message.optString("tls").isNotEmpty() ||
                            message.optString("navProtocol").isNotEmpty() || message.optString("ip").isNotEmpty()
                        ) {
                            security = message
                            message.optString("url").toHttpUriOrNull()?.httpOriginKey()?.let { key ->
                                val existing = originSecurity[key]
                                val hasTlsOrHttp = message.optString("tls").isNotEmpty() ||
                                    message.optString("cipher").isNotEmpty() ||
                                    message.optString("http").isNotEmpty()
                                if (hasTlsOrHttp || existing == null || existing.optString("tls").isEmpty()) {
                                    originSecurity[key] = message
                                }
                            }
                        }
                    }
                    return GeckoResult.fromValue<Any>(true)
                }
            }, "connection")
        }
        if (extension != null) {
            session.webExtensionController.setMessageDelegate(extension, object : WebExtension.MessageDelegate {
                override fun onConnect(port: WebExtension.Port) {
                    videoPort = port
                    port.setDelegate(object : WebExtension.PortDelegate {
                        override fun onPortMessage(message: Any, port: WebExtension.Port) {
                            if (videoPort !== port) return
                            if (message == "pip") webPipRequested = true
                            else if (message is JSONObject) {
                                when (message.optString("action")) {
                                    "page_pip" -> {
                                        if (media == null && !homeEntryActive && url.isNotEmpty()) {
                                            pageVideoPipRequested = true
                                            webPipRequested = true
                                        } else {
                                            rejectPageVideoPip()
                                        }
                                    }
                                    "page_pip_exit" -> webPipExitRequested = true
                                    "page_pip_diagnostic" -> {
                                        val stage = message.optString("stage")
                                        if (stage == "page_api_install_failed") {
                                            android.util.Log.d("BrowserEnginePiP", stage)
                                        }
                                    }
                                    "video_state" -> {
                                        webVideoPlaying = message.optBoolean("playing")
                                        val width = message.optLong("width")
                                        val height = message.optLong("height")
                                        webVideoAspect = if (width > 0 && height > 0) videoAspect(width, height) else null
                                    }
                                    "pip_url" -> {
                                        val u = message.optString("url")
                                        if (u.isNotBlank()) webPipUrl = u to message.optLong("positionMs", 0L)
                                    }
                                    "pip_time" -> {
                                        val sec = message.optDouble("currentTime", -1.0)
                                        if (sec >= 0.0) webTimeSec = sec
                                    }
                                    "login_submit" -> {
                                        val origin = message.optString("origin")
                                        val user = message.optString("username")
                                        val pass = message.optString("password")
                                        if (origin.isNotBlank() && pass.isNotBlank()) {
                                            PasswordManager.pendingSubmit = SavedLogin(origin, user, pass)
                                        }
                                    }
                                    "login_focus" -> {
                                        val domain = message.optString("domain")
                                        if (domain.isNotBlank()) {
                                            PasswordManager.pendingFocusDomain = domain
                                        }
                                    }
                                    "login_blur" -> {
                                        PasswordManager.pendingFocusDomain = null
                                        PasswordManager.activeSuggestions = emptyList()
                                    }
                                }
                            }
                        }

                        override fun onDisconnect(port: WebExtension.Port) {
                            if (videoPort !== port) return
                            videoPort = null
                            webVideoPlaying = false
                            webVideoAspect = null
                            pageVideoPipRequested = false
                            webPipRequested = false
                        }
                    })
                }
            }, "video")
        }
        extensionReady = true
        dispatchPendingLoad()
    }

    private fun dispatchPendingLoad() {
        if (!extensionReady) return
        val target = pendingUrl
        val flags = pendingLoadFlags
        pendingLoadFlags = GeckoSession.LOAD_FLAGS_NONE
        pendingUrl = null
        val htmlBytes = pendingHtml
        val htmlMime = pendingHtmlMime
        pendingHtml = null
        pendingHtmlMime = "text/html"
        when {
            htmlBytes != null -> session.load(GeckoSession.Loader().data(htmlBytes, htmlMime))
            target != null -> session.load(GeckoSession.Loader().uri(target).flags(flags))
        }
    }

    fun rejectPageVideoPip() {
        videoPort?.postMessage(JSONObject().put("action", "page_pip_rejected"))
    }

    fun updateWebPip(supported: Boolean, inPip: Boolean, clonedPip: Boolean = pipSession != null) {
        videoPort?.postMessage(
            JSONObject()
                .put("supported", supported)
                .put("inPip", inPip)
                .put("clonedPip", clonedPip)
                .put("clonedPipSupported", supported && PlatformPip.isSupported)
                .put("pipActive", clonedPipVisible)
        )
    }

    var webTimeSec: Double = 0.0

    fun getInspectorExtension(): WebExtension? = inspector
    fun getGeckoRuntime(): GeckoRuntime = runtime

    fun sendWebPipPlaceholder(active: Boolean, seekSec: Double = 0.0, resume: Boolean = false) {
        videoPort?.postMessage(
            JSONObject()
                .put("action", "pip_placeholder")
                .put("active", active)
                .put("seekSec", seekSec)
                .put("resume", resume)
        )
    }

    fun sendWebPipAction(action: String, playing: Boolean) {
        webPlaying = playing
        videoPort?.postMessage(JSONObject().put("action", action))
    }

    fun releaseForPip() {
        attachedWebView?.releaseSession()
    }

    fun reattachAfterPip() {
        attachedWebView?.let { view ->
            if (view.session !== session) view.setSession(session)
        }
        webPipReturnTick++
    }

    fun detachWebView(view: BrowserGeckoView) {
        if (attachedWebView === view) attachedWebView = null
    }

    fun captureThumbnail() {
        val view = attachedWebView ?: return
        if (nativeHome || media != null || url.isEmpty()) return
        runCatching {
            view.capturePixels().accept({ bmp ->
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    val maxW = 480
                    if (bmp.width > maxW) {
                        thumbnailExecutor.execute {
                            val h = (bmp.height * (maxW.toFloat() / bmp.width)).toInt().coerceAtLeast(1)
                            val scaled = Bitmap.createScaledBitmap(bmp, maxW, h, true)
                            if (scaled !== bmp) bmp.recycle()
                            pageFrameHandler.post { thumbnail = scaled }
                        }
                    } else {
                        thumbnail = bmp
                    }
                }
            }, {})
        }
    }

    private companion object {
        private val thumbnailExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()
    }

    fun close() {
        pageFrameHandler.removeCallbacksAndMessages(null)
        PipSessionHost.stopExoForTab(id)
        embeddedMedia = null
        pageMedia = null
        pageMediaPositionMs = 0L
        mediaTarget = null
        attachedWebView = null
        clearPipSession()
        if (session.isOpen) session.close()
    }

    private fun viewport() = if (desktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
        else GeckoSessionSettings.VIEWPORT_MODE_MOBILE

    private fun userAgentMode() = if (desktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        else GeckoSessionSettings.USER_AGENT_MODE_MOBILE

    private fun desktopPreference(url: String): String? =
        url.toHttpUriOrNull()?.httpEndpointKey()?.let { "desktop_site:$it" }

    private fun desktopModeFor(url: String): Boolean =
        desktopPreference(url)?.let { preferences.getBoolean(it, false) } ?: false

    private fun applyDesktopSettings(value: Boolean): Boolean {
        if (desktop == value) return false
        desktop = value
        session.settings.setUserAgentMode(userAgentMode())
        session.settings.setUserAgentOverride(BrowserNetwork.agent(desktop))
        session.settings.setViewportMode(viewport())
        return true
    }

    fun setDesktopMode(value: Boolean) {
        val address = displayUrl
        val key = desktopPreference(address) ?: return
        if (value) preferences.edit().putBoolean(key, true).apply()
        else preferences.edit().remove(key).apply()
        refreshDesktopMode(address, value)
    }

    private fun syncDesktopMode(): Boolean {
        val address = displayUrl
        return refreshDesktopMode(address, desktopModeFor(address))
    }

    private fun refreshDesktopMode(address: String, value: Boolean): Boolean {
        if (desktop == value || address.toHttpUriOrNull() == null) return false
        val target = if (!value && address.substringBefore('#') == firstDesktopPage) {
            mobilePageUrl?.takeIf { desktopPreference(it) == desktopPreference(address) } ?: address
        } else address
        mobilePageUrl = target.takeIf { value }
        firstDesktopPage = null
        modeTrace++
        traceMode("switch desktop=$value expectedUa=${BrowserNetwork.agent(value)}")
        if (media != null) {
            applyDesktopSettings(value)
            PipSessionHost.stopExoForTab(id)
            mediaReload++
        } else {
            desktop = value
            failure = null
            security = null
            replaceWebSession()
            modeChangeUrl = target
        }
        return true
    }

    fun onWebViewAttached(attachedSession: GeckoSession, view: BrowserGeckoView? = null) {
        if (view != null) attachedWebView = view
        if (session !== attachedSession) return
        if (media == null) attachedSession.setActive(true)
        val target = modeChangeUrl ?: return
        modeChangeUrl = null
        modePageStarted = false
        url = target
        traceMode("attached userAgentMode=${session.settings.userAgentMode} viewportMode=${session.settings.viewportMode} override=${session.settings.userAgentOverride}")
        session.load(GeckoSession.Loader().uri(target).flags(GeckoSession.LOAD_FLAGS_BYPASS_CACHE))
    }

    fun navigate(address: String) {
        val value = address.trim()
        if (value.isEmpty()) return
        if (value.startsWith("file://", ignoreCase = true) || value.startsWith("/")) {
            val fileUrl = if (value.startsWith("/")) "file://$value" else value
            val mime = BrowserNetwork.mediaMime(fileUrl, null)
            if (mime != null) {
                openMedia(MediaTarget(fileUrl, mime))
                return
            }
            val path = Uri.parse(fileUrl).path
            val bytes = if (path != null) runCatching { java.io.File(path).takeIf { it.canRead() }?.readBytes() }.getOrNull() else null
            if (bytes != null) {
                openLocalHtml(bytes, fileUrl)
            } else {
                openLocalUri(fileUrl)
            }
            return
        }
        val isSearch = value.toHttpUriOrNull() == null &&
            !(value.none(Char::isWhitespace) && ("." in value || value.startsWith("[") || value.startsWith("localhost")) &&
                "https://$value".toHttpUriOrNull() != null)
        val target = when {
            value.toHttpUriOrNull() != null -> value
            !isSearch -> "https://$value"
            else -> "https://www.google.com/search?q=${Uri.encode(value)}"
        }
        if (isSearch) history.recordSearch(value, target, incognito)
        val mime = BrowserNetwork.mediaMime(target, null)
        if (mime != null) {
            openMedia(MediaTarget(target, mime))
            return
        }
        openLocalUri(target)
    }

    private fun detectHtmlCharset(bytes: ByteArray): java.nio.charset.Charset? {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return Charsets.UTF_8
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return Charsets.UTF_16LE
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return Charsets.UTF_16BE
        }
        val head = bytes.copyOfRange(0, minOf(bytes.size, 4096)).toString(Charsets.ISO_8859_1)
        val metaCharset = Regex("""<meta\b[^>]*\bcharset\s*=\s*["']?\s*([A-Za-z0-9._-]+)""", RegexOption.IGNORE_CASE)
            .find(head)?.groupValues?.get(1)
            ?: Regex("""<meta\b[^>]*\bcontent\s*=\s*["'][^"']*?\bcharset\s*=\s*([A-Za-z0-9._-]+)""", RegexOption.IGNORE_CASE)
                .find(head)?.groupValues?.get(1)
            ?: Regex("""<\?xml\b[^>]*\bencoding\s*=\s*["']([A-Za-z0-9._-]+)["']""", RegexOption.IGNORE_CASE)
                .find(head)?.groupValues?.get(1)
        return metaCharset?.let { runCatching { java.nio.charset.Charset.forName(it) }.getOrNull() }
    }

    fun openLocalHtml(bytes: ByteArray, displayLabel: String) {
        val declaredCharset = detectHtmlCharset(bytes)
        val hasUtf8Bom = bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        val isUtf16 = declaredCharset == Charsets.UTF_16LE || declaredCharset == Charsets.UTF_16BE
        val preview = bytes.toString(declaredCharset ?: Charsets.ISO_8859_1)
        val styledBytes = if (!isUtf16) {
            val stylePrefix = if ("font-family" !in preview.lowercase()) {
                "<style>:where(html){font-family:\"Times New Roman\",Times,serif;}</style>\n"
            } else ""
            val mediaScript = """<script>(function(){var l="";var o=window.fetch;if(o)window.fetch=function(u){try{var s=typeof u==="string"?u:(u&&u.url)||"";if(/\.(m3u8|mpd|mp4|webm|mkv|mp3|m4a|aac|ogg)(\?|$)/i.test(s))l=new URL(s,location.href).href;}catch(_){}return o.apply(this,arguments);};var x=XMLHttpRequest.prototype.open;XMLHttpRequest.prototype.open=function(m,u){try{var s=String(u||"");if(/\.(m3u8|mpd|mp4|webm|mkv|mp3|m4a|aac|ogg)(\?|$)/i.test(s))l=new URL(s,location.href).href;}catch(_){}return x.apply(this,arguments);};var cps=".video-js,.plyr,.jwplayer,.dplayer,.art-video-player,.html5-video-player,.mejs__container,.fp-player,.flowplayer,.shaka-video-container,.clappr-player,.xgplayer,.bmpui-ui-uicontainer,.bitmovinplayer-container,.fluid_video_wrapper,[data-vjs-player],media-controller,mux-player";function isCustom(e){return Boolean(e.closest&&e.closest(cps));}function r(e){var raw=e.currentSrc||e.src||(e.querySelector("source[src]")||{}).src||"";if(/^blob:/i.test(raw)&&l)return l;if(!raw)return"";try{var u=new URL(raw,location.href).href;return/^https?:\/\//i.test(u)?u:"";}catch(_){return"";}}function rectOf(e){var vw=window.innerWidth||document.documentElement.clientWidth||1;var vh=window.innerHeight||document.documentElement.clientHeight||1;var b=e.getBoundingClientRect();var h=b.height>4?b.height:Math.round(b.width*9/16);return{leftRatio:b.left/vw,topRatio:b.top/vh,widthRatio:b.width/vw,heightRatio:h/vh,visible:b.width>4&&h>4&&b.top+h>0&&b.top<vh};}function sendExo(p){window.prompt("__be_exo__",JSON.stringify(p));}function hideVideo(e){if(!(e instanceof HTMLVideoElement))return;if(!e.controls&&!e.hasAttribute("controls"))return;if(isCustom(e))return;if(!e.dataset.beHidden){e.dataset.beHidden="1";e.style.opacity="0";e.style.pointerEvents="none";if(!e.style.minHeight&&e.getBoundingClientRect().height<20){e.style.aspectRatio="16/9";}sendExo({action:"rect",embedded:true,rect:rectOf(e)});if(window.ResizeObserver){new ResizeObserver(function(){sendExo({action:"rect",embedded:true,rect:rectOf(e)});}).observe(e);}}}var sent={};var origPlay=HTMLMediaElement.prototype.play;function h(e,f){if(!(e instanceof HTMLMediaElement))return false;if(!e.controls&&!e.hasAttribute("controls"))return false;if(isCustom(e))return false;if(!f&&!e.autoplay&&!e.hasAttribute("autoplay"))return false;var u=r(e);if(!u||sent[u])return false;sent[u]=1;setTimeout(function(){delete sent[u];},1000);try{e.pause();}catch(_){}hideVideo(e);var sEl=e.querySelector("source[type]");var t=(sEl&&sEl.getAttribute("type"))||"";sendExo({action:"play",embedded:true,url:u,mime:t,referer:"",rect:rectOf(e)});return true;}HTMLMediaElement.prototype.play=function(){if(h(this,true))return Promise.resolve();return origPlay.apply(this,arguments);};["play","playing"].forEach(function(ev){document.addEventListener(ev,function(ev2){h(ev2.target,true);},true);});document.addEventListener("loadedmetadata",function(ev){h(ev.target,false);},true);function scan(){document.querySelectorAll("video").forEach(function(el){h(el,false);});}document.addEventListener("DOMContentLoaded",scan,{once:true});window.addEventListener("resize",function(){var v=document.querySelector("video[data-be-hidden='1']");if(v)sendExo({action:"rect",embedded:true,rect:rectOf(v)});},{passive:true});document.addEventListener("scroll",function(){var v=document.querySelector("video[data-be-hidden='1']");if(v)sendExo({action:"rect",embedded:true,rect:rectOf(v)});},{passive:true,capture:true});scan();})();</script>""" + "\n"
            val prefix = stylePrefix.toByteArray(Charsets.US_ASCII)
            val scriptBytes = mediaScript.toByteArray(Charsets.US_ASCII)
            val withStyle = if (prefix.isEmpty()) {
                bytes
            } else if (hasUtf8Bom) {
                bytes.copyOfRange(0, 3) + prefix + bytes.copyOfRange(3, bytes.size)
            } else {
                prefix + bytes
            }
            val charset = declaredCharset ?: Charsets.UTF_8
            val bodyCloseIdx = preview.lowercase().lastIndexOf("</body>")
            if (bodyCloseIdx >= 0) {
                val bytePos = preview.substring(0, bodyCloseIdx).toByteArray(charset).size
                val offset = (if (hasUtf8Bom && prefix.isNotEmpty()) bytePos + prefix.size else bytePos + prefix.size)
                if (offset in 0..withStyle.size) {
                    withStyle.copyOfRange(0, offset) + scriptBytes + withStyle.copyOfRange(offset, withStyle.size)
                } else withStyle + scriptBytes
            } else {
                withStyle + scriptBytes
            }
        } else bytes
        val mimeType = declaredCharset?.let { "text/html;charset=${it.name()}" } ?: "text/html"
        traceConnection("openLocalHtml mime=$mimeType len=${styledBytes.size}")
        val entry = TabDestination.LocalHtml(styledBytes, displayLabel, mimeType)
        navigationHistory = navigationHistory.visitFromStartPage(TabDestination.Home, entry)
        presentWeb(entry, forward = null)
    }

    fun openLocalUri(target: String) {
        val entry = TabDestination.Page(target)
        navigationHistory = navigationHistory.visitFromStartPage(TabDestination.Home, entry)
        traceConnection("history action=open back=$hasBackEntry forward=$hasForwardEntry")
        presentWeb(entry, forward = null)
    }

    fun launchExternalFallback(url: String) {
        bypassExternalAppUrl = url
        session.loadUri(url)
    }

    private fun presentWeb(entry: TabDestination, forward: Boolean?) {
        val target = when (entry) {
            is TabDestination.LocalHtml -> entry.label
            is TabDestination.Page -> entry.url
            else -> return
        }
        val modeChanged = applyDesktopSettings(desktopModeFor(target))
        if (forward == null && geckoLocation != null) replaceWebSession()
        automaticWebRedirect = null
        val previousLocation = geckoLocation
        ignoredPreviousLocation = previousLocation.takeIf { it != target }
        webLocationObserved = false
        val previousCertificate = pageCertificate
        finishHomeLoading()
        stopWebPipForNavigation()
        sendWebPipAction("pause", false)
        webMediaSession?.pause()
        modeChangeUrl = null
        mobilePageUrl = null
        firstDesktopPage = null
        pageCertificate = null
        rejectedCertificate = null
        untrustedCertificateScreen = false
        homeEntryActive = false
        nativeHome = false
        media = null
        failure = null
        security = null
        embeddedMedia = null
        pendingUrl = null
        pendingHtml = null
        pendingLoadFlags = GeckoSession.LOAD_FLAGS_NONE
        url = target
        if (entry is TabDestination.LocalHtml) {
            replaceNextWebLocation = false
            pendingHtml = entry.bytes
            pendingHtmlMime = entry.mimeType
        } else {
            replaceNextWebLocation = true
            if (!modeChanged && forward != null && extensionReady && (entry as? TabDestination.Page)?.failed != true) {
                val history = historyPosition
                if (history != null && history.getOrNull(history.currentIndex)?.uri == previousLocation) {
                    val step = if (forward) 1 else -1
                    val next = history.currentIndex + step
                    val matchingIndex = when {
                        previousLocation == target -> history.currentIndex
                        history.getOrNull(next)?.uri == target -> next
                        else -> null
                    }
                    if (matchingIndex != null) {
                        if (matchingIndex == history.currentIndex) {
                            replaceNextWebLocation = false
                            awaitingPageFrame = false
                            security = securityFor(target)
                            pageCertificate = previousCertificate
                        } else {
                            restoringGeckoHistory = true
                            val generation = pageFrameGeneration
                            val restoringSession = session
                            session.gotoHistoryIndex(matchingIndex)
                            pageFrameHandler.postDelayed({
                                if (session === restoringSession && session.isOpen &&
                                    generation == pageFrameGeneration && restoringGeckoHistory
                                ) {
                                    restoringGeckoHistory = false
                                    if (geckoLocation == target) {
                                        notePageFrameLocation()
                                        revealPageAfterFrame()
                                    } else {
                                        pendingUrl = target
                                        pendingLoadFlags = GeckoSession.LOAD_FLAGS_REPLACE_HISTORY
                                        dispatchPendingLoad()
                                    }
                                }
                            }, 1_500L)
                        }
                        return
                    }
                }
            }
            pendingUrl = target
            if (forward != null) pendingLoadFlags = GeckoSession.LOAD_FLAGS_REPLACE_HISTORY
            if (modeChanged) pendingLoadFlags = pendingLoadFlags or GeckoSession.LOAD_FLAGS_BYPASS_CACHE
        }
        dispatchPendingLoad()
    }

    var homeBackoffSeconds by mutableIntStateOf(0)
    var homeReloading by mutableStateOf(false)
        private set
    private var homeReloadStartedAtMs = 0L

    fun beginHomeLoading(manualReload: Boolean) {
        homeBackoffSeconds = 0
        homeReloadStartedAtMs = if (manualReload) android.os.SystemClock.uptimeMillis() else 0L
        homeReloading = manualReload
        homeLoading = true
    }

    fun stopHomeReloadSpinner() {
        val elapsed = android.os.SystemClock.uptimeMillis() - homeReloadStartedAtMs
        val remaining = (350L - elapsed).coerceAtLeast(0L)
        if (remaining == 0L) {
            homeReloading = false
        } else {
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                if (android.os.SystemClock.uptimeMillis() - homeReloadStartedAtMs >= 350L) {
                    homeReloading = false
                }
            }, remaining)
        }
    }

    fun finishHomeLoading() {
        homeBackoffSeconds = 0
        stopHomeReloadSpinner()
        homeLoading = false
    }

    fun reload() = reload(bypassCache = false)

    fun reload(bypassCache: Boolean) {
        if (media != null) {
            PipSessionHost.stopExoForTab(id)
            mediaReload++
            return
        }
        if (url.isNotEmpty()) {
            pageFrameGeneration++
            awaitingPageFrame = false
            restoringGeckoHistory = false
            stopWebPipForNavigation()
            failure = null
            security = null
            replaceNextWebLocation = true
            webLocationObserved = false
            val flags = if (bypassCache) GeckoSession.LOAD_FLAGS_BYPASS_CACHE else GeckoSession.LOAD_FLAGS_NONE
            if (pendingHtml != null) {
                dispatchPendingLoad()
            } else if (pendingUrl != null || geckoLocation != url || !extensionReady) {
                pendingUrl = url
                pendingLoadFlags = flags
                dispatchPendingLoad()
            } else {
                session.reload(flags)
            }
        }
    }

    private fun stopWebPipForNavigation() {
        if (pipSession == null && !pendingClonedPip) return
        cancelClonedPipRequest()
        clearPipSession()
        PlatformPip.exit(session)
    }

    fun moveInHistory(forward: Boolean) {
        val updated = navigationHistory.move(forward)
        if (updated === navigationHistory) return
        navigationHistory = updated
        traceConnection("history action=${if (forward) "forward" else "back"} destination=${updated.current?.javaClass?.simpleName}")
        when (val destination = updated.current) {
            TabDestination.Home -> onHomeVisited(this)
            is TabDestination.Video -> presentMedia(destination)
            is TabDestination.Page, is TabDestination.LocalHtml -> presentWeb(destination, forward)
            null -> Unit
        }
    }

    fun openHomeEntry() {
        navigationHistory = navigationHistory.visit(TabDestination.Home)
        traceConnection("history action=home back=$hasBackEntry forward=$hasForwardEntry")
        onHomeVisited(this)
    }

    private fun replaceWebSession() {
        geckoLocation = null
        replaceNextWebLocation = true
        modePageStarted = false
        pendingUrl = null
        modeChangeUrl = null
        pageCertificate = null
        rejectedCertificate = null
        clearPipSession()
        val previous = session
        session = createSession()
        configureSession()
        PlatformPip.configure(session, runtime, onEnter = { cloned ->
            if (discardClonedPip) {
                cloned.close()
            } else {
                clearPipSession()
                pipSession = cloned
                launchClonedPip(appContext, this, cloned)
            }
        }, onExit = {
            clearPipSession()
        })
        if (previous.isOpen) previous.close()
        fullscreen = false
        focusedInputBottomRatio = null
        atTop = true
        hasTextSelection = false
        webPlaying = false
        webVideoPlaying = false
        webVideoAspect = null
        webPipExitRequested = false
        webMediaSession = null
        webFeatures = MediaSession.Feature.NONE
        videoPort = null
        webPipRequested = false
        mediaChoice = null
        downloadChoice = null
        historyPosition = null
        pageLoading = false
        progress = 100
        session.open(runtime)
        disableGeckoPictureInPicture(session)
        if (extensionReady) startInspector(inspector)
    }

    fun showHome(useNativeFeed: Boolean) {
        attachedWebView?.visibility = View.INVISIBLE
        stopWebPipForNavigation()
        sendWebPipAction("pause", false)
        webMediaSession?.pause()
        homeEntryActive = true
        awaitingPageFrame = false
        pageFrameGeneration++
        restoringGeckoHistory = false
        replaceNextWebLocation = false
        ignoredPreviousLocation = null
        if (pageLoading || pendingUrl != null) session.stop()
        applyDesktopSettings(false)
        if (geckoLocation != null || url.isNotEmpty() || pageLoading || pendingUrl != null) {
            replaceWebSession()
        }
        nativeHome = useNativeFeed
        focusedInputBottomRatio = null
        atTop = true
        hasTextSelection = false
        finishHomeLoading()
        media = null
        embeddedMedia = null
        pendingUrl = null
        pendingHtml = null
        pendingLoadFlags = GeckoSession.LOAD_FLAGS_NONE
        pageLoading = false
        progress = 100
        modeChangeUrl = null
        pageCertificate = null
        rejectedCertificate = null
        untrustedCertificateScreen = false
        url = ""
        title = ""
        thumbnail = null
        failure = null
        security = null
    }
}

private enum class Screen { Browser, Settings, Theme, HttpVersions, TlsCiphers, Cookies, PlayerOptions, Connection, Certificate, Downloads, History, Weather }

@Composable
private fun LegacyBuildWarning(onDismiss: () -> Unit, onDismissPermanently: () -> Unit) {
    val context = LocalContext.current
    BackHandler(onBack = onDismiss)
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(24.dp))
            UpdateEmblem(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surfaceContainerHigh,
                Modifier.size(96.dp))
            Text("Use BrowserEngine Modern", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(
                "BrowserEngine Legacy uses GeckoView Stable 143 and is intended for Android 5–7. " +
                    "On Android 8 or later, we recommend BrowserEngine Modern for a newer browser engine.",
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = {
                val releases = Uri.parse("https://github.com/x1colegal/BrowserEngine/releases")
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, releases)) }
            }) { Text("View releases") }
            TextButton(onClick = onDismiss) { Text("Ignore for now") }
            TextButton(onClick = onDismissPermanently) { Text("Don't show again") }
        }
    }
}

@Composable
private fun UpdateRequiredScreen() {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = scheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.35f))
            UpdateEmblem(
                primary = scheme.primary,
                container = scheme.surfaceContainerHigh,
                modifier = Modifier.size(120.dp)
            )
            Spacer(Modifier.height(28.dp))
            Text(
                text = "Update BrowserEngine",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "This version is no longer supported. Download the latest release to keep browsing with fixes and security updates.",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp)
            )
            Spacer(Modifier.weight(0.65f))
            val apkUrl = remember { ServerExperiments.updateApkUrl(context) }
            val updateState = AppUpdateManager.state
            when (updateState) {
                is UpdateState.Downloading -> {
                    UpdateDownloadProgress(
                        state = updateState,
                        modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth().padding(bottom = 36.dp),
                        onCancel = AppUpdateManager::cancel
                    )
                }
                is UpdateState.ReadyToInstall -> {
                    Column(
                        modifier = Modifier.padding(bottom = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { AppUpdateManager.installOrRequestPermission(context) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp).widthIn(min = 160.dp)
                        ) {
                            Text("Install update", fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp)
                        }
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier.padding(bottom = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (updateState is UpdateState.Error) {
                            Text(
                                text = updateState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.error,
                                textAlign = TextAlign.Center
                            )
                        }
                        Button(
                            onClick = {
                                if (apkUrl != null) {
                                    AppUpdateManager.startDownload(context, apkUrl)
                                } else {
                                    val intent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://github.com/x1colegal/BrowserEngine/releases")
                                    )
                                    runCatching { context.startActivity(intent) }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp).widthIn(min = 160.dp)
                        ) {
                            Text("Update", fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp)
                        }
                    }
                }
            }
        }
    }
}

private sealed interface UpdateState {
    data object Idle : UpdateState
    data class Downloading(
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long,
        val etaSeconds: Long
    ) : UpdateState
    data object ReadyToInstall : UpdateState
    data class Error(val message: String) : UpdateState
}

private object AppUpdateManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var downloadJob: kotlinx.coroutines.Job? = null
    private var pendingApkFile: File? = null
    private var awaitingInstallPermission = false
    var state by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    fun startDownload(context: Context, url: String) {
        val app = context.applicationContext
        downloadJob?.cancel()
        state = UpdateState.Downloading(0L, -1L, 0L, -1L)
        downloadJob = scope.launch {
            val executor = GeckoWebExecutor(BrowserRuntime.get(app))
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = app.filesDir.resolve("downloads").apply { mkdirs() }
                    val partFile = dir.resolve("browserengine-update.apk.part")
                    val targetFile = dir.resolve("browserengine-update.apk")
                    partFile.delete()
                    val request = org.mozilla.geckoview.WebRequest.Builder(url)
                        .header("User-Agent", BrowserNetwork.agent(false))
                        .build()
                    val response = BrowserNetwork.fetchBlocking(executor, request, timeoutMs = 30_000L)
                        ?: throw java.io.IOException("No response")
                    val body = response.body ?: throw java.io.IOException("Missing response body")
                    if (response.statusCode !in 200..299) {
                        runCatching { body.close() }
                        throw java.io.IOException("HTTP ${response.statusCode}")
                    }
                    val total = response.header("Content-Length")?.trim()?.toLongOrNull()?.takeIf { it > 0L } ?: -1L
                    val startedAt = android.os.SystemClock.uptimeMillis()
                    var lastUiUpdate = 0L
                    var downloaded = 0L
                    body.use { input ->
                        partFile.outputStream().use { output ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                output.write(buf, 0, n)
                                downloaded += n
                                val now = android.os.SystemClock.uptimeMillis()
                                if (now - lastUiUpdate >= 200L) {
                                    lastUiUpdate = now
                                    val elapsedMs = (now - startedAt).coerceAtLeast(1L)
                                    val speed = downloaded * 1000L / elapsedMs
                                    val eta = if (total > downloaded && speed > 0L) (total - downloaded) / speed else -1L
                                    withContext(Dispatchers.Main.immediate) {
                                        state = UpdateState.Downloading(downloaded, total, speed, eta)
                                    }
                                }
                            }
                        }
                    }
                    if (targetFile.exists()) targetFile.delete()
                    if (!partFile.renameTo(targetFile)) {
                        partFile.copyTo(targetFile, overwrite = true)
                        partFile.delete()
                    }
                    targetFile
                }
            }
            result.onSuccess { file ->
                pendingApkFile = file
                state = UpdateState.ReadyToInstall
                installOrRequestPermission(context)
            }.onFailure { error ->
                if (error is kotlinx.coroutines.CancellationException) {
                    state = UpdateState.Idle
                } else {
                    state = UpdateState.Error("Download failed. Try again.")
                }
            }
        }
    }

    fun cancel() {
        downloadJob?.cancel()
        downloadJob = null
        state = UpdateState.Idle
    }

    fun installOrRequestPermission(context: Context) {
        val file = pendingApkFile?.takeIf { it.isFile } ?: run {
            state = UpdateState.Error("Update file not found.")
            return
        }
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            awaitingInstallPermission = true
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
            return
        }
        awaitingInstallPermission = false
        launchInstaller(context, file)
    }

    fun onResume(activity: android.app.Activity) {
        if (!awaitingInstallPermission) return
        awaitingInstallPermission = false
        val file = pendingApkFile?.takeIf { it.isFile } ?: return
        if (Build.VERSION.SDK_INT < 26 || activity.packageManager.canRequestPackageInstalls()) {
            launchInstaller(activity, file)
        }
    }

    private fun launchInstaller(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.downloads", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}

@Composable
private fun UpdateDownloadProgress(
    state: UpdateState.Downloading,
    modifier: Modifier = Modifier,
    onCancel: (() -> Unit)? = null
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.totalBytes > 0L) {
            val fraction = (state.bytesDownloaded.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f)
            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        val ctx = LocalContext.current
        val sizeText = if (state.totalBytes > 0L) {
            "${android.text.format.Formatter.formatShortFileSize(ctx, state.bytesDownloaded)} / ${android.text.format.Formatter.formatShortFileSize(ctx, state.totalBytes)}"
        } else {
            android.text.format.Formatter.formatShortFileSize(ctx, state.bytesDownloaded)
        }
        val speedText = if (state.speedBytesPerSec > 0L) BrowserDownloads.formatSpeed(state.speedBytesPerSec) else null
        val etaText = BrowserDownloads.formatEta(state.etaSeconds)
        val details = listOfNotNull(sizeText, speedText, etaText).joinToString(" · ")
        Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (onCancel != null) {
            TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.End)) {
                Text("Cancel")
            }
        }
    }
}

@Composable
private fun UpdateEmblem(primary: Color, container: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawCircle(color = container, radius = w * 0.46f, center = Offset(w * 0.5f, h * 0.5f))
        drawCircle(
            color = primary.copy(alpha = 0.25f),
            radius = w * 0.46f,
            center = Offset(w * 0.5f, h * 0.5f),
            style = Stroke(width = w * 0.025f)
        )
        // Stylized download / update arrow
        val stroke = w * 0.075f
        drawLine(
            color = primary,
            start = Offset(w * 0.5f, h * 0.28f),
            end = Offset(w * 0.5f, h * 0.58f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        val chevron = Path().apply {
            moveTo(w * 0.36f, h * 0.47f)
            lineTo(w * 0.5f, h * 0.61f)
            lineTo(w * 0.64f, h * 0.47f)
        }
        drawPath(
            path = chevron,
            color = primary,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawLine(
            color = primary,
            start = Offset(w * 0.33f, h * 0.70f),
            end = Offset(w * 0.67f, h * 0.70f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserScreen(
    tabs: BrowserTabs,
    lifecycleOwner: LifecycleOwner,
    supportsPip: Boolean,
    inPip: Boolean,
    enterPip: (Rational) -> Boolean,
    onNativePlayer: (Player?) -> Unit,
    setVideoFullscreen: (Boolean) -> Unit,
    activeExperiments: Set<String>,
    pendingExperiments: Set<String>,
    discontinued: Boolean,
    deprecatedPrompt: Boolean,
    onDismissDeprecated: () -> Unit,
    restart: () -> Unit,
    experimentPreferences: SharedPreferences
) {
    val colors = if (tabs.dark) darkColorScheme(
        primary = Color(0xFFBFC7FF), background = Color.Black, surface = Color.Black,
        surfaceContainer = Color(0xFF17181F), surfaceContainerHigh = Color(0xFF21222B)
    ) else lightColorScheme(
        primary = Color(0xFF394EB3), background = Color.White, surface = Color.White
    )
    var tabsVisible by rememberSaveable { mutableStateOf(false) }
    val browser = tabs.current
    var restartPrompt by remember { mutableStateOf(false) }
    pendingHttpAuth?.let { auth ->
        val authContext = LocalContext.current.applicationContext
        val prefs = remember(auth.key) { AppPrefs.get(authContext, "http_auth") }
        var userInput by remember(auth) { mutableStateOf(prefs.getString("${auth.key}_user", null) ?: auth.initialUser) }
        var passInput by remember(auth) { mutableStateOf(prefs.getString("${auth.key}_pass", null) ?: auth.initialPass) }
        var showPass by remember(auth) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = {
                pendingHttpAuth = null
                auth.onDismiss()
            },
            title = { Text("Sign in to ${auth.host}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (auth.message.isNotBlank()) {
                        Text(auth.message, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(
                        value = userInput,
                        onValueChange = { userInput = it },
                        label = { Text("Username") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = passInput,
                        onValueChange = { passInput = it },
                        label = { Text("Password") },
                        visualTransformation = if (showPass) androidx.compose.ui.text.input.VisualTransformation.None
                        else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(
                                    if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showPass) "Hide password" else "Show password"
                                )
                            }
                        },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    prefs.edit()
                        .putString("${auth.key}_user", userInput)
                        .putString("${auth.key}_pass", passInput)
                        .apply()
                    pendingHttpAuth = null
                    auth.onConfirm(userInput, passInput)
                }) { Text("Sign in") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingHttpAuth = null
                    auth.onDismiss()
                }) { Text("Cancel") }
            }
        )
    }
    pendingSiteDialog?.let { dlg ->
        var textInput by remember(dlg) { mutableStateOf(dlg.initialText) }
        AlertDialog(
            onDismissRequest = {
                pendingSiteDialog = null
                dlg.onDismiss()
            },
            title = { Text(dlg.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (dlg.message.isNotBlank()) {
                        Text(dlg.message)
                    }
                    if (dlg.isTextInput) {
                        OutlinedTextField(
                            value = textInput,
                            onValueChange = { textInput = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingSiteDialog = null
                    dlg.onConfirm(textInput)
                }) { Text("OK") }
            },
            dismissButton = if (dlg.showCancel) {
                {
                    TextButton(onClick = {
                        pendingSiteDialog = null
                        dlg.onDismiss()
                    }) { Text("Cancel") }
                }
            } else null
        )
    }
    pendingChoicePrompt?.let { choice ->
        var selectedIds by remember(choice) {
            mutableStateOf(choice.options.filter { it.selected && it.id.isNotEmpty() }.map { it.id }.toSet())
        }
        AlertDialog(
            onDismissRequest = {
                pendingChoicePrompt = null
                choice.onDismiss()
            },
            title = { Text(choice.title) },
            text = {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    items(choice.options.size) { idx ->
                        val opt = choice.options[idx]
                        when {
                            opt.isSeparator -> HorizontalDivider(Modifier.padding(vertical = 4.dp))
                            opt.isGroupHeader -> Text(
                                opt.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                            )
                            else -> {
                                val checked = opt.id in selectedIds
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !opt.disabled) {
                                            if (choice.multiple) {
                                                selectedIds = if (checked) selectedIds - opt.id else selectedIds + opt.id
                                            } else {
                                                pendingChoicePrompt = null
                                                choice.onConfirmSingle(opt.id)
                                            }
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (choice.multiple) {
                                        Checkbox(checked = checked, onCheckedChange = null, enabled = !opt.disabled)
                                    } else {
                                        RadioButton(selected = opt.selected, onClick = null, enabled = !opt.disabled)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        opt.label,
                                        color = if (opt.disabled) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (choice.multiple) {
                    TextButton(onClick = {
                        pendingChoicePrompt = null
                        choice.onConfirmMultiple(selectedIds.toTypedArray())
                    }) { Text("OK") }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingChoicePrompt = null
                    choice.onDismiss()
                }) { Text("Cancel") }
            }
        )
    }
    LaunchedEffect(pendingExperiments, inPip, discontinued) {
        if (!discontinued && !inPip && pendingExperiments.isNotEmpty() &&
            !experimentPreferences.getBoolean(ServerExperiments.PROMPTED, false)
        ) {
            experimentPreferences.edit().putBoolean(ServerExperiments.PROMPTED, true).apply()
            restartPrompt = true
        }
    }
    MaterialTheme(colorScheme = colors) {
        if (discontinued) {
            UpdateRequiredScreen()
            return@MaterialTheme
        }
        if (deprecatedPrompt && !inPip) {
            val context = LocalContext.current
            val apkUrl = remember { ServerExperiments.updateApkUrl(context) }
            val updateState = AppUpdateManager.state
            AlertDialog(
                onDismissRequest = {
                    if (updateState !is UpdateState.Downloading) onDismissDeprecated()
                },
                title = { Text("Update recommended") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("This version of BrowserEngine is deprecated and may stop working soon.")
                        when (updateState) {
                            is UpdateState.Downloading -> {
                                UpdateDownloadProgress(state = updateState, modifier = Modifier.fillMaxWidth())
                            }
                            is UpdateState.Error -> {
                                Text(
                                    updateState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            else -> Unit
                        }
                        if (updateState !is UpdateState.Downloading) {
                            TextButton(
                                onClick = {
                                    ServerExperiments.suppressDeprecatedForCurrentVersion(context)
                                    onDismissDeprecated()
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                            ) { Text("Don't show again for this version") }
                            TextButton(
                                onClick = {
                                    ServerExperiments.suppressDeprecatedForever(context)
                                    onDismissDeprecated()
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                            ) { Text("Don't show again") }
                        }
                    }
                },
                confirmButton = {
                    when (updateState) {
                        is UpdateState.Downloading -> Unit
                        is UpdateState.ReadyToInstall -> {
                            Button(onClick = { AppUpdateManager.installOrRequestPermission(context) }) {
                                Text("Install")
                            }
                        }
                        else -> {
                            Button(onClick = {
                                if (apkUrl != null) {
                                    AppUpdateManager.startDownload(context, apkUrl)
                                } else {
                                    onDismissDeprecated()
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("https://github.com/x1colegal/BrowserEngine/releases")
                                            )
                                        )
                                    }
                                }
                            }) { Text("Update") }
                        }
                    }
                },
                dismissButton = {
                    if (updateState is UpdateState.Downloading) {
                        TextButton(onClick = AppUpdateManager::cancel) { Text("Cancel") }
                    } else {
                        TextButton(onClick = onDismissDeprecated) { Text("OK") }
                    }
                }
            )
        }
        if (restartPrompt && !inPip) {
            AlertDialog(
                onDismissRequest = { restartPrompt = false },
                title = { Text("Server Experiments") },
                text = { Text("New experiments are ready. Restart BrowserEngine to try them now.") },
                confirmButton = {
                    TextButton(onClick = { restartPrompt = false; restart() }) { Text("Restart") }
                },
                dismissButton = {
                    TextButton(onClick = { restartPrompt = false }) { Text("Later") }
                }
            )
        }
        if (tabsVisible || browser == null) {
            BackHandler(enabled = browser != null) { tabsVisible = false }
            Scaffold(topBar = {
                TopAppBar(
                    title = { Text("Tabs") },
                    navigationIcon = {
                        if (browser != null) NavigationIcon(Icons.AutoMirrored.Filled.ArrowBack, "Back") {
                            tabsVisible = false
                        }
                    },
                    actions = {
                        NavigationIcon(Icons.Default.Add, "New tab") {
                            tabs.newTab(incognito = tabs.incognito)
                            tabsVisible = false
                        }
                    }
                )
            }) { padding ->
                val appear = remember { MutableTransitionState(false).apply { targetState = true } }
                AnimatedVisibility(
                    visibleState = appear,
                    modifier = Modifier.fillMaxSize().padding(padding),
                    enter = fadeIn(tween(180))
                ) {
                    TabList(tabs, activeExperiments) {
                        tabs.select(it)
                        tabsVisible = false
                    }
                }
            }
        } else {
            BrowserContent(
                tabs, browser, lifecycleOwner, supportsPip, inPip, enterPip, onNativePlayer,
                setVideoFullscreen, activeExperiments, openTabs = {
                    browser.captureThumbnail()
                    tabsVisible = true
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun BrowserContent(
    tabs: BrowserTabs,
    browser: BrowserSession,
    lifecycleOwner: LifecycleOwner,
    supportsPip: Boolean,
    inPip: Boolean,
    enterPip: (Rational) -> Boolean,
    onNativePlayer: (Player?) -> Unit,
    setVideoFullscreen: (Boolean) -> Unit,
    activeExperiments: Set<String>,
    openTabs: () -> Unit
) {
    var screen by rememberSaveable { mutableStateOf(Screen.Browser) }
    val displayedUrl = browser.displayUrl
    val media = browser.media
    val address = rememberTextFieldState(displayedUrl)
    val addressScroll = rememberScrollState()
    var syncedUrl by remember { mutableStateOf(displayedUrl) }
    LaunchedEffect(browser, displayedUrl) {
        syncedUrl = displayedUrl
        if (address.text.toString() != displayedUrl) {
            address.edit {
                replace(0, length, displayedUrl)
                selection = TextRange(0)
            }
            addressScroll.scrollTo(0)
        }
    }
    var options by remember { mutableStateOf(false) }
    var findInPage by remember(browser, browser.session, browser.findDocument, displayedUrl) { mutableStateOf(false) }
    val showFindInPage = findInPage && browser.canFindInPage
    var addressFocused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val initialContentFocus = remember { FocusRequester() }
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val navInsets = WindowInsets.navigationBars
    val imeVisible by remember(density) { derivedStateOf { imeInsets.getBottom(density) > 0 } }
    var wasImeVisible by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (wasImeVisible && !imeVisible && addressFocused) {
            focus.clearFocus(force = true)
        }
        wasImeVisible = imeVisible
    }
    LaunchedEffect(Unit) {
        focus.clearFocus(force = true)
        keyboardController?.hide()
        runCatching { initialContentFocus.requestFocus() }
    }
    val submit = {
        focus.clearFocus()
        browser.navigate(address.text.toString())
    }
    val webFullscreen = browser.fullscreen && screen == Screen.Browser && media == null
    LaunchedEffect(screen, browser) {
        PasswordManager.activeSuggestions = emptyList()
        if (screen != Screen.Browser) browser.captureThumbnail()
    }
    LaunchedEffect(browser, browser.videoPort, supportsPip, inPip, browser.pipSession, browser.pendingClonedPip) {
        browser.updateWebPip(supportsPip, inPip, browser.pipSession != null || browser.pendingClonedPip)
    }
    LaunchedEffect(browser.webPipExitRequested) {
        if (browser.webPipExitRequested) {
            browser.webPipExitRequested = false
            if (browser.pipSession != null || browser.pendingClonedPip) {
                browser.exitClonedPip()
            }
        }
    }
    val pipContext = LocalContext.current.applicationContext
    LaunchedEffect(browser.webPipRequested) {
        if (browser.webPipRequested) {
            browser.webPipRequested = false
            val fromPage = browser.pageVideoPipRequested
            browser.pageVideoPipRequested = false
            val aspect = browser.webVideoAspect ?: browser.fullscreenAspect
            if (fromPage) {
                if (!supportsPip || !PlatformPip.isSupported || browser.nativeHome || browser.media != null ||
                    browser.pipSession != null || browser.pendingClonedPip
                ) {
                    browser.rejectPageVideoPip()
                } else if (Build.VERSION.SDK_INT >= 29 && !android.provider.Settings.canDrawOverlays(pipContext)) {
                    browser.rejectPageVideoPip()
                    PipSessionHost.onRequireOverlayPermission?.invoke()
                } else {
                    browser.requestClonedPip { browser.rejectPageVideoPip() }
                }
                return@LaunchedEffect
            }
            if (!supportsPip || browser.nativeHome || browser.media != null) return@LaunchedEffect
            if (PlatformPip.isSupported) {
                if (browser.pipSession != null) {
                    browser.exitClonedPip()
                } else if (Build.VERSION.SDK_INT >= 29 && !android.provider.Settings.canDrawOverlays(pipContext)) {
                    PipSessionHost.onRequireOverlayPermission?.invoke()
                } else {
                    browser.requestClonedPip()
                }
            } else {
                enterPip(aspect)
            }
        }
    }
    val activeClonedPipTab = tabs.tabs.firstOrNull { it.pipSession != null }
    val activeClonedPipSession = activeClonedPipTab?.pipSession
    LaunchedEffect(activeClonedPipSession) {
        val cloned = activeClonedPipSession ?: return@LaunchedEffect
        val sourceTab = activeClonedPipTab ?: return@LaunchedEffect
        launchClonedPip(pipContext, sourceTab, cloned)
    }
    var nativeFullscreen by remember(browser, media) { mutableStateOf(false) }
    val immersiveVideo = (nativeFullscreen || webFullscreen) && !inPip
    DisposableEffect(immersiveVideo) {
        if (immersiveVideo) setVideoFullscreen(true)
        onDispose { if (immersiveVideo) setVideoFullscreen(false) }
    }
    val canReturnToPreviousTab = browser.closeOnBack && tabs.tabs.size > 1
    val canNavigateBack = browser.hasBackEntry || canReturnToPreviousTab
    val back = {
        when {
            nativeFullscreen -> nativeFullscreen = false
            webFullscreen -> browser.session.exitFullScreen()
            showFindInPage -> {
                keyboardController?.hide()
                findInPage = false
            }
            screen == Screen.Theme || screen == Screen.HttpVersions || screen == Screen.TlsCiphers || screen == Screen.Cookies || screen == Screen.PlayerOptions -> screen = Screen.Settings
            screen == Screen.Certificate -> screen = Screen.Connection
            screen != Screen.Browser -> screen = Screen.Browser
            browser.hasBackEntry -> browser.moveInHistory(forward = false)
            canReturnToPreviousTab -> tabs.closeTab(browser)
            else -> Unit
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    val pwdContext = LocalContext.current.applicationContext
    LaunchedEffect(PasswordManager.pendingSubmit) {
        val submitted = PasswordManager.pendingSubmit ?: return@LaunchedEffect
        PasswordManager.pendingSubmit = null
        PasswordManager.onFormLoginSubmitted(pwdContext, submitted.origin, submitted.username, submitted.password)
    }
    LaunchedEffect(PasswordManager.pendingFocusDomain) {
        val domain = PasswordManager.pendingFocusDomain ?: return@LaunchedEffect
        PasswordManager.pendingFocusDomain = null
        PasswordManager.activeSuggestions = PasswordManager.listForDomain(pwdContext, domain)
    }
    LaunchedEffect(PasswordManager.pendingSave) {
        val pending = PasswordManager.pendingSave ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        val label = pending.login.username.ifBlank { pending.login.origin }
        val res = snackbarHostState.showSnackbar(
            message = if (pending.isUpdate) "Update password for $label?" else "Save password for $label?",
            actionLabel = if (pending.isUpdate) "Update" else "Save",
            duration = SnackbarDuration.Long
        )
        if (res == SnackbarResult.ActionPerformed) {
            PasswordManager.saveOrUpdate(pwdContext, pending.login)
        }
        PasswordManager.pendingSave = null
    }
    LaunchedEffect(browser.externalAppChoice) {
        val target = browser.externalAppChoice ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        val res = snackbarHostState.showSnackbar(
            message = "Continue to ${target.appLabel}",
            actionLabel = "Continue",
            duration = SnackbarDuration.Long
        )
        if (res == SnackbarResult.ActionPerformed) {
            runCatching { pwdContext.startActivity(target.intent) }.onFailure {
                target.fallbackUrl?.let(browser::launchExternalFallback)
            }
        }
        if (browser.externalAppChoice === target) {
            browser.externalAppChoice = null
        }
    }
    DisposableEffect(tabs.downloads) {
        fun showDownloadBanner(message: String) {
            uiScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = "See Downloads",
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    screen = Screen.Downloads
                }
            }
        }
        tabs.downloads.onDownloadStarted = { showDownloadBanner("Download Started.") }
        tabs.downloads.onDownloadFinished = { showDownloadBanner("Download Finished.") }
        onDispose {
            tabs.downloads.onDownloadStarted = null
            tabs.downloads.onDownloadFinished = null
        }
    }

    BackHandler(!inPip && (showFindInPage || canNavigateBack || webFullscreen || nativeFullscreen ||
        screen != Screen.Browser), onBack = back)

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
        when {
            inPip || webFullscreen || nativeFullscreen -> Unit
            screen != Screen.Browser -> PageBar(
                when (screen) {
                    Screen.Settings -> "Settings"
                    Screen.Theme -> "Theme"
                    Screen.HttpVersions -> "HTTP versions"
                    Screen.TlsCiphers -> "TLS cipher suites"
                    Screen.Cookies -> "Cookies"
                    Screen.PlayerOptions -> "Player Options"
                    Screen.Downloads -> "Downloads"
                    Screen.History -> "History"
                    Screen.Certificate -> "Certificate Details"
                    Screen.Weather -> "Weather"
                    else -> "Connection details"
                }, back
            )
            showFindInPage -> FindInPageBar(browser.session) { findInPage = false }
            else -> Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 2.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavigationIcon(Icons.Default.Home, "Home") {
                    focus.clearFocus()
                    tabs.openHome(browser)
                    address.edit { replace(0, length, "") }
                }
                val pullToRefreshEnabled = ServerExperiment.PULL_TO_REFRESH.key in activeExperiments
                val infoAtStartEnabled = pullToRefreshEnabled && ServerExperiment.CONNECTION_INFO_START.key in activeExperiments
                val edited = address.text.toString() != syncedUrl
                val infoAtStart = infoAtStartEnabled && !edited
                val infoAtEnd = pullToRefreshEnabled && !infoAtStartEnabled && !edited
                Row(
                    Modifier.weight(1f).height(40.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.extraLarge)
                        .padding(start = if (infoAtStart) 6.dp else 12.dp, end = if (infoAtStart) 12.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (infoAtStart) {
                        Box(
                            Modifier.size(32.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .clickable { screen = Screen.Connection },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (ServerExperiment.CONNECTION_INFO_ICON.key in activeExperiments) Icons.Default.Info
                                else Icons.Default.MoreVert,
                                "Connection details",
                                Modifier.size(20.dp)
                            )
                        }
                    }
                    val urlTextStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = MaterialTheme.typography.bodyMedium.fontSize,
                        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                            alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                            trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both
                        )
                    )
                    BasicTextField(
                        state = address,
                        modifier = Modifier.weight(1f).align(Alignment.CenterVertically)
                            .onFocusChanged { addressFocused = it.isFocused }
                            .semantics { contentDescription = "Search or enter address" },
                        textStyle = urlTextStyle,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        onKeyboardAction = { submit() },
                        scrollState = addressScroll,
                        decorator = { field ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (address.text.isEmpty()) {
                                    Text(
                                        "Search or enter address", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        style = urlTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                field()
                            }
                        }
                    )
                    if (infoAtEnd) {
                        NavigationIcon(
                            if (ServerExperiment.CONNECTION_INFO_ICON.key in activeExperiments) Icons.Default.Info
                            else Icons.Default.MoreVert,
                            "Connection details"
                        ) { screen = Screen.Connection }
                    } else if (!infoAtStart) {
                        NavigationIcon(
                            if (edited) Icons.AutoMirrored.Filled.ArrowForward else Icons.Default.Refresh,
                            if (edited) "Go" else "Reload",
                            enabled = edited || tabs.canReload(browser)
                        ) { if (edited) submit() else tabs.reload(browser) }
                    }
                }
                TabCounter(tabs.tabs.size) {
                    focus.clearFocus()
                    openTabs()
                }
                if (ServerExperiment.PULL_TO_REFRESH.key !in activeExperiments) {
                    NavigationIcon(
                        if (ServerExperiment.CONNECTION_INFO_ICON.key in activeExperiments) Icons.Default.Info
                        else Icons.Default.MoreVert,
                        "Connection details"
                    ) { screen = Screen.Connection }
                }
                var lastOptionsDismissAtMs by remember { mutableStateOf(0L) }
                val optionsTransition = remember { androidx.compose.animation.core.MutableTransitionState(false) }
                optionsTransition.targetState = options
                Box {
                    NavigationIcon(Icons.Default.Settings, "Options") {
                        val now = android.os.SystemClock.uptimeMillis()
                        if (options) {
                            options = false
                        } else if (now - lastOptionsDismissAtMs > 300L) {
                            options = true
                        }
                    }
                    if (optionsTransition.currentState || optionsTransition.targetState) {
                        val popupOffsetY = with(androidx.compose.ui.platform.LocalDensity.current) { 48.dp.roundToPx() }
                        androidx.compose.ui.window.Popup(
                            alignment = Alignment.TopEnd,
                            offset = androidx.compose.ui.unit.IntOffset(0, popupOffsetY),
                            onDismissRequest = {
                                lastOptionsDismissAtMs = android.os.SystemClock.uptimeMillis()
                                options = false
                            },
                            properties = androidx.compose.ui.window.PopupProperties(focusable = false)
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visibleState = optionsTransition,
                                enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(150)) +
                                    androidx.compose.animation.scaleIn(
                                        androidx.compose.animation.core.tween(150),
                                        initialScale = 0.85f,
                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)
                                    ),
                                exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)) +
                                    androidx.compose.animation.scaleOut(
                                        androidx.compose.animation.core.tween(160),
                                        targetScale = 0.85f,
                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)
                                    )
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.extraSmall,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    tonalElevation = 3.dp,
                                    shadowElevation = 3.dp
                                ) {
                                    Column(Modifier.width(IntrinsicSize.Max).padding(vertical = 8.dp)) {
                                        DropdownMenuItem(
                                            text = { Text("Settings") }, leadingIcon = { Icon(Icons.Default.Settings, null) },
                                            onClick = { options = false; screen = Screen.Settings }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Downloads") }, leadingIcon = { Icon(Icons.Default.Download, null) },
                                            onClick = { options = false; screen = Screen.Downloads }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("History") }, leadingIcon = { Icon(Icons.Default.History, null) },
                                            onClick = { options = false; screen = Screen.History }
                                        )
                                        if (ServerExperiment.INCOGNITO_MODE.key in activeExperiments) {
                                            DropdownMenuItem(
                                                text = { Text("Incognito") }, leadingIcon = { Icon(Icons.Default.VisibilityOff, null) },
                                                trailingIcon = { Checkbox(tabs.incognito, onCheckedChange = null) },
                                                onClick = { options = false; tabs.toggleIncognito() }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Find in page") },
                                            enabled = browser.canFindInPage,
                                            leadingIcon = { Icon(Icons.Default.Search, null) },
                                            onClick = { options = false; findInPage = true }
                                        )
                                        val canUseDesktopSite = browser.displayUrl.toHttpUriOrNull() != null
                                        DropdownMenuItem(
                                            text = { Text("Desktop site") },
                                            enabled = canUseDesktopSite,
                                            leadingIcon = { Icon(Icons.Default.Computer, null) },
                                            trailingIcon = {
                                                Checkbox(
                                                    checked = canUseDesktopSite && browser.desktop,
                                                    onCheckedChange = null,
                                                    enabled = canUseDesktopSite
                                                )
                                            },
                                            onClick = { options = false; browser.setDesktopMode(!browser.desktop) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Back") },
                                            enabled = canNavigateBack,
                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) },
                                            onClick = { options = false; back() }
                                        )
                                        if (ServerExperiment.FORWARD_NAVIGATION.key in activeExperiments) {
                                            DropdownMenuItem(
                                                text = { Text("Forward") },
                                                enabled = browser.hasForwardEntry,
                                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) },
                                                onClick = { options = false; browser.moveInHistory(forward = true) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }) { padding ->
        val pullToRefreshEnabled = ServerExperiment.PULL_TO_REFRESH.key in activeExperiments
        val canWebPullToRefresh = pullToRefreshEnabled && screen == Screen.Browser &&
            !browser.nativeHome && media == null && browser.url.isNotEmpty() &&
            !browser.fullscreen && !inPip && !browser.hasTextSelection && tabs.canReload(browser)
        val canExoPullToRefresh = pullToRefreshEnabled && screen == Screen.Browser &&
            media != null && !nativeFullscreen && !inPip && tabs.canReload(browser)
        val canPullToRefresh = canWebPullToRefresh || canExoPullToRefresh
        val pullThresholdPx = with(density) { 64.dp.toPx() }
        val pullMaxOffsetPx = with(density) { 96.dp.toPx() }
        var pullRefreshing by remember(browser.session) { mutableStateOf(false) }
        @OptIn(ExperimentalMaterial3Api::class)
        val webPullState = rememberPullToRefreshState()
        LaunchedEffect(browser.session, browser.url, browser.nativeHome) {
            pullRefreshing = false
            webPullState.snapTo(0f)
        }
        LaunchedEffect(pullRefreshing, browser.session) {
            if (pullRefreshing) {
                kotlinx.coroutines.delay(350L)
                if (media == null) {
                    androidx.compose.runtime.snapshotFlow {
                        browser.progress >= 100 || browser.failure != null || browser.nativeHome
                    }.first { it }
                }
                pullRefreshing = false
            } else {
                webPullState.animateToHidden()
            }
        }
        val isSettingsScreen = screen in setOf(
            Screen.Settings, Screen.Theme, Screen.HttpVersions, Screen.TlsCiphers, Screen.Cookies, Screen.PlayerOptions
        )
        val density = LocalDensity.current
        val navBottomPx = WindowInsets.navigationBars.getBottom(density)
        val imePx = if (!inPip && !addressFocused) {
            (WindowInsets.ime.getBottom(density) - navBottomPx).coerceAtLeast(0)
        } else 0
        @OptIn(ExperimentalLayoutApi::class)
        val imeTargetPx = if (!inPip && !addressFocused) {
            (WindowInsets.imeAnimationTarget.getBottom(density) - navBottomPx).coerceAtLeast(0)
        } else 0
        var settledImePx by remember { mutableStateOf(0) }
        val nextSettledImePx = when {
            imePx == 0 && imeTargetPx == 0 -> 0
            imeTargetPx > 0 && imePx >= imeTargetPx -> imePx
            Build.VERSION.SDK_INT < 30 && imeTargetPx == 0 && imePx > 0 -> imePx
            else -> settledImePx
        }
        if (nextSettledImePx != settledImePx) settledImePx = nextSettledImePx
        val settledImeDp by androidx.compose.animation.core.animateDpAsState(
            targetValue = with(density) { nextSettledImePx.toDp() },
            animationSpec = tween(240),
            label = "ime_settle"
        )
        var geckoWidthPx by remember { mutableStateOf(0) }
        var geckoHeightPx by remember { mutableStateOf(0) }
        Box(
            Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = settledImeDp)
                .clipToBounds()
                .onSizeChanged {
                    geckoWidthPx = it.width
                    geckoHeightPx = it.height
                }
                .pointerInput(addressFocused, imeVisible) {
                if (!addressFocused || imeVisible) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        if (event.changes.any { !it.isConsumed && it.changedToDownIgnoreConsumed() }) {
                            focus.clearFocus(force = true)
                        }
                    }
                }
            }
        ) {
            Box(Modifier.size(1.dp).focusRequester(initialContentFocus).focusable())
            if (media != null && !isSettingsScreen) {
                LaunchedEffect(media.url, browser.mediaReload) {
                    tabs.probeMediaConnection(media.url)
                }
                Box(
                    Modifier.fillMaxSize().pointerInput(canExoPullToRefresh, pullRefreshing) {
                        if (!canExoPullToRefresh) return@pointerInput
                        val touchSlop = viewConfiguration.touchSlop
                        awaitPointerEventScope {
                            while (true) {
                                val down = awaitPointerEvent(PointerEventPass.Initial)
                                val downChange = down.changes.firstOrNull { it.changedToDownIgnoreConsumed() } ?: continue
                                val pointerId = downChange.id
                                var totalX = 0f
                                var totalY = 0f
                                var pulling = false
                                var aborted = false
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    if (!change.pressed) break
                                    val delta = change.position - change.previousPosition
                                    totalX += delta.x
                                    totalY += delta.y
                                    if (!pulling && !aborted) {
                                        if (kotlin.math.abs(totalX) > touchSlop && kotlin.math.abs(totalX) > kotlin.math.abs(totalY)) {
                                            aborted = true
                                        } else if (totalY < -touchSlop) {
                                            aborted = true
                                        } else if (totalY > touchSlop) {
                                            pulling = true
                                        }
                                    }
                                    if (pulling) {
                                        change.consume()
                                        val clamped = totalY.coerceIn(0f, pullMaxOffsetPx)
                                        if (!pullRefreshing) {
                                            uiScope.launch { webPullState.snapTo((clamped / pullThresholdPx).coerceIn(0f, 1.5f)) }
                                        }
                                    }
                                }
                                if (pulling) {
                                    if (totalY >= pullThresholdPx && canExoPullToRefresh && !pullRefreshing) {
                                        pullRefreshing = true
                                        tabs.reload(browser)
                                    } else if (!pullRefreshing) {
                                        uiScope.launch { webPullState.animateToHidden() }
                                    }
                                }
                            }
                        }
                    }
                ) {
                    key(browser.id, browser.mediaReload, media) {
                        VideoPlayer(
                            media, browser.desktop, tabs.executor, lifecycleOwner,
                            supportsPip, inPip, nativeFullscreen, enterPip,
                            { nativeFullscreen = !nativeFullscreen }, onNativePlayer,
                            initialPositionMs = browser.mediaPositionMs,
                            onPositionChanged = { browser.mediaPositionMs = it },
                            onMediaCertificate = browser::updateMediaCertificate,
                            tabId = browser.id
                        )
                    }
                }
            } else if (media == null) {
                key(browser.session) {
                    var attachGeckoView by remember(browser.session) {
                        mutableStateOf(!browser.nativeHome || browser.url.isNotEmpty())
                    }
                    LaunchedEffect(browser.session, browser.nativeHome, browser.url) {
                        if (!browser.nativeHome || browser.url.isNotEmpty()) {
                            attachGeckoView = true
                        }
                    }
                    if (attachGeckoView) {
                        AndroidView(
                        factory = { context ->
                            val attachedSession = browser.session
                            BrowserGeckoView(context).apply {
                                val hostActivity = generateSequence(context) {
                                    (it as? android.content.ContextWrapper)?.baseContext
                                }.filterIsInstance<android.app.Activity>().firstOrNull()
                                if (hostActivity != null) {
                                    attachedSession.selectionActionDelegate = object :
                                        org.mozilla.geckoview.BasicSelectionActionDelegate(hostActivity, true) {
                                        private var lastSelText: String? = null
                                        private var lastSelRect: android.graphics.RectF? = null

                                        override fun onShowActionRequest(
                                            session: GeckoSession,
                                            selection: GeckoSession.SelectionActionDelegate.Selection
                                        ) {
                                            if (selection.text.isEmpty() &&
                                                !selection.isActionAvailable(GeckoSession.SelectionActionDelegate.ACTION_PASTE)
                                            ) {
                                                mActionMode?.finish()
                                                return
                                            }
                                            val prev = lastSelRect
                                            val cur = selection.screenRect
                                            if (mActionMode != null && lastSelText == selection.text && prev != null && cur != null &&
                                                abs(prev.left - cur.left) < 2f && abs(prev.top - cur.top) < 2f &&
                                                abs(prev.right - cur.right) < 2f && abs(prev.bottom - cur.bottom) < 2f
                                            ) {
                                                return
                                            }
                                            lastSelText = selection.text
                                            lastSelRect = cur?.let { android.graphics.RectF(it) }
                                            browser.hasTextSelection = true
                                            super.onShowActionRequest(session, selection)
                                        }

                                        override fun onGetContentRect(
                                            mode: android.view.ActionMode?,
                                            view: View?,
                                            outRect: android.graphics.Rect
                                        ) {
                                            super.onGetContentRect(mode, view, outRect)
                                            val selRect = mSelection?.screenRect ?: return
                                            if (view == null || view.width <= 0 || view.height <= 0) return
                                            val offscreen = outRect.bottom <= 0 || outRect.right <= 0 ||
                                                outRect.top >= view.height || outRect.left >= view.width
                                            if (offscreen) {
                                                val winLoc = IntArray(2)
                                                this@apply.getLocationInWindow(winLoc)
                                                val left = (selRect.left + winLoc[0]).toInt().coerceIn(0, view.width - 1)
                                                val top = (selRect.top + winLoc[1]).toInt().coerceIn(0, view.height - 1)
                                                val right = (selRect.right + winLoc[0]).toInt().coerceIn(left + 1, view.width)
                                                val bottom = (selRect.bottom + winLoc[1]).toInt().coerceIn(top + 1, view.height)
                                                outRect.set(left, top, right, bottom)
                                            } else {
                                                outRect.intersect(0, 0, view.width, view.height)
                                            }
                                        }

                                        override fun onHideAction(session: GeckoSession, reason: Int) {
                                            if (reason == GeckoSession.SelectionActionDelegate.HIDE_REASON_NO_SELECTION) {
                                                browser.hasTextSelection = false
                                                lastSelText = null
                                                lastSelRect = null
                                            }
                                            if (reason == GeckoSession.SelectionActionDelegate.HIDE_REASON_INVISIBLE_SELECTION &&
                                                mSelection?.text?.isNotEmpty() == true
                                            ) {
                                                return
                                            }
                                            super.onHideAction(session, reason)
                                        }
                                    }
                                }
                                setSession(attachedSession)
                                onTouchEnd = {
                                    if (browser.hasTextSelection) {
                                        runCatching {
                                            val getMag = GeckoSession::class.java.getDeclaredMethod("getMagnifier").apply {
                                                isAccessible = true
                                            }
                                            val mag = getMag.invoke(attachedSession)
                                            mag?.javaClass?.getMethod("dismiss")?.invoke(mag)
                                        }
                                        val selDelegate = attachedSession.selectionActionDelegate as? org.mozilla.geckoview.BasicSelectionActionDelegate
                                        val activeSel = selDelegate?.selection
                                        if (activeSel != null && activeSel.text.isNotEmpty()) {
                                            selDelegate.onShowActionRequest(attachedSession, activeSel)
                                        }
                                    }
                                }
                                attachedSession.textInput.getDelegate()?.let { baseDelegate ->
                                    val imeHandler = Handler(Looper.getMainLooper())
                                    var pendingHide: Runnable? = null
                                    val cancelPendingHide = {
                                        pendingHide?.let { imeHandler.removeCallbacks(it) }
                                        pendingHide = null
                                    }
                                    attachedSession.textInput.setDelegate(object : GeckoSession.TextInputDelegate {
                                        override fun restartInput(session: GeckoSession, reason: Int) {
                                            if (reason == GeckoSession.TextInputDelegate.RESTART_REASON_FOCUS) {
                                                cancelPendingHide()
                                            }
                                            baseDelegate.restartInput(session, reason)
                                        }

                                        override fun showSoftInput(session: GeckoSession) {
                                            cancelPendingHide()
                                            baseDelegate.showSoftInput(session)
                                        }

                                        override fun hideSoftInput(session: GeckoSession) {
                                            cancelPendingHide()
                                            val runnable = Runnable {
                                                pendingHide = null
                                                if (isAttachedToWindow) baseDelegate.hideSoftInput(session)
                                            }
                                            pendingHide = runnable
                                            imeHandler.postDelayed(runnable, 140L)
                                        }

                                        override fun updateSelection(
                                            session: GeckoSession,
                                            selStart: Int,
                                            selEnd: Int,
                                            compositionStart: Int,
                                            compositionEnd: Int
                                        ) {
                                            baseDelegate.updateSelection(session, selStart, selEnd, compositionStart, compositionEnd)
                                        }

                                        override fun updateExtractedText(
                                            session: GeckoSession,
                                            request: ExtractedTextRequest,
                                            text: ExtractedText
                                        ) {
                                            baseDelegate.updateExtractedText(session, request, text)
                                        }

                                        override fun updateCursorAnchorInfo(
                                            session: GeckoSession,
                                            info: CursorAnchorInfo
                                        ) {
                                            baseDelegate.updateCursorAnchorInfo(session, info)
                                        }
                                    })
                                }
                                doOnAttach { post { browser.onWebViewAttached(attachedSession, this) } }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                        onRelease = {
                            browser.detachWebView(it)
                            it.releaseSession()
                        },
                        update = {
                            val showSource = screen == Screen.Browser && !browser.nativeHome &&
                                browser.url.isNotEmpty() && browser.failure == null
                            if (!showSource) it.resetContextPress()
                            it.visibility = if (showSource) View.VISIBLE else View.INVISIBLE
                            it.pullEnabled = canWebPullToRefresh && showSource
                            it.isAtTop = browser.atTop
                            it.isRefreshing = pullRefreshing
                            it.pullTriggerThresholdPx = pullThresholdPx
                            it.onPullProgress = { px ->
                                val clamped = px.coerceIn(0f, pullMaxOffsetPx)
                                if (!pullRefreshing) {
                                    uiScope.launch { webPullState.snapTo((clamped / pullThresholdPx).coerceIn(0f, 1.5f)) }
                                }
                            }
                            it.onPullRelease = { triggered ->
                                if (triggered && canWebPullToRefresh) {
                                    pullRefreshing = true
                                    tabs.reload(browser)
                                } else {
                                    uiScope.launch { webPullState.animateToHidden() }
                                }
                            }
                        }
                    )
                    val embedded = browser.embeddedMedia
                    if (embedded != null && !isSettingsScreen &&
                        !browser.nativeHome && browser.url.isNotEmpty() && browser.failure == null &&
                        geckoWidthPx > 0 && geckoHeightPx > 0
                    ) {
                        val expandEmbedded = inPip || (nativeFullscreen && screen == Screen.Browser)
                        val showEmbedded = expandEmbedded || (screen == Screen.Browser && embedded.rect.visible)
                        val unclippedWidthPx = kotlin.math.round(embedded.rect.widthRatio * geckoWidthPx).toInt().coerceAtLeast(1)
                        val widthDp = with(density) { unclippedWidthPx.toDp() }
                        val unclippedHeightPx = kotlin.math.round(embedded.rect.heightRatio * geckoHeightPx).toInt().coerceAtLeast(1)
                        val clipHeightPx = kotlin.math.round(embedded.rect.clipHeightRatio * geckoHeightPx).toInt().coerceAtLeast(1)
                        val clipHeightDp = with(density) { clipHeightPx.toDp() }
                        val offsetX = if (showEmbedded) kotlin.math.round(embedded.rect.leftRatio * geckoWidthPx).toInt() else -20_000
                        val unclippedTopPx = kotlin.math.round(embedded.rect.topRatio * geckoHeightPx).toInt()
                        val clipTopPx = if (showEmbedded) kotlin.math.round(embedded.rect.clipTopRatio * geckoHeightPx).toInt().coerceAtLeast(0) else -20_000
                        val innerOffsetY = if (showEmbedded) unclippedTopPx - clipTopPx else 0
                        val topClipped = showEmbedded && clipTopPx > unclippedTopPx + 1
                        val bottomClipped = showEmbedded && (clipTopPx + clipHeightPx) < (unclippedTopPx + unclippedHeightPx - 1)
                        val topLeftDp = if (topClipped) 0.dp else with(density) { (embedded.rect.topLeftRadiusRatio * geckoWidthPx).toDp() }
                        val topRightDp = if (topClipped) 0.dp else with(density) { (embedded.rect.topRightRadiusRatio * geckoWidthPx).toDp() }
                        val bottomRightDp = if (bottomClipped) 0.dp else with(density) { (embedded.rect.bottomRightRadiusRatio * geckoWidthPx).toDp() }
                        val bottomLeftDp = if (bottomClipped) 0.dp else with(density) { (embedded.rect.bottomLeftRadiusRatio * geckoWidthPx).toDp() }
                        val embeddedShape = androidx.compose.foundation.shape.RoundedCornerShape(
                            topStart = topLeftDp,
                            topEnd = topRightDp,
                            bottomEnd = bottomRightDp,
                            bottomStart = bottomLeftDp
                        )
                        val embeddedModifier = Modifier
                            .offset { androidx.compose.ui.unit.IntOffset(offsetX, clipTopPx) }
                            .width(widthDp)
                            .height(clipHeightDp)
                            .clip(embeddedShape)
                            .clipToBounds()
                            .zIndex(if (showEmbedded) 5f else -1f)
                        val embeddedTarget = embedded.target
                        if (embeddedTarget == null) {
                            if (showEmbedded) Box(embeddedModifier.background(Color.Black))
                        } else {
                            key(browser.id, embeddedTarget) {
                                VideoPlayer(
                                    target = embeddedTarget,
                                    desktop = browser.desktop,
                                    executor = tabs.executor,
                                    lifecycleOwner = lifecycleOwner,
                                    supportsPip = supportsPip,
                                    inPip = inPip,
                                    fullscreen = nativeFullscreen && screen == Screen.Browser,
                                    enterPip = enterPip,
                                    toggleFullscreen = { nativeFullscreen = !nativeFullscreen },
                                    onNativePlayer = onNativePlayer,
                                    initialPositionMs = browser.mediaPositionMs,
                                    onPositionChanged = { browser.mediaPositionMs = it },
                                    onMediaCertificate = browser::updateMediaCertificate,
                                    cornerRadiusPx = 0f,
                                    contentWidthPx = if (expandEmbedded) -1 else unclippedWidthPx,
                                    contentHeightPx = if (expandEmbedded) -1 else unclippedHeightPx,
                                    contentOffsetYPx = if (expandEmbedded) 0 else innerOffsetY,
                                    tabId = browser.id,
                                    modifier = if (expandEmbedded) Modifier.fillMaxSize().zIndex(6f) else embeddedModifier
                                )
                            }
                        }
                    }
                    }
                }
            }
            if (canPullToRefresh) {
                @OptIn(ExperimentalMaterial3Api::class)
                PullToRefreshDefaults.Indicator(
                    state = webPullState,
                    isRefreshing = pullRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter).zIndex(8f)
                )
            }
            when {
                media != null && screen == Screen.Browser -> Unit
                screen == Screen.Theme -> Column {
                    ThemeRow("Dark Theme", tabs.dark) { tabs.setTheme(true) }
                    ThemeRow("Light Theme", !tabs.dark) { tabs.setTheme(false) }
                }
                screen == Screen.TlsCiphers -> CipherSettings(tabs)
                screen == Screen.Cookies -> CookieSettings(tabs)
                screen == Screen.PlayerOptions -> PlayerOptionsSettings(LocalContext.current)
                screen == Screen.HttpVersions -> Column {
                    ListItem(
                        headlineContent = { Text("HTTP/1.1") },
                        supportingContent = { Text("Always available") },
                        trailingContent = { Checkbox(checked = true, onCheckedChange = null, enabled = false) }
                    )
                    ListItem(
                        headlineContent = { Text("HTTP/2") },
                        trailingContent = { Checkbox(tabs.http2Enabled, onCheckedChange = null) },
                        modifier = Modifier.toggleable(tabs.http2Enabled, role = androidx.compose.ui.semantics.Role.Checkbox, onValueChange = tabs::setHttp2)
                    )
                    ListItem(
                        headlineContent = { Text("HTTP/3") },
                        supportingContent = { Text("QUIC") },
                        trailingContent = { Checkbox(tabs.http3Enabled, onCheckedChange = null) },
                        modifier = Modifier.toggleable(tabs.http3Enabled, role = androidx.compose.ui.semantics.Role.Checkbox, onValueChange = tabs::setHttp3)
                    )
                    if (tabs.httpChangePending) {
                        Text("Restart BrowserEngine to apply this change.", Modifier.padding(16.dp))
                    }
                }
                screen == Screen.Downloads -> Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    DownloadList(
                        tabs.downloads,
                        enhanced = ServerExperiment.ENHANCED_DOWNLOADS.key in activeExperiments
                    )
                }
                screen == Screen.History -> Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HistoryList(tabs.history) { url ->
                        screen = Screen.Browser
                        browser.navigate(url)
                    }
                }
                screen == Screen.Settings -> Column(Modifier.verticalScroll(rememberScrollState())) {
                    val settingsContext = LocalContext.current
                    val checkDefaultBrowser: () -> Boolean = {
                        if (Build.VERSION.SDK_INT >= 29) {
                            runCatching {
                                val rm = settingsContext.getSystemService(android.app.role.RoleManager::class.java)
                                rm != null && rm.isRoleHeld(android.app.role.RoleManager.ROLE_BROWSER)
                            }.getOrDefault(false)
                        } else {
                            val resolve = settingsContext.packageManager.resolveActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
                                PackageManager.MATCH_DEFAULT_ONLY
                            )
                            resolve?.activityInfo?.packageName == settingsContext.packageName
                        }
                    }
                    var isDefaultBrowser by remember { mutableStateOf(checkDefaultBrowser()) }
                    val defaultBrowserLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
                    ) {
                        isDefaultBrowser = checkDefaultBrowser()
                    }
                    ListItem(
                        headlineContent = { Text("Default browser") },
                        supportingContent = {
                            Text(if (isDefaultBrowser) "BrowserEngine is your default browser" else "Set BrowserEngine as default for links")
                        },
                        leadingContent = { Icon(Icons.Default.Public, null) },
                        modifier = Modifier.clickable {
                            if (Build.VERSION.SDK_INT >= 29) {
                                val rm = settingsContext.getSystemService(android.app.role.RoleManager::class.java)
                                if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_BROWSER)) {
                                    defaultBrowserLauncher.launch(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_BROWSER))
                                    return@clickable
                                }
                            }
                            runCatching {
                                defaultBrowserLauncher.launch(Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                            }
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Theme") }, supportingContent = { Text(if (tabs.dark) "Dark Theme" else "Light Theme") },
                        leadingContent = { Icon(Icons.Default.Palette, null) },
                        modifier = Modifier.clickable { screen = Screen.Theme }
                    )
                    ListItem(
                        headlineContent = { Text("HTTP versions") },
                        supportingContent = {
                            Text(buildList {
                                add("HTTP/1.1")
                                if (tabs.http2Enabled) add("HTTP/2")
                                if (tabs.http3Enabled) add("HTTP/3")
                            }.joinToString(", "))
                        },
                        leadingContent = { Icon(Icons.Default.Language, null) },
                        modifier = Modifier.clickable { screen = Screen.HttpVersions }
                    )
                    ListItem(
                        headlineContent = { Text("TLS cipher suites") },
                        leadingContent = { Icon(Icons.Default.Lock, null) },
                        modifier = Modifier.clickable { screen = Screen.TlsCiphers }
                    )
                    ListItem(
                        headlineContent = { Text("Cookies") },
                        supportingContent = { Text(if (tabs.cookiesAllowed) "Enabled" else "Blocked") },
                        leadingContent = { Icon(Icons.Default.Cookie, null) },
                        modifier = Modifier.clickable { screen = Screen.Cookies }
                    )
                    ListItem(
                        headlineContent = { Text("Player Options") },
                        supportingContent = { Text("Preferred codecs, default quality, and HW/SW decoders") },
                        leadingContent = { Icon(Icons.Default.PlayArrow, null) },
                        modifier = Modifier.clickable { screen = Screen.PlayerOptions }
                    )
                    ServerExperimentSettings(activeExperiments)
                    ListItem(
                        headlineContent = { Text("Disable website cache") },
                        supportingContent = {
                            Text(if (tabs.cacheChangePending) "Restart BrowserEngine to apply this change."
                                else "Disable the HTTP cache for websites.")
                        },
                        trailingContent = { Switch(tabs.websiteCacheDisabled, tabs::updateWebsiteCache) }
                    )
                    ListItem(
                        headlineContent = { Text("Disable Service Workers only on Main Document") },
                        supportingContent = {
                            Text(if (tabs.documentWorkerChangePending) "Restart BrowserEngine to apply this change."
                                else "Load top-level pages from the network for live connection details.")
                        },
                        trailingContent = { Switch(tabs.bypassDocumentServiceWorker, tabs::updateDocumentWorkerBypass) }
                    )
                    ListItem(
                        headlineContent = { Text("Open links in external apps directly") },
                        supportingContent = {
                            Text("Skip the \"Continue to app\" snackbar when a link can open an installed app.")
                        },
                        trailingContent = { Switch(tabs.openExternalAppsDirectly, tabs::updateOpenExternalAppsDirectly) }
                    )
                    val geckoVersion = remember {
                        GeckoSession.getDefaultUserAgent().substringAfter("rv:", "").substringBefore(")")
                            .ifBlank { BuildConfig.GECKOVIEW_MAJOR }
                            .removeSuffix(".0")
                    }
                    val aboutContext = LocalContext.current
                    ListItem(headlineContent = { Text("About BrowserEngine") },
                        supportingContent = { Text("Version ${manifestVersionName(aboutContext)} · GeckoView $geckoVersion") })
                }
                screen == Screen.Connection -> Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ConnectionScreen(
                        browser,
                        showCertificate = if (ServerExperiment.CERTIFICATE_DETAILS.key in activeExperiments &&
                            browser.displayUrl.toHttpUriOrNull()?.scheme.equals("https", true)
                        ) ({ screen = Screen.Certificate }) else null,
                        reload = { screen = Screen.Browser; browser.reload(bypassCache = true) }
                    )
                }
                screen == Screen.Weather -> Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    WeatherDetailsScreen(
                        tabs.nativeHomeWeather, tabs.weatherUpdating, tabs.weatherBackoffSeconds,
                        tabs.weatherError, tabs::refreshWeather
                    )
                }
                screen == Screen.Certificate -> Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val cert = browser.certificate
                    CertificateDetails(cert, browser.certificateRejected || browser.untrustedCertificateScreen || (cert == null && browser.failure != null))
                }
                else -> {
                    when {
                        browser.nativeHome -> Surface(
                            Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            NativeHomeScreen(
                                tabs.nativeHomeSections,
                                tabs.nativeHomeWeather,
                                tabs.savedWeatherLocation,
                                tabs.weatherUpdating,
                                tabs.weatherError,
                                tabs.weatherBackoffSeconds,
                                if (ServerExperiment.WEATHER_DETAILS.key in activeExperiments) ({
                                    screen = Screen.Weather
                                    if (tabs.nativeHomeWeather?.daily.isNullOrEmpty()) tabs.refreshWeather()
                                }) else null,
                                ServerExperiment.WEATHER_LOADING_PLACEHOLDER.key in activeExperiments,
                                browser.homeBackoffSeconds,
                                browser.homeLoading,
                                tabs.incognito,
                                tabs.executor,
                                tabs.homeClient,
                                search = { query ->
                                    focus.clearFocus()
                                    val searchUrl = "https://www.google.com/search?q=${Uri.encode(query)}"
                                    tabs.history.recordSearch(query, searchUrl, tabs.incognito)
                                    browser.navigate(searchUrl)
                                },
                                navigate = browser::navigate,
                                searchLocations = tabs::searchWeatherLocations,
                                updateWeather = tabs::updateWeather,
                                refreshWeather = tabs::refreshWeather,
                                retry = { tabs.openHome(browser) },
                                pullToRefreshEnabled = pullToRefreshEnabled,
                                reloading = browser.homeReloading,
                                onReload = { tabs.reload(browser) }
                            )
                        }
                        browser.homeLoading -> Column(
                            Modifier.align(Alignment.Center).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CircularProgressIndicator()
                            Text("Loading")
                        }
                        !browser.popup && browser.url.isEmpty() && homePresentation(activeExperiments) == HomePresentation.Basic -> {
                            val appear = remember(browser.id) { MutableTransitionState(false).apply { targetState = true } }
                            AnimatedVisibility(
                                visibleState = appear, modifier = Modifier.align(Alignment.Center),
                                enter = fadeIn(tween(180))
                            ) {
                                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Image(painterResource(R.drawable.ic_browser), "BrowserEngine icon", Modifier.size(96.dp))
                                    Spacer(Modifier.height(20.dp))
                                    Text("BrowserEngine", style = MaterialTheme.typography.headlineLarge)
                                    if (tabs.incognito) {
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.VisibilityOff,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                "Incognito Mode",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        browser.failure != null -> Column(
                            Modifier.align(Alignment.Center).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val parts = browser.failure.orEmpty().split('\n', limit = 2)
                            Text(parts[0], style = MaterialTheme.typography.titleMedium)
                            if (parts.size > 1 && parts[1].isNotBlank()) {
                                Text(
                                    parts[1],
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = browser::reload) { Text("Try again") }
                        }
                    }
                    PageProgressBar(
                        browser = browser,
                        visible = screen == Screen.Browser && !inPip && !webFullscreen &&
                            !browser.homeLoading && (browser.url.isNotEmpty() || browser.popup)
                    )
                    @OptIn(ExperimentalMaterial3Api::class)
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) { data ->
                        key(data) {
                            val dismissState = rememberSwipeToDismissBoxState(
                                confirmValueChange = { value ->
                                    if (value != SwipeToDismissBoxValue.Settled) {
                                        data.dismiss()
                                        true
                                    } else false
                                }
                            )
                            SwipeToDismissBox(
                                state = dismissState,
                                backgroundContent = {},
                                enableDismissFromStartToEnd = true,
                                enableDismissFromEndToStart = true
                            ) {
                                Snackbar(snackbarData = data)
                            }
                        }
                    }
                }
            }
            val typed = address.text.toString().trim()
            val matches = if (addressFocused && screen == Screen.Browser && !inPip) {
                if (typed.isEmpty() || typed == displayedUrl) {
                    tabs.history.entries.toList()
                } else {
                    tabs.history.entries.filter {
                        it.title.contains(typed, ignoreCase = true) || it.url.contains(typed, ignoreCase = true)
                    }.take(6)
                }
            } else emptyList()
            var lastVisibleMatches by remember { mutableStateOf<List<HistoryEntry>>(emptyList()) }
            if (matches.isNotEmpty()) lastVisibleMatches = matches
            AnimatedVisibility(
                visible = matches.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).zIndex(10f).windowInsetsPadding(WindowInsets.ime),
                enter = fadeIn(tween(150)) + androidx.compose.animation.expandVertically(tween(180), expandFrom = Alignment.Top),
                exit = fadeOut(tween(130)) + androidx.compose.animation.shrinkVertically(tween(150), shrinkTowards = Alignment.Top)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp
                ) {
                    LazyColumn {
                        items(lastVisibleMatches, key = { it.id }, contentType = { it.type }) { item ->
                            val favicon = if (item.type == HistoryType.SITE) tabs.history.iconFor(item.url) else null
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focus.clearFocus()
                                        browser.navigate(item.url)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                when {
                                    item.type == HistoryType.SEARCH -> Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(24.dp))
                                    favicon != null -> Image(
                                        bitmap = favicon,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(24.dp).clip(MaterialTheme.shapes.extraSmall)
                                    )
                                    else -> Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.width(16.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        item.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        item.url,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (!inPip) browser.mediaChoice?.let { target ->
        AlertDialog(
            onDismissRequest = { browser.mediaChoice = null },
            title = { Text("Open in video player?") },
            confirmButton = {
                TextButton(onClick = { browser.mediaChoice = null; browser.openMedia(target) }) { Text("Play") }
            },
            dismissButton = {
                TextButton(onClick = {
                    browser.mediaChoice = null
                    tabs.downloads.fetch(tabs.executor, target.url, browser.desktop, tabs.incognito)
                }) { Text("Download") }
            }
        )
    }
    if (!inPip) browser.downloadChoice?.let { target ->
        if (ServerExperiment.CONTEXT_MENU_ACTIONS.key in activeExperiments) {
            val context = LocalContext.current
            val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
            @OptIn(ExperimentalMaterial3Api::class)
            ModalBottomSheet(
                onDismissRequest = { browser.downloadChoice = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                val previewUrl = target.imageUrl ?: target.linkUrl.orEmpty()
                Column(
                    Modifier.fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(bottom = 16.dp)
                ) {
                    Text(
                        text = previewUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                    HorizontalDivider(Modifier.padding(bottom = 4.dp))
                    @Composable
                    fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
                        ListItem(
                            headlineContent = { Text(label) },
                            leadingContent = { Icon(icon, contentDescription = null) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
                        )
                    }
                    target.imageUrl?.let { img ->
                        ActionRow(Icons.Default.Image, "Open image") {
                            browser.downloadChoice = null
                            browser.navigate(img)
                        }
                        ActionRow(Icons.Default.OpenInNew, "Open image in new tab") {
                            browser.downloadChoice = null
                            tabs.newTab(img, parentTabId = browser.id, incognito = browser.incognito)
                        }
                        ActionRow(Icons.Default.Download, "Download image") {
                            browser.downloadChoice = null
                            tabs.downloads.fetch(tabs.executor, img, browser.desktop, browser.incognito)
                        }
                        ActionRow(Icons.Default.ContentCopy, "Copy image") {
                            browser.downloadChoice = null
                            uiScope.launch {
                                val uri = withContext(Dispatchers.IO) {
                                    copyImageToCacheUri(context, tabs.executor, img)
                                }
                                if (uri != null) {
                                    clipboard?.setPrimaryClip(android.content.ClipData.newUri(context.contentResolver, "Image", uri))
                                    android.widget.Toast.makeText(context, "Image copied", android.widget.Toast.LENGTH_SHORT).show()
                                } else {
                                    android.widget.Toast.makeText(context, "Could not copy image", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        ActionRow(Icons.Default.Link, "Copy image link") {
                            browser.downloadChoice = null
                            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Image URL", img))
                            android.widget.Toast.makeText(context, "Link copied", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                    if (target.imageUrl != null && target.linkUrl != null) {
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    }
                    target.linkUrl?.let { link ->
                        ActionRow(Icons.Default.OpenInNew, "Open link in new tab") {
                            browser.downloadChoice = null
                            tabs.newTab(link, parentTabId = browser.id, incognito = browser.incognito)
                        }
                        ActionRow(Icons.Default.Download, "Download link") {
                            browser.downloadChoice = null
                            tabs.downloads.fetch(tabs.executor, link, browser.desktop, browser.incognito)
                        }
                        ActionRow(Icons.Default.Link, "Copy link") {
                            browser.downloadChoice = null
                            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("URL", link))
                            android.widget.Toast.makeText(context, "Link copied", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        } else {
            val fallbackUrl = target.linkUrl ?: target.imageUrl ?: return@let
            AlertDialog(
                onDismissRequest = { browser.downloadChoice = null },
                title = { Text("Download file?") },
                text = { Text(fallbackUrl, maxLines = 3, overflow = TextOverflow.Ellipsis) },
                confirmButton = {
                    TextButton(onClick = {
                        browser.downloadChoice = null
                        tabs.downloads.fetch(tabs.executor, fallbackUrl, browser.desktop, tabs.incognito)
                    }) { Text("Download") }
                },
                dismissButton = { TextButton(onClick = { browser.downloadChoice = null }) { Text("Cancel") } }
            )
        }
    }
    if (!inPip && !browser.nativeHome && !addressFocused && screen == Screen.Browser && PasswordManager.activeSuggestions.isNotEmpty()) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .graphicsLayer {
                    val imeBottom = (imeInsets.getBottom(density) - navInsets.getBottom(density)).coerceAtLeast(0)
                    translationY = -imeBottom.toFloat()
                }
        ) {
            LoginSuggestionBar(
                suggestions = PasswordManager.activeSuggestions,
                onSelect = { selected ->
                    browser.videoPort?.postMessage(
                        JSONObject()
                            .put("action", "fill_login")
                            .put("username", selected.username)
                            .put("password", selected.password)
                    )
                    PasswordManager.activeSuggestions = emptyList()
                },
                onDelete = { target ->
                    PasswordManager.delete(pwdContext, target)
                }
            )
        }
    }
    }
}

@Composable
private fun TabCounter(count: Int, open: () -> Unit) {
    IconButton(onClick = open, modifier = Modifier.size(42.dp)) {
        Box(
            Modifier.size(width = 29.dp, height = 29.dp)
                .semantics { contentDescription = "$count open tabs" }
        ) {
            val shape = RoundedCornerShape(6.dp)
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).size(23.dp),
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {}
            Surface(
                modifier = Modifier.align(Alignment.BottomStart).size(24.dp),
                shape = shape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AnimatedContent(
                        targetState = count,
                        transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                        label = "Open tabs"
                    ) {
                        Text(if (it > 99) "99+" else it.toString(), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabList(
    tabs: BrowserTabs,
    experiments: Set<String>,
    open: (BrowserSession) -> Unit
) {
    val compact = ServerExperiment.COMPACT_TAB_CARDS.key in experiments
    val showThumbnails = ServerExperiment.TAB_THUMBNAILS.key in experiments
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            LazyVerticalGrid(
                columns = if (compact && !showThumbnails) GridCells.Fixed(1) else GridCells.Adaptive(156.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(tabs.tabs, key = { it.id }) { tab ->
                    val selected = tab === tabs.current
                    val isHome = tab.nativeHome && tab.media == null
                    val host = tab.displayUrl.toHttpUriOrNull()?.httpHost.orEmpty()
                    val favicon = if (isHome || tab.media != null) null else tabs.history.iconFor(tab.displayUrl)
                    if (!isHome && tab.media == null && host.isNotEmpty() && !tab.incognito) {
                        LaunchedEffect(tab.displayUrl) { tabs.history.ensureFavicon(tab.displayUrl, tabs.executor) }
                    }
                    val title = tab.title.takeIf { tab.media == null }.orEmpty().ifBlank { host.ifBlank { "New tab" } }
                    val thumb = if (showThumbnails && !isHome && tab.media == null) tab.thumbnail else null
                    OutlinedCard(
                        onClick = { open(tab) },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(200), placementSpec = tween(240), fadeOutSpec = tween(200)
                        ).fillMaxWidth().heightIn(
                            min = if (compact && !showThumbnails) 52.dp else if (showThumbnails) 200.dp else 112.dp
                        ),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = if (selected && !showThumbnails) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 10.dp, top = 2.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (favicon != null) {
                                SiteFavicon(favicon, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                            } else if (showThumbnails || host.isNotEmpty()) {
                                Icon(
                                    when {
                                        tab.media != null -> Icons.Default.PlayArrow
                                        isHome -> Icons.Default.Home
                                        else -> Icons.Default.Language
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp).padding(end = 2.dp),
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (compact && !showThumbnails && host.isNotEmpty() && host != title) {
                                    Text(host, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            NavigationIcon(Icons.Default.Close, "Close $title") { tabs.closeTab(tab) }
                        }
                        if (showThumbnails) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.85f)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center
                            ) {
                                val thumbBitmap = remember(thumb) { thumb?.asImageBitmap() }
                                if (thumbBitmap != null) {
                                    Image(
                                        bitmap = thumbBitmap,
                                        contentDescription = title,
                                        contentScale = ContentScale.Crop,
                                        alignment = Alignment.TopCenter,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        if (favicon != null) {
                                            SiteFavicon(favicon, null, Modifier.size(28.dp))
                                        } else {
                                            Icon(
                                                when {
                                                    tab.media != null -> Icons.Default.PlayArrow
                                                    isHome -> Icons.Default.Home
                                                    else -> Icons.Default.Language
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(28.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            if (isHome) "Home" else host.ifEmpty { "New tab" },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else if (!compact && host.isNotEmpty()) {
                            Text(
                                host, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = tabs.tabs.isEmpty(),
                modifier = Modifier.align(Alignment.Center),
                enter = fadeIn(tween(220, delayMillis = 160)),
                exit = fadeOut(tween(120))
            ) {
                Column(
                    Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("No tabs open", style = MaterialTheme.typography.headlineSmall)
                    Text("Tap + to open a new tab.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun CipherSettings(tabs: BrowserTabs) {
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            ListItem(
                headlineContent = { Text("Cipher suites offered in ClientHello") },
                supportingContent = {
                    Text(if (tabs.cipherChangePending) "Restart BrowserEngine to apply your selection."
                    else "Select the cipher suites to offer on new TLS connections over TCP. HTTP/3 uses GeckoView’s QUIC cipher list.")
                }
            )
            TextButton(onClick = tabs::resetCiphers, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text("Restore defaults")
            }
        }
        item {
            Text("TLS 1.3", Modifier.padding(16.dp), style = MaterialTheme.typography.titleSmall)
        }
        items(TlsCipherSuite.entries.filter { it.tls13 }, key = { it.preference }) {
            CipherRow(it, tabs)
        }
        item {
            Text("TLS 1.2", Modifier.padding(16.dp), style = MaterialTheme.typography.titleSmall)
        }
        items(TlsCipherSuite.entries.filterNot { it.tls13 }, key = { it.preference }) {
            CipherRow(it, tabs)
        }
    }
}

@Composable
private fun CipherRow(cipher: TlsCipherSuite, tabs: BrowserTabs) {
    val checked = cipher in tabs.enabledCiphers
    val enabled = !checked || tabs.enabledCiphers.size > 1
    ListItem(
        headlineContent = { Text(cipher.suiteName, style = MaterialTheme.typography.bodySmall) },
        trailingContent = { Checkbox(checked = checked, onCheckedChange = null, enabled = enabled) },
        modifier = Modifier.clickable(enabled = enabled) { tabs.toggleCipher(cipher) }
    )
}

@Composable
private fun NavigationIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean = true,
    action: () -> Unit
) {
    IconButton(onClick = action, enabled = enabled, modifier = Modifier.size(42.dp)) {
        Icon(icon, label, Modifier.size(21.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun PageBar(title: String, back: () -> Unit) {
    TopAppBar(title = { Text(title) }, navigationIcon = {
        IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
    })
}

@Composable private fun ThemeRow(label: String, selected: Boolean, update: () -> Unit) {
    ListItem(headlineContent = { Text(label) },
        leadingContent = { RadioButton(selected, onClick = null) },
        modifier = Modifier.clickable(onClick = update))
}

@Composable
private fun PageProgressBar(browser: BrowserSession, visible: Boolean) {
    AnimatedVisibility(
        visible = visible && browser.progress < 100,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        LinearProgressIndicator(progress = { browser.progress / 100f }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun CertificateDetails(certificate: java.security.cert.X509Certificate?, rejected: Boolean) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (rejected) {
            Text(
                "Certificate details cannot be shown while on the untrusted certificate screen.",
                color = MaterialTheme.colorScheme.error
            )
            return@Column
        }
        if (certificate == null) {
            Text("No certificate details are available for this page.")
            return@Column
        }
        val names = remember(certificate) { android.net.http.SslCertificate(certificate) }
        val formatter = remember { java.text.DateFormat.getDateTimeInstance() }
        val alternativeNames = remember(certificate) {
            runCatching {
                certificate.subjectAlternativeNames.orEmpty().mapNotNull { entry ->
                    if (entry.firstOrNull() in listOf(2, 7)) entry.getOrNull(1) as? String else null
                }.distinct()
            }.getOrDefault(emptyList())
        }
        Text("Issued to", style = MaterialTheme.typography.titleMedium)
        CertificateName(
            names.issuedTo.cName.orEmpty(),
            names.issuedTo.oName.orEmpty(),
            names.issuedTo.uName.orEmpty()
        )
        if (alternativeNames.isNotEmpty()) {
            ListItem(
                headlineContent = { Text("Subject Alternative Names (SAN)") },
                supportingContent = {
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(alternativeNames.joinToString("\n"))
                    }
                }
            )
        }
        Text("Issued by", style = MaterialTheme.typography.titleMedium)
        CertificateName(
            names.issuedBy.cName.orEmpty(),
            names.issuedBy.oName.orEmpty(),
            names.issuedBy.uName.orEmpty()
        )
        Text("Validity period", style = MaterialTheme.typography.titleMedium)
        ListItem(headlineContent = { Text("Valid from") }, supportingContent = { Text(formatter.format(certificate.notBefore)) })
        ListItem(headlineContent = { Text("Valid until") }, supportingContent = { Text(formatter.format(certificate.notAfter)) })
        ListItem(headlineContent = { Text("Serial number") }, supportingContent = { Text(certificate.serialNumber.toString(16).uppercase()) })
    }
}

@Composable
private fun CertificateName(cn: String, o: String, ou: String) {
    val unavailable = "Not specified"
    ListItem(headlineContent = { Text("Common Name (CN)") }, supportingContent = { Text(cn.ifBlank { unavailable }) })
    ListItem(headlineContent = { Text("Organization (O)") }, supportingContent = { Text(o.ifBlank { unavailable }) })
    ListItem(headlineContent = { Text("Organizational Unit (OU)") }, supportingContent = { Text(ou.ifBlank { unavailable }) })
}

@Composable private fun ConnectionScreen(
    browser: BrowserSession,
    showCertificate: (() -> Unit)?,
    reload: () -> Unit
) {
    val url = browser.displayUrl.toHttpUriOrNull()
    val info = if (browser.media != null) {
        browser.mediaSecurity?.takeIf { it.optString("url").sameOriginAs(browser.displayUrl) }
            ?: browser.securityFor(browser.displayUrl)
    } else {
        browser.securityFor(browser.displayUrl)
    }
    fun field(name: String) = info?.optString(name).orEmpty()
    fun show(value: String) = value.ifBlank { "Unavailable" }
    val httpDisplay = field("http").ifBlank {
        when (field("navProtocol").lowercase()) {
            "h3" -> "HTTP/3"
            "h2" -> "HTTP/2"
            "http/1.1" -> "HTTP/1.1"
            else -> ""
        }
    }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (url == null) {
            Text("Open a website to see its connection details.")
            return@Column
        }
        if (browser.untrustedCertificateScreen) {
            Text(
                "Connection details cannot be shown while on the untrusted certificate screen.",
                color = MaterialTheme.colorScheme.error
            )
            return@Column
        }
        if (browser.failure != null) {
            Text(
                "Connection details cannot be shown while on an error screen.",
                color = MaterialTheme.colorScheme.error
            )
            return@Column
        }
        Text(url.httpHost.orEmpty(), style = MaterialTheme.typography.titleLarge)
        if (showCertificate != null) {
            ListItem(
                headlineContent = { Text("Certificate Details") },
                leadingContent = { Icon(Icons.Default.Lock, null) },
                modifier = Modifier.clickable(onClick = showCertificate)
            )
        }
        if (url.scheme.equals("http", true)) {
            Text("Unencrypted HTTP connection", color = MaterialTheme.colorScheme.error)
            Text("Your Connection is not encrypted")
        } else {
            if (field("state") == "weak" || field("state") == "broken") {
                Text("This connection has security issues.", color = MaterialTheme.colorScheme.error)
            }
            ListItem(headlineContent = { Text("Cipher suite") }, supportingContent = { Text(show(field("cipher"))) })
            ListItem(headlineContent = { Text("Key exchange") }, supportingContent = { Text(show(keyExchangeLabel(field("keyExchange")))) })
            ListItem(headlineContent = { Text("TLS version") }, supportingContent = { Text(show(tlsVersionLabel(field("tls")))) })
        }
        ListItem(headlineContent = { Text("HTTP version") }, supportingContent = { Text(show(httpVersionLabel(httpDisplay))) })
        val ip = remoteAddressLabel(field("ip"))
        val cached = info?.optBoolean("fromCache") == true
        ListItem(
            headlineContent = { Text("Remote IP address") },
            supportingContent = {
                Text(when {
                    ip.isNotEmpty() && info?.optBoolean("cachedIp") == true -> "$ip · Last connection"
                    ip.isNotEmpty() -> ip
                    cached -> "Page loaded from cache"
                    else -> "No remote address reported"
                })
            }
        )
        if (ip.isEmpty()) TextButton(onClick = reload) { Text("Reload to check") }
    }
}

@Suppress("DEPRECATION")
@Composable private fun VideoPlayer(
    target: MediaTarget,
    desktop: Boolean,
    executor: GeckoWebExecutor,
    lifecycleOwner: LifecycleOwner,
    supportsPip: Boolean,
    inPip: Boolean,
    fullscreen: Boolean,
    enterPip: (Rational) -> Boolean,
    toggleFullscreen: () -> Unit,
    onNativePlayer: (Player?) -> Unit,
    initialPositionMs: Long = 0L,
    onPositionChanged: (Long) -> Unit = {},
    onMediaCertificate: (String, java.security.cert.X509Certificate?) -> Unit = { _, _ -> },
    cornerRadiusPx: Float = 0f,
    contentWidthPx: Int = -1,
    contentHeightPx: Int = -1,
    contentOffsetYPx: Int = 0,
    tabId: Long = -1L,
    modifier: Modifier = Modifier.fillMaxSize()
) {
    val context = LocalContext.current
    val lifecycle = lifecycleOwner.lifecycle
    var failure by remember(target) { mutableStateOf<String?>(null) }
    var aspect by remember(target) { mutableStateOf<Rational?>(null) }
    var tracks by remember(target) { mutableStateOf(Tracks.EMPTY) }
    var showTracks by remember(target) { mutableStateOf(false) }
    var lastTracksDismissAtMs by remember(target) { mutableStateOf(0L) }
    val streamStats = remember(target) { ExoStreamStats() }
    val player = remember(target, desktop, tabId) {
        val resolvedPlayUrl = resolveLocalPlaybackUri(context, target.playUrl)
        val reused = PipSessionHost.exoPlayer?.takeIf {
            PipSessionHost.exoActive &&
                (tabId < 0L || PipSessionHost.exoTabId == tabId) &&
                it.currentMediaItem?.localConfiguration?.uri?.toString() == resolvedPlayUrl
        }
        if (reused != null) {
            PipSessionHost.exoDetachedFromMain = false
            tracks = reused.currentTracks
            reused.videoSize.let { size ->
                if (size.width > 0 && size.height > 0) {
                    val width = (size.width * size.pixelWidthHeightRatio).toLong()
                    aspect = videoAspect(width, size.height.toLong())
                }
            }
            return@remember reused
        }
        if (PipSessionHost.exoActive && PipSessionHost.exoTabId == tabId) {
            PipSessionHost.stopExoForTab(tabId)
        }
        runCatching {
            val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
            val factory = geckoPlaybackDataSource(
                context, executor, BrowserNetwork.agent(desktop), target.referer
            ) { response ->
                val cert = response.certificate
                if (cert != null) {
                    val uri = response.uri
                    mainHandler.post { onMediaCertificate(uri, cert) }
                }
            }
            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(8_000, 180_000, 1_500, 3_000)
                .setTargetBufferBytes(32 * 1024 * 1024)
                .setPrioritizeTimeOverSizeThresholds(false)
                .build()
            val renderersFactory = PlaybackPreferences.createRenderersFactory(context, streamStats)
            ExoPlayer.Builder(context, renderersFactory)
                .setLoadControl(loadControl)
                .setSeekBackIncrementMs(10_000)
                .setSeekForwardIncrementMs(10_000)
                .setMediaSourceFactory(DefaultMediaSourceFactory(factory))
                .build().apply {
                    streamStats.attach(this)
                    trackSelectionParameters = trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                    val retryHandler = android.os.Handler(android.os.Looper.getMainLooper())
                    var retryCount = 0
                    var pendingRetry: Runnable? = null
                    addListener(object : Player.Listener {
                        override fun onTracksChanged(current: Tracks) {
                            tracks = current
                            selectBestTracks(this@apply, current)
                        }
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (playbackState == Player.STATE_READY) {
                                retryCount = 0
                                failure = null
                                pendingRetry?.let(retryHandler::removeCallbacks)
                                pendingRetry = null
                            }
                        }
                        override fun onPlayerError(error: PlaybackException) {
                            val authEx = generateSequence(error as Throwable) { it.cause }
                                .filterIsInstance<MediaAuthRequiredException>().firstOrNull()
                            if (authEx != null) {
                                val resumePlay = playWhenReady
                                val resumePos = currentPosition.coerceAtLeast(0L)
                                pendingHttpAuth = PendingHttpAuth(
                                    key = authEx.host,
                                    host = authEx.host,
                                    message = authEx.realm,
                                    initialUser = "",
                                    initialPass = "",
                                    onConfirm = { _, _ ->
                                        failure = null
                                        retryCount = 0
                                        if (resumePos > 0L) seekTo(resumePos)
                                        prepare()
                                        playWhenReady = resumePlay
                                    },
                                    onDismiss = {
                                        failure = "Authentication required"
                                    }
                                )
                                return
                            }
                            val rangeMsg = generateSequence(error as Throwable) { it.cause }
                                .filterIsInstance<MediaRangeRequiredException>().firstOrNull()?.message
                            if (rangeMsg != null) {
                                failure = rangeMsg
                                return
                            }
                            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                                android.util.Log.w("BrowserEngine", "ExoPlayer behind live window, auto-recovering")
                                seekToDefaultPosition()
                                prepare()
                                return
                            }
                            retryCount++
                            if (retryCount <= 12) {
                                val delayMs = (retryCount * 500L).coerceAtMost(3_000L)
                                val resumePlay = playWhenReady
                                val isLive = isCurrentMediaItemLive || isCurrentMediaItemDynamic
                                val resumePos = currentPosition.coerceAtLeast(0L)
                                android.util.Log.w("BrowserEngine", "ExoPlayer error ${error.errorCodeName}, auto-recover #$retryCount in ${delayMs}ms")
                                pendingRetry?.let(retryHandler::removeCallbacks)
                                val r = Runnable {
                                    pendingRetry = null
                                    if (isLive) {
                                        seekToDefaultPosition()
                                    } else if (resumePos > 0L) {
                                        seekTo(resumePos)
                                    }
                                    prepare()
                                    playWhenReady = resumePlay
                                }
                                pendingRetry = r
                                retryHandler.postDelayed(r, delayMs)
                                return
                            }
                            android.util.Log.e("BrowserEngine", "ExoPlayer playback failed after retries: ${error.errorCodeName}")
                            failure = error.errorCodeName
                        }
                        override fun onVideoSizeChanged(size: com.google.android.exoplayer2.video.VideoSize) {
                            if (size.width > 0 && size.height > 0) {
                                val width = (size.width * size.pixelWidthHeightRatio).toLong()
                                aspect = videoAspect(width, size.height.toLong())
                            }
                        }
                    })
                    setMediaItem(
                        MediaItem.Builder().setUri(resolvedPlayUrl).setMimeType(target.mime).build(),
                        initialPositionMs.coerceAtLeast(0L)
                    )
                    prepare()
                    playWhenReady = true
                }
        }.getOrNull()
    }
    if (player == null) {
        Text("The video player could not be initialized.", Modifier.padding(16.dp))
        return
    }
    DisposableEffect(player, lifecycle) {
        onNativePlayer(player)
        val observer = object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                val pos = player.currentPosition.coerceAtLeast(0L)
                if (pos > 0L) onPositionChanged(pos)
                if (PipSessionHost.exoPlayer !== player && !PipSessionHost.keepPlayingForOverlay) {
                    player.pause()
                }
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            val pos = player.currentPosition.coerceAtLeast(0L)
            if (pos > 0L) onPositionChanged(pos)
            lifecycle.removeObserver(observer)
            onNativePlayer(null)
            if (PipSessionHost.exoActive && PipSessionHost.exoPlayer === player) {
                PipSessionHost.exoDetachedFromMain = true
            } else {
                player.release()
            }
        }
    }
    Box(modifier.background(Color.Black)) {
        val exoInPip = PipSessionHost.exoActive && PipSessionHost.inPipMode
        AndroidView(
            factory = { viewContext ->
                android.widget.FrameLayout(viewContext).apply {
                    clipChildren = true
                    clipToPadding = true
                    val pv = (LayoutInflater.from(viewContext).inflate(R.layout.browser_video_player, this, false) as PlayerView).apply {
                        isFocusable = false
                        isFocusableInTouchMode = false
                    }
                    addView(
                        pv,
                        android.widget.FrameLayout.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
            onRelease = { (it.getChildAt(0) as? PlayerView)?.player = null },
            update = { container ->
                val view = container.getChildAt(0) as PlayerView
                val desiredPlayer = if (exoInPip) null else player
                if (view.player !== desiredPlayer) view.player = desiredPlayer
                val targetW = if (contentWidthPx > 0) contentWidthPx else android.view.ViewGroup.LayoutParams.MATCH_PARENT
                val targetH = if (contentHeightPx > 0) contentHeightPx else android.view.ViewGroup.LayoutParams.MATCH_PARENT
                val lp = view.layoutParams
                if (lp.width != targetW || lp.height != targetH) {
                    lp.width = targetW
                    lp.height = targetH
                    view.layoutParams = lp
                }
                view.translationY = contentOffsetYPx.toFloat()
                container.clipToOutline = true
                container.outlineProvider = if (cornerRadiusPx > 0.5f) {
                    object : android.view.ViewOutlineProvider() {
                        override fun getOutline(v: View, outline: android.graphics.Outline) {
                            outline.setRoundRect(0, 0, v.width, v.height, cornerRadiusPx)
                        }
                    }
                } else {
                    object : android.view.ViewOutlineProvider() {
                        override fun getOutline(v: View, outline: android.graphics.Outline) {
                            outline.setRect(0, 0, v.width, v.height)
                        }
                    }
                }
                view.visibility = if (exoInPip) View.GONE else View.VISIBLE
                if (exoInPip) view.hideController()
                view.useController = !inPip && !exoInPip
                view.findViewById<ImageButton>(R.id.browser_exo_tracks).setOnClickListener {
                    val now = android.os.SystemClock.uptimeMillis()
                    if (showTracks) {
                        showTracks = false
                    } else if (now - lastTracksDismissAtMs > 300L) {
                        showTracks = true
                    }
                }
                view.findViewById<ImageButton>(R.id.browser_exo_fullscreen).apply {
                    setImageResource(if (fullscreen) com.google.android.exoplayer2.ui.R.drawable.exo_ic_fullscreen_exit
                        else com.google.android.exoplayer2.ui.R.drawable.exo_ic_fullscreen_enter)
                    contentDescription = view.context.getString(if (fullscreen) R.string.video_exit_fullscreen
                        else R.string.video_enter_fullscreen)
                    setOnClickListener { toggleFullscreen() }
                }
                view.findViewById<ImageButton>(R.id.browser_exo_pip).apply {
                    val shape = aspect
                    visibility = if (supportsPip && !inPip && !exoInPip) View.VISIBLE else View.GONE
                    setOnClickListener { enterPip(shape ?: android.util.Rational(16, 9)) }
                }
            }
        )
        if (exoInPip) {
            Box(
                Modifier.fillMaxSize().background(Color.Black).clickable { PipSessionHost.closePip?.invoke() }
            ) {
                Text(
                    "Playing on PiP",
                    Modifier.align(Alignment.Center),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )
                AndroidView(
                    factory = { viewContext ->
                        (LayoutInflater.from(viewContext).inflate(R.layout.browser_video_controls_pip, null, false)
                            as com.google.android.exoplayer2.ui.PlayerControlView).apply {
                            isFocusable = false
                            isFocusableInTouchMode = false
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = { it.player = null },
                    update = { ctrl ->
                        if (ctrl.player !== player) ctrl.player = player
                        ctrl.show()
                        ctrl.findViewById<ImageButton>(R.id.browser_exo_tracks).setOnClickListener {
                            val now = android.os.SystemClock.uptimeMillis()
                            if (showTracks) {
                                showTracks = false
                            } else if (now - lastTracksDismissAtMs > 300L) {
                                showTracks = true
                            }
                        }
                        ctrl.findViewById<ImageButton>(R.id.browser_exo_fullscreen).apply {
                            setImageResource(if (fullscreen) com.google.android.exoplayer2.ui.R.drawable.exo_ic_fullscreen_exit
                                else com.google.android.exoplayer2.ui.R.drawable.exo_ic_fullscreen_enter)
                            contentDescription = ctrl.context.getString(if (fullscreen) R.string.video_exit_fullscreen
                                else R.string.video_enter_fullscreen)
                            setOnClickListener { toggleFullscreen() }
                        }
                        ctrl.findViewById<ImageButton>(R.id.browser_exo_pip).apply {
                            visibility = View.VISIBLE
                            setOnClickListener { PipSessionHost.closePip?.invoke() }
                        }
                    }
                )
            }
        }
        if (!inPip && showTracks) {
            VideoTracksDialog(player, tracks, streamStats) {
                lastTracksDismissAtMs = android.os.SystemClock.uptimeMillis()
                showTracks = false
            }
        }
        if (!inPip && !exoInPip) failure?.let { Text("Playback error ($it)", Modifier.align(Alignment.TopCenter).padding(16.dp), color = Color.White) }
    }
}

private data class PendingHttpAuth(
    val key: String,
    val host: String,
    val message: String,
    val initialUser: String,
    val initialPass: String,
    val onConfirm: (String, String) -> Unit,
    val onDismiss: () -> Unit
)

private var pendingHttpAuth by mutableStateOf<PendingHttpAuth?>(null)

private data class PendingSiteDialog(
    val title: String,
    val message: String,
    val showCancel: Boolean,
    val isTextInput: Boolean = false,
    val initialText: String = "",
    val onConfirm: (String) -> Unit,
    val onDismiss: () -> Unit
)

private fun formatPromptTitle(raw: String?, fallback: String): String {
    val t = raw?.takeIf { it.isNotBlank() } ?: return fallback
    return t
        .replace(Regex("""^(?:This|The)\s+page\s+at\s+""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""https?://""", RegexOption.IGNORE_CASE), "")
        .replace(Regex(""":\s*$"""), "")
}

private var pendingSiteDialog by mutableStateOf<PendingSiteDialog?>(null)

private data class ChoiceOption(
    val id: String,
    val label: String,
    val selected: Boolean,
    val disabled: Boolean,
    val isGroupHeader: Boolean = false,
    val isSeparator: Boolean = false
)

private class PendingChoicePrompt(
    val title: String,
    val multiple: Boolean,
    val options: List<ChoiceOption>,
    val onConfirmSingle: (String) -> Unit,
    val onConfirmMultiple: (Array<String>) -> Unit,
    val onDismiss: () -> Unit
)

private var pendingChoicePrompt by mutableStateOf<PendingChoicePrompt?>(null)
private val experimentCheckScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main.immediate)
private var experimentCheckRunning by mutableStateOf(false)
private var experimentCheckStatus by mutableStateOf<String?>(null)

@Composable
private fun ServerExperimentSettings(active: Set<String>) {
    val context = LocalContext.current.applicationContext
    ListItem(
        headlineContent = { Text("Server Experiments") },
        supportingContent = {
            Column {
                Text("Explore New Functions without updating the app.")
                experimentCheckStatus?.let { Text(it) }
            }
        },
        leadingContent = { Icon(Icons.Default.Science, null) }
    )
    TextButton(
        enabled = !experimentCheckRunning,
        modifier = Modifier.padding(horizontal = 8.dp),
        onClick = {
            experimentCheckRunning = true
            experimentCheckStatus = "Checking for experiments…"
            experimentCheckScope.launch {
                try {
                    val success = withContext(Dispatchers.IO) {
                        runCatching {
                            ServerExperiments.fetch(context) { seconds ->
                                experimentCheckScope.launch {
                                    if (experimentCheckRunning) {
                                        experimentCheckStatus = if (seconds > 0) "Checking for experiments… Waiting ${seconds}s"
                                        else "Checking for experiments…"
                                    }
                                }
                            }
                        }.isSuccess
                    }
                    experimentCheckStatus = if (!success) "Couldn't check for experiments." else
                        if (ServerExperiments.pending(context) == active) "Experiments are up to date."
                        else "Changes are ready for the next launch."
                } finally {
                    experimentCheckRunning = false
                }
            }
        }
    ) { Text("Try to get new Experiments now") }
}

@Composable
private fun DownloadList(downloads: BrowserDownloads, enhanced: Boolean) {
    val context = LocalContext.current
    var renaming by remember { mutableStateOf<BrowserDownload?>(null) }
    var renameInput by remember { mutableStateOf("") }

    if (downloads.entries.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No downloads yet") }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(downloads.entries, key = { it.id }) { download ->
            val subtitle = if (enhanced && download.state == DownloadState.DOWNLOADING) {
                val speed = BrowserDownloads.formatSpeed(download.speedBytesPerSec)
                val eta = BrowserDownloads.formatEta(download.etaSeconds)
                "$speed · $eta"
            } else {
                download.state.label
            }
            Column {
                ListItem(
                    headlineContent = { Text(download.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text(subtitle) },
                    leadingContent = { Icon(Icons.Default.InsertDriveFile, null) },
                    trailingContent = when {
                        download.state == DownloadState.DOWNLOADING -> {
                            {
                                IconButton(onClick = { downloads.cancelAndDelete(download) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Cancel download")
                                }
                            }
                        }
                        enhanced -> {
                            {
                                Row {
                                    IconButton(onClick = {
                                        renaming = download
                                        renameInput = download.name
                                    }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Rename")
                                    }
                                    IconButton(onClick = { downloads.delete(download) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete")
                                    }
                                }
                            }
                        }
                        else -> null
                    },
                    modifier = Modifier.clickable(enabled = download.state == DownloadState.COMPLETE) {
                        downloads.open(context, download)
                    }
                )
                if (enhanced && download.state == DownloadState.DOWNLOADING) {
                    if (download.totalBytes > 0) {
                        val ratio = (download.bytesDownloaded.toFloat() / download.totalBytes.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }

    renaming?.let { target ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename file") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameInput.isNotBlank(),
                    onClick = {
                        downloads.rename(target, renameInput)
                        renaming = null
                    }
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun HistoryList(history: BrowserHistory, onOpen: (String) -> Unit) {
    if (history.entries.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No history yet") }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = history::clear) { Text("Clear history") }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(history.entries, key = { it.id }, contentType = { it.type }) { item ->
                val favicon = if (item.type == HistoryType.SITE) history.iconFor(item.url) else null
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(item.url) }
                        .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when {
                        item.type == HistoryType.SEARCH -> Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(24.dp))
                        favicon != null -> Image(
                            bitmap = favicon,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(24.dp).clip(MaterialTheme.shapes.extraSmall)
                        )
                        else -> Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            item.url,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { history.remove(item.id) }) {
                        Icon(Icons.Default.Close, contentDescription = "Remove")
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerOptionsSettings(context: android.content.Context) {
    var preferredVideoCodec by remember { mutableStateOf(PlaybackPreferences.preferredVideoCodec) }
    var preferredAudioCodec by remember { mutableStateOf(PlaybackPreferences.preferredAudioCodec) }
    var defaultVideoQuality by remember { mutableStateOf(PlaybackPreferences.defaultVideoQuality) }
    var prioritizeQuality by remember { mutableStateOf(PlaybackPreferences.prioritizeQualityOverCodec) }
    var videoDecoderMode by remember { mutableStateOf(PlaybackPreferences.videoDecoderMode) }
    var audioDecoderMode by remember { mutableStateOf(PlaybackPreferences.audioDecoderMode) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        DecoderChoiceSection("Preferred video codec", CodecChoice.entries, preferredVideoCodec, { it.label }) {
            preferredVideoCodec = it
            PlaybackPreferences.saveVideoCodec(context, it)
        }
        DecoderChoiceSection("Preferred audio codec", AudioCodecChoice.entries, preferredAudioCodec, { it.label }) {
            preferredAudioCodec = it
            PlaybackPreferences.saveAudioCodec(context, it)
        }
        DecoderChoiceSection("Default video quality", QualityChoice.entries, defaultVideoQuality, { it.label }) {
            defaultVideoQuality = it
            PlaybackPreferences.saveDefaultQuality(context, it)
        }
        ListItem(
            headlineContent = { Text("Prioritize video quality over preferred codec") },
            supportingContent = {
                Text("Select a higher-quality variant in another codec when the preferred codec only has lower quality")
            },
            trailingContent = {
                Switch(prioritizeQuality, {
                    prioritizeQuality = it
                    PlaybackPreferences.savePrioritizeQuality(context, it)
                })
            }
        )
        DecoderChoiceSection("Video decoder", DecoderMode.entries, videoDecoderMode, { it.label }) {
            videoDecoderMode = it
            PlaybackPreferences.saveVideo(context, it)
        }
        DecoderChoiceSection("Audio decoder", DecoderMode.entries, audioDecoderMode, { it.label }) {
            audioDecoderMode = it
            PlaybackPreferences.saveAudio(context, it)
        }
    }
}

@Composable
private fun CookieSettings(tabs: BrowserTabs) {
    var confirm by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        ListItem(
            headlineContent = { Text("Allow cookies") },
            supportingContent = { Text("Allow websites to save and read cookies.") },
            trailingContent = { Switch(tabs.cookiesAllowed, tabs::updateCookiePolicy) }
        )
        ListItem(
            headlineContent = { Text("Third-party cookies") },
            supportingContent = { Text("Allow cookies from embedded content on websites.") },
            trailingContent = {
                Switch(
                    checked = tabs.cookiesAllowed && tabs.thirdPartyCookiesAllowed,
                    onCheckedChange = tabs::updateThirdPartyCookiePolicy,
                    enabled = tabs.cookiesAllowed
                )
            }
        )
        TextButton(
            onClick = { confirm = true },
            enabled = !clearing,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) { Text("Clear cookies") }
        result?.let { Text(it, Modifier.padding(16.dp)) }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Clear all cookies?") },
            text = { Text("This can sign you out of websites.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    clearing = true
                    result = null
                    tabs.clearCookies { success ->
                        clearing = false
                        result = if (success) "Cookies cleared." else "Couldn't clear cookies."
                    }
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}

private fun copyImageToCacheUri(context: Context, executor: GeckoWebExecutor, url: String): Uri? = runCatching {
    val request = org.mozilla.geckoview.WebRequest.Builder(url).header("User-Agent", BrowserNetwork.agent(false)).build()
    val pending = executor.fetch(request)
    val response = pending.poll(10_000) ?: return@runCatching null
    if (response.statusCode !in 200..299 || response.body == null) {
        response.body?.let { runCatching { it.close() } }
        return@runCatching null
    }
    val bytes = response.body!!.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            if (out.size() + n > 5 * 1024 * 1024) return@use null
            out.write(buf, 0, n)
        }
        out.toByteArray()
    } ?: return@runCatching null
    val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
    val dir = context.cacheDir.resolve("clipboard").apply { mkdirs() }
    val file = dir.resolve("copied_image.png")
    file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.downloads", file)
}.getOrNull()
