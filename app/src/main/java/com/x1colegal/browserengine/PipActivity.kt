package com.x1colegal.browserengine

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.MediaItem
import com.google.android.exoplayer2.Player
import com.google.android.exoplayer2.ui.PlayerView
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView

internal object PipSessionHost {
    var session: GeckoSession? = null
    var awaitingClonedSession: Boolean = false
    var onAttachClonedSession: ((GeckoSession) -> Unit)? = null
    var aspect: Rational = Rational(16, 9)
    var playing: Boolean = true
    var exoActive by mutableStateOf(false)
    var exoTabId: Long? = null
    var exoLaunchId: String? = null
    var exoPlayer: ExoPlayer? = null
    var exoDetachedFromMain: Boolean = false
    var exoTrackSelectionParameters: com.google.android.exoplayer2.trackselection.TrackSelectionParameters? = null
    var stopExo: (() -> Unit)? = null
    var onAction: ((Boolean) -> Unit)? = null
    var onClosed: ((Boolean) -> Unit)? = null
    var onWebPipEntered: (() -> Unit)? = null
    var onRequireOverlayPermission: (() -> Unit)? = null
    var keepPlayingForOverlay: Boolean = false
    var onExoClosed: ((Long, Boolean) -> Unit)? = null
    var exoClosedBehindLiveMs: Long = -1L
    var closePip: (() -> Unit)? = null
    var activeActivity: java.lang.ref.WeakReference<PipActivity>? = null
    var inPipMode by mutableStateOf(false)

    fun stopExoForTab(tabId: Long) {
        if (exoTabId != tabId) return
        val stop = stopExo
        if (stop == null) {
            exoTabId = null
            exoLaunchId = null
            exoPlayer = null
            exoDetachedFromMain = false
            exoTrackSelectionParameters = null
        } else {
            stop()
        }
    }
}

class PipActivity : Activity() {
    private var ownsPip = false
    private var player: ExoPlayer? = null
    private var borrowedExo = false
    private var sharedExoListener: Player.Listener? = null
    private var playerView: PlayerView? = null
    private var geckoView: GeckoView? = null
    private var attachedSession: GeckoSession? = null
    private var mediaSession: MediaSession? = null
    private var enteredPip = false
    private var hasEnteredPip = false
    private var returnOnResume = false
    private var isStoppedState = false
    private var sessionPlaying = true
    private var closedByUser = true

    private val pipReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val cmd = intent.getStringExtra("cmd")
            val exo = player
            if (exo != null) {
                when (cmd) {
                    "play" -> exo.play()
                    "pause" -> exo.pause()
                }
            } else {
                when (cmd) {
                    "play" -> {
                        sessionPlaying = true
                        PipSessionHost.onAction?.invoke(true)
                    }
                    "pause" -> {
                        sessionPlaying = false
                        PipSessionHost.onAction?.invoke(false)
                    }
                }
            }
            updateParams()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.BLACK))
        val url = intent.getStringExtra("url")?.takeIf { it.isNotBlank() }
        val hostSession = if (url == null) PipSessionHost.session else null
        val awaitingCloned = url == null && hostSession == null && PipSessionHost.awaitingClonedSession

        val launchId = intent.getStringExtra("exoLaunchId")
        if ((url == null && hostSession == null && !awaitingCloned) ||
            (url != null && (launchId == null || launchId != PipSessionHost.exoLaunchId))
        ) {
            finish()
            return
        }
        ownsPip = true
        PipSessionHost.activeActivity = java.lang.ref.WeakReference(this)
        PipSessionHost.inPipMode = false

        if (url != null) {
            val mime = intent.getStringExtra("mime")?.takeIf { it.isNotBlank() }
            val positionMs = intent.getLongExtra("positionMs", 0L).coerceAtLeast(0L)
            val behindLiveMs = intent.getLongExtra("behindLiveMs", -1L)
            val isLiveIntent = intent.getBooleanExtra("isLive", false)
            val initialPlaying = intent.getBooleanExtra("playing", true)
            val view = PlayerView(this).apply {
                useController = false
                setBackgroundColor(android.graphics.Color.BLACK)
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                setKeepContentOnPlayerReset(false)
            }
            playerView = view
            setContentView(view)

            val sharedExo = PipSessionHost.exoPlayer
            if (sharedExo != null) {
                borrowedExo = true
                val listener = object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        updateParams()
                    }
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        updateParams()
                    }
                }
                sharedExoListener = listener
                sharedExo.addListener(listener)
                player = sharedExo
                view.player = sharedExo
            } else {
                PlaybackPreferences.load(this)
                val renderersFactory = PlaybackPreferences.createRenderersFactory(this)
                val executor = org.mozilla.geckoview.GeckoWebExecutor(BrowserRuntime.get(applicationContext))
                val agent = intent.getStringExtra("userAgent") ?: BrowserNetwork.agent(false)
                val referer = intent.getStringExtra("referer")
                val dataSource = geckoPlaybackDataSource(this, executor, agent, referer)
                val exo = ExoPlayer.Builder(this, renderersFactory)
                    .setSeekBackIncrementMs(10_000)
                    .setSeekForwardIncrementMs(10_000)
                    .setMediaSourceFactory(com.google.android.exoplayer2.source.DefaultMediaSourceFactory(dataSource))
                    .build().apply {
                    trackSelectionParameters = PipSessionHost.exoTrackSelectionParameters
                        ?: trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(com.google.android.exoplayer2.C.TRACK_TYPE_TEXT, true)
                            .build()
                    setMediaItem(
                        MediaItem.Builder()
                            .setUri(url)
                            .apply { if (mime != null) setMimeType(mime) }
                            .build(),
                        positionMs
                    )
                    playWhenReady = initialPlaying
                    var appliedInitialSeek = positionMs <= 0L && behindLiveMs < 0L
                    addListener(object : Player.Listener {
                        override fun onTracksChanged(current: com.google.android.exoplayer2.Tracks) {
                            selectBestTracks(this@apply, current)
                        }
                        override fun onPlayerError(error: com.google.android.exoplayer2.PlaybackException) {
                            if (error.errorCode == com.google.android.exoplayer2.PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                                seekToDefaultPosition()
                                prepare()
                            }
                        }
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (playbackState == Player.STATE_READY && !appliedInitialSeek) {
                                appliedInitialSeek = true
                                if ((isLiveIntent || isCurrentMediaItemLive || isCurrentMediaItemDynamic) && behindLiveMs >= 0L && duration > 0L) {
                                    val targetPos = (duration - behindLiveMs).coerceIn(0L, duration)
                                    if (isCurrentMediaItemSeekable) seekTo(targetPos)
                                } else if (currentPosition < positionMs - 1_500L && isCurrentMediaItemSeekable) {
                                    seekTo(positionMs)
                                }
                            }
                            updateParams()
                        }
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            updateParams()
                        }
                    })
                    prepare()
                }
                player = exo
                view.player = exo
            }
            PipSessionHost.exoActive = true
            PipSessionHost.stopExo = {
                finishAndRemoveTask()
            }
            PipSessionHost.closePip = {
                closedByUser = false
                finishAndRemoveTask()
            }
        } else if (hostSession != null || awaitingCloned) {
            sessionPlaying = PipSessionHost.playing
            val container = android.widget.FrameLayout(this).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
            }
            val gv = GeckoView(this).apply {
                layoutParams = android.widget.FrameLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            container.addView(gv)
            geckoView = gv
            setContentView(container)
            fun attachCloned(cloned: GeckoSession) {
                if (isFinishing || isDestroyed) {
                    if (cloned.isOpen) cloned.close()
                    return
                }
                PipSessionHost.awaitingClonedSession = false
                PipSessionHost.onAttachClonedSession = null
                attachedSession = cloned
                if (!cloned.isOpen) {
                    cloned.open(BrowserRuntime.get(applicationContext))
                }
                gv.setSession(cloned)
                cloned.loadUri("about:blank")
                updateParams()
            }
            if (hostSession != null) {
                attachCloned(hostSession)
            } else {
                PipSessionHost.onAttachClonedSession = { cloned ->
                    runOnUiThread { attachCloned(cloned) }
                }
            }
            PipSessionHost.closePip = {
                closedByUser = false
                finishAndRemoveTask()
            }
        }

        mediaSession = MediaSession(this, "BrowserEnginePip").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    player?.play() ?: run {
                        sessionPlaying = true
                        PipSessionHost.onAction?.invoke(true)
                    }
                    updateParams()
                }
                override fun onPause() {
                    player?.pause() ?: run {
                        sessionPlaying = false
                        PipSessionHost.onAction?.invoke(false)
                    }
                    updateParams()
                }
            })
            isActive = true
        }
        updateMediaSessionState()

        if (Build.VERSION.SDK_INT >= 26) {
            ContextCompat.registerReceiver(
                this,
                pipReceiver,
                IntentFilter("com.x1colegal.browserengine.PIP_ACTIVITY_CONTROL"),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    override fun onStart() {
        super.onStart()
        isStoppedState = false
    }

    private fun bringMainToFront() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        runCatching { startActivity(intent) }
    }

    override fun onResume() {
        super.onResume()
        isStoppedState = false
        if (returnOnResume) {
            returnOnResume = false
            closedByUser = false
            bringMainToFront()
            finishAndRemoveTask()
            return
        }
        if (Build.VERSION.SDK_INT >= 26 && (attachedSession != null || player != null) && !hasEnteredPip) {
            hasEnteredPip = true
            enteredPip = runCatching { enterPictureInPictureMode(buildParams()) }.getOrDefault(false)
            if (!enteredPip) {
                finishAndRemoveTask()
            }
        }
    }

    @RequiresApi(26)
    private fun buildParams(): PictureInPictureParams {
        val exo = player
        val playing = if (exo != null) (exo.isPlaying || exo.playWhenReady) else sessionPlaying
        val cmd = if (playing) "pause" else "play"
        val iconRes = if (playing) R.drawable.ic_pip_pause else R.drawable.ic_pip_play
        val label = if (playing) "Pause" else "Play"
        val pi = PendingIntent.getBroadcast(
            this,
            if (playing) 1 else 2,
            Intent("com.x1colegal.browserengine.PIP_ACTIVITY_CONTROL")
                .setPackage(packageName)
                .putExtra("cmd", cmd),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val action = RemoteAction(Icon.createWithResource(this, iconRes), label, label, pi)
        val size = exo?.videoSize
        val aspect = if (size != null && size.width > 0 && size.height > 0) {
            Rational(size.width, size.height)
        } else {
            PipSessionHost.aspect
        }
        return PictureInPictureParams.Builder()
            .setAspectRatio(aspect)
            .setActions(listOf(action))
            .build()
    }

    private fun updateMediaSessionState() {
        val exo = player
        val playing = if (exo != null) (exo.isPlaying || exo.playWhenReady) else sessionPlaying
        val pos = exo?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val state = PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE)
            .setState(
                if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                pos,
                1f
            )
            .build()
        mediaSession?.setPlaybackState(state)
    }

    private fun updateParams() {
        updateMediaSessionState()
        if (Build.VERSION.SDK_INT >= 26 && isInPictureInPictureMode && !isDestroyed && !isFinishing) {
            runCatching { setPictureInPictureParams(buildParams()) }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration?) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PipSessionHost.inPipMode = isInPictureInPictureMode
        if (isInPictureInPictureMode) {
            if (attachedSession != null && PipSessionHost.session === attachedSession) {
                PipSessionHost.onWebPipEntered?.invoke()
            }
            attachedSession?.setActive(true)
            attachedSession?.setFocused(true)
            updateParams()
        } else if (enteredPip && !isFinishing) {
            if (!isStoppedState) {
                returnOnResume = true
            } else {
                closedByUser = if (player != null) {
                    !(player?.let { it.isPlaying || it.playWhenReady } ?: false)
                } else {
                    !sessionPlaying
                }
                bringMainToFront()
                finishAndRemoveTask()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (Build.VERSION.SDK_INT >= 24 && isInPictureInPictureMode) {
            attachedSession?.setActive(true)
        }
    }

    override fun onStop() {
        isStoppedState = true
        super.onStop()
        if (Build.VERSION.SDK_INT >= 24 && !isInPictureInPictureMode && !isChangingConfigurations && !isFinishing) {
            returnOnResume = false
            closedByUser = true
            finishAndRemoveTask()
        }
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= 26) {
            runCatching { unregisterReceiver(pipReceiver) }
        }
        if (!ownsPip) {
            super.onDestroy()
            return
        }
        val onClosed = PipSessionHost.onClosed
        val onExoClosed = PipSessionHost.onExoClosed
        val wasHostingSession = attachedSession != null && PipSessionHost.session === attachedSession
        val detachedFromMain = PipSessionHost.exoDetachedFromMain
        PipSessionHost.session = null
        PipSessionHost.awaitingClonedSession = false
        PipSessionHost.onAttachClonedSession = null
        PipSessionHost.exoActive = false
        PipSessionHost.exoTabId = null
        PipSessionHost.exoLaunchId = null
        PipSessionHost.exoPlayer = null
        PipSessionHost.exoDetachedFromMain = false
        PipSessionHost.stopExo = null
        PipSessionHost.onAction = null
        PipSessionHost.onClosed = null
        PipSessionHost.onWebPipEntered = null
        PipSessionHost.onExoClosed = null
        PipSessionHost.closePip = null
        PipSessionHost.inPipMode = false
        if (PipSessionHost.activeActivity?.get() === this) {
            PipSessionHost.activeActivity = null
        }
        attachedSession?.let { s ->
            geckoView?.releaseSession()
            if (wasHostingSession) {
                onClosed?.invoke(closedByUser)
            } else if (s.isOpen) {
                s.close()
            }
        }
        attachedSession = null
        geckoView = null
        player?.let { exo ->
            sharedExoListener?.let { exo.removeListener(it) }
            sharedExoListener = null
            val pos = exo.currentPosition.coerceAtLeast(0L)
            val isLive = exo.isCurrentMediaItemLive || exo.isCurrentMediaItemDynamic
            PipSessionHost.exoClosedBehindLiveMs = if (isLive && exo.duration > 0L) {
                (exo.duration - pos).coerceAtLeast(0L)
            } else {
                -1L
            }
            val wasPlaying = if (borrowedExo && closedByUser) false else (exo.isPlaying || exo.playWhenReady)
            onExoClosed?.invoke(pos, wasPlaying)
            PipSessionHost.exoClosedBehindLiveMs = -1L
        }
        playerView?.player = null
        if (!borrowedExo || detachedFromMain) {
            player?.release()
        }
        player = null
        borrowedExo = false
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}
