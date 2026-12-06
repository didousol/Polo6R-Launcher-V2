package com.polo6r.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent

data class NowPlayingState(
    val packageName: String?,
    val title: String,
    val artist: String,
    val album: String,
    val isPlaying: Boolean,
    val isVideoSession: Boolean,
    val artwork: Bitmap?,
    val durationMs: Long,
    val positionMs: Long,
    val lastUpdateElapsedMs: Long,
    val playbackSpeed: Float,
    val volumePercent: Int,
    val hasSessionAccess: Boolean,
    val hasActiveController: Boolean
) {
    fun estimatedPositionMs(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Long {
        if (durationMs <= 0L) return 0L
        if (!isPlaying || lastUpdateElapsedMs <= 0L) {
            return positionMs.coerceIn(0L, durationMs)
        }
        val delta = ((nowElapsedMs - lastUpdateElapsedMs).coerceAtLeast(0L) * playbackSpeed).toLong()
        return (positionMs + delta).coerceIn(0L, durationMs)
    }

    companion object {
        fun formatTime(ms: Long): String {
            val totalSec = (ms / 1000L).coerceAtLeast(0L)
            val mins = totalSec / 60L
            val secs = totalSec % 60L
            return "%d:%02d".format(mins, secs)
        }
    }
}

class MediaControlHelper(private val context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mediaSessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
    private val listenerComponent = ComponentName(context, MediaNotificationListener::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var lastKnownPackage: String? = null
    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private var observedController: MediaController? = null
    private var controllerCallback: MediaController.Callback? = null
    private var onSessionUpdateCallback: (() -> Unit)? = null

    private val videoPackages = setOf(
        "com.google.android.youtube",
        "com.teamsmart.videomanager.tv",
        "com.liskovsoft.smarttubetv",
        "com.liskovsoft.smarttubetv.beta",
        "app.revanced.android.youtube",
        "org.schabi.newpipe",
        "org.videolan.vlc",
        "com.mxtech.videoplayer.ad",
        "com.mxtech.videoplayer.pro",
        "com.plexapp.android",
        "org.xbmc.kodi",
        "com.netflix.mediaclient"
    )

    fun hasNotificationListenerAccess(): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return flat.contains(listenerComponent.flattenToString()) ||
            flat.contains("${context.packageName}/${MediaNotificationListener::class.java.name}")
    }

    fun startObserving(onChanged: () -> Unit) {
        onSessionUpdateCallback = onChanged
        if (!hasNotificationListenerAccess() || mediaSessionManager == null) return
        if (sessionsListener != null) return

        val listener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            attachControllerCallback(selectBestController(controllers.orEmpty()))
            mainHandler.post { onSessionUpdateCallback?.invoke() }
        }
        sessionsListener = listener
        try {
            mediaSessionManager.addOnActiveSessionsChangedListener(listener, listenerComponent, mainHandler)
            val initial = mediaSessionManager.getActiveSessions(listenerComponent)
            attachControllerCallback(selectBestController(initial))
        } catch (_: SecurityException) {
            sessionsListener = null
        } catch (_: Exception) {
            sessionsListener = null
        }
    }

    fun stopObserving() {
        onSessionUpdateCallback = null
        detachControllerCallback()
        sessionsListener?.let { listener ->
            try {
                mediaSessionManager?.removeOnActiveSessionsChangedListener(listener)
            } catch (_: Exception) {
            }
        }
        sessionsListener = null
    }

    private fun attachControllerCallback(controller: MediaController?) {
        if (observedController?.sessionToken == controller?.sessionToken) return
        detachControllerCallback()
        if (controller == null) return
        val cb = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                mainHandler.post { onSessionUpdateCallback?.invoke() }
            }

            override fun onMetadataChanged(metadata: MediaMetadata?) {
                mainHandler.post { onSessionUpdateCallback?.invoke() }
            }

            override fun onSessionDestroyed() {
                detachControllerCallback()
                mainHandler.post { onSessionUpdateCallback?.invoke() }
            }
        }
        observedController = controller
        controllerCallback = cb
        try {
            controller.registerCallback(cb, mainHandler)
        } catch (_: Exception) {
        }
    }

    private fun detachControllerCallback() {
        val c = observedController
        val cb = controllerCallback
        if (c != null && cb != null) {
            try {
                c.unregisterCallback(cb)
            } catch (_: Exception) {
            }
        }
        observedController = null
        controllerCallback = null
    }

    fun getNowPlaying(lang: AppLanguage = AppLanguage.FR): NowPlayingState {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val volPct = ((curVol * 100f) / maxVol).toInt().coerceIn(0, 100)

        val hasAccess = hasNotificationListenerAccess()
        if (hasAccess && mediaSessionManager != null) {
            try {
                val controllers = mediaSessionManager.getActiveSessions(listenerComponent)
                val active = selectBestController(controllers)
                if (active != null) {
                    attachControllerCallback(active)
                    val pkg = active.packageName
                    lastKnownPackage = pkg
                    val meta = active.metadata
                    val pb = active.playbackState

                    val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
                        ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                        ?: when (lang) {
                            AppLanguage.EN -> "Now Playing"
                            AppLanguage.AR -> "قيد التشغيل"
                            AppLanguage.DE -> "Läuft gerade"
                            AppLanguage.FR -> "Lecture en cours"
                        }
                    val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                        ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                        ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
                        ?: ""
                    val album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
                    val rawArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                        ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                        ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
                    val art = rawArt?.let { downscaleArt(it) }

                    val duration = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
                    val pos = (pb?.position ?: 0L).coerceAtLeast(0L)
                    val lastUpdate = pb?.lastPositionUpdateTime ?: 0L
                    val speed = (pb?.playbackSpeed ?: 1f).let { if (it <= 0f) 1f else it }
                    val playing = pb?.state == PlaybackState.STATE_PLAYING ||
                        pb?.state == PlaybackState.STATE_BUFFERING

                    val isMusicApp = pkg.contains("music", ignoreCase = true) ||
                        pkg.contains("spotify", ignoreCase = true) ||
                        pkg.contains("audio", ignoreCase = true)
                    val isVideo = !isMusicApp && (
                        videoPackages.contains(pkg) ||
                            pkg.contains("video", ignoreCase = true) ||
                            pkg.contains("smarttube", ignoreCase = true) ||
                            pkg.contains("vlc", ignoreCase = true) ||
                            pkg.contains("mxtech", ignoreCase = true)
                        )

                    return NowPlayingState(
                        packageName = pkg,
                        title = title,
                        artist = artist,
                        album = album,
                        isPlaying = playing,
                        isVideoSession = isVideo,
                        artwork = art,
                        durationMs = duration,
                        positionMs = pos,
                        lastUpdateElapsedMs = lastUpdate,
                        playbackSpeed = speed,
                        volumePercent = volPct,
                        hasSessionAccess = true,
                        hasActiveController = true
                    )
                }
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }

        val audioActive = audioManager.isMusicActive
        val fallbackTitle = when (lang) {
            AppLanguage.EN -> if (audioActive) "Audio playing" else AppStrings.readyToPlay(lang)
            AppLanguage.AR -> if (audioActive) "جاري التشغيل" else AppStrings.readyToPlay(lang)
            AppLanguage.DE -> if (audioActive) "Wiedergabe aktiv" else AppStrings.readyToPlay(lang)
            AppLanguage.FR -> if (audioActive) "Audio en lecture" else AppStrings.readyToPlay(lang)
        }
        val fallbackSub = if (hasAccess) "" else AppStrings.tapToSyncMedia(lang)

        return NowPlayingState(
            packageName = lastKnownPackage,
            title = fallbackTitle,
            artist = fallbackSub,
            album = "",
            isPlaying = audioActive,
            isVideoSession = false,
            artwork = null,
            durationMs = 0L,
            positionMs = 0L,
            lastUpdateElapsedMs = 0L,
            playbackSpeed = 1f,
            volumePercent = volPct,
            hasSessionAccess = hasAccess,
            hasActiveController = false
        )
    }

    private fun downscaleArt(src: Bitmap): Bitmap {
        return try {
            if (src.width <= 260 && src.height <= 260) return src
            val ratio = src.width.toFloat() / src.height.coerceAtLeast(1)
            val targetW = if (ratio >= 1f) 240 else (240f * ratio).toInt().coerceAtLeast(120)
            val targetH = if (ratio >= 1f) (240f / ratio).toInt().coerceAtLeast(120) else 240
            Bitmap.createScaledBitmap(src, targetW, targetH, true)
        } catch (_: Throwable) {
            src
        }
    }

    private fun selectBestController(controllers: List<MediaController>): MediaController? {
        val valid = controllers.filter { it.packageName != context.packageName }
        if (valid.isEmpty()) return null
        return valid.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: valid.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_BUFFERING
        } ?: valid.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PAUSED
        } ?: valid.firstOrNull {
            it.metadata != null
        } ?: valid.firstOrNull()
    }

    private fun activeControllerOrNull(): MediaController? {
        if (!hasNotificationListenerAccess() || mediaSessionManager == null) return null
        return try {
            selectBestController(mediaSessionManager.getActiveSessions(listenerComponent))
        } catch (_: Exception) {
            null
        }
    }

    fun playPause() {
        val controller = activeControllerOrNull()
        if (controller != null) {
            val state = controller.playbackState?.state
            try {
                if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                    controller.transportControls.pause()
                } else {
                    controller.transportControls.play()
                }
                return
            } catch (_: Exception) {
            }
        }
        val wasPlaying = audioManager.isMusicActive
        sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        if (!wasPlaying) {
            mainHandler.postDelayed({
                if (!audioManager.isMusicActive) {
                    sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
                }
            }, 140L)
        }
    }

    fun nextTrack() {
        val controller = activeControllerOrNull()
        if (controller != null) {
            try {
                controller.transportControls.skipToNext()
                return
            } catch (_: Exception) {
            }
        }
        sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    fun previousTrack() {
        val controller = activeControllerOrNull()
        if (controller != null) {
            try {
                controller.transportControls.skipToPrevious()
                return
            } catch (_: Exception) {
            }
        }
        sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    fun seekTo(positionMs: Long) {
        val controller = activeControllerOrNull() ?: return
        try {
            controller.transportControls.seekTo(positionMs.coerceAtLeast(0L))
        } catch (_: Exception) {
        }
    }

    fun volumeUp() {
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_RAISE,
            AudioManager.FLAG_SHOW_UI
        )
    }

    fun volumeDown() {
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_LOWER,
            AudioManager.FLAG_SHOW_UI
        )
    }

    fun openActiveMusicApp() {
        val pkg = activeControllerOrNull()?.packageName ?: lastKnownPackage
        if (!pkg.isNullOrEmpty()) {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return
            }
        }
        val musicIntent = Intent.makeMainSelectorActivity(
            Intent.ACTION_MAIN,
            Intent.CATEGORY_APP_MUSIC
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(musicIntent)
    }

    private fun sendMediaKey(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        audioManager.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }
}
