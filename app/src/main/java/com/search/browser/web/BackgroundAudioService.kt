package com.search.browser.web

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import com.search.browser.MainActivity

/**
 * Lightweight foreground media playback service backed by a native Android MediaSession.
 * Keeps WebView audio (YouTube, YouTube Music, podcasts, web radio) playing across other tabs
 * and with the screen locked, exposing native lock-screen & Bluetooth headset controls.
 */
class BackgroundAudioService : Service() {

    private var mediaSession: MediaSession? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        mediaSession = MediaSession(this, "SearchBackgroundAudio").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    controlListener?.onTogglePlay()
                }

                override fun onPause() {
                    controlListener?.onTogglePlay()
                }

                override fun onFastForward() {
                    controlListener?.onSeek(10)
                }

                override fun onRewind() {
                    controlListener?.onSeek(-10)
                }

                override fun onSkipToNext() {
                    controlListener?.onSeek(10)
                }

                override fun onSkipToPrevious() {
                    controlListener?.onSeek(-10)
                }

                override fun onStop() {
                    controlListener?.onStopAll()
                    stopForegroundCompat()
                    stopSelf()
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> {
                controlListener?.onTogglePlay()
                return START_NOT_STICKY
            }
            ACTION_SEEK_BACK -> {
                controlListener?.onSeek(-10)
                return START_NOT_STICKY
            }
            ACTION_SEEK_FWD -> {
                controlListener?.onSeek(10)
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                controlListener?.onStopAll()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val title = intent?.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: "Playing in Search"
        val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE)?.takeIf { it.isNotBlank() } ?: "Background audio"
        val paused = intent?.getBooleanExtra(EXTRA_PAUSED, false) ?: false

        updateMediaSession(title, subtitle, paused)
        ensureChannel()
        val notification = buildNotification(title, subtitle, paused)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (_: Exception) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        try {
            mediaSession?.isActive = false
            mediaSession?.release()
        } catch (_: Exception) {
        }
        mediaSession = null
        stopForegroundCompat()
        super.onDestroy()
    }

    private fun updateMediaSession(title: String, subtitle: String, paused: Boolean) {
        val session = mediaSession ?: return
        try {
            session.setMetadata(
                MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, subtitle)
                    .build()
            )
            val actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_REWIND or
                PlaybackState.ACTION_FAST_FORWARD or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_SKIP_TO_NEXT or
                PlaybackState.ACTION_STOP
            session.setPlaybackState(
                PlaybackState.Builder()
                    .setActions(actions)
                    .setState(
                        if (paused) PlaybackState.STATE_PAUSED else PlaybackState.STATE_PLAYING,
                        PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                        if (paused) 0f else 1f
                    )
                    .build()
            )
        } catch (_: Exception) {
        }
    }

    private fun stopForegroundCompat() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (_: Exception) {
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Background Audio",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Controls for background audio and YouTube playback"
                    setShowBadge(false)
                    setSound(null, null)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun buildNotification(title: String, subtitle: String, paused: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }

        val backPi = actionPendingIntent(ACTION_SEEK_BACK, 1)
        val playPi = actionPendingIntent(ACTION_PLAY_PAUSE, 2)
        val fwdPi = actionPendingIntent(ACTION_SEEK_FWD, 3)
        val stopPi = actionPendingIntent(ACTION_STOP, 4)

        val style = Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2)
        mediaSession?.sessionToken?.let { style.setMediaSession(it) }

        return builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openIntent)
            .setOngoing(!paused)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_rew, "-10s", backPi).build())
            .addAction(
                Notification.Action.Builder(
                    if (paused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                    if (paused) "Play" else "Pause",
                    playPi
                ).build()
            )
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_ff, "+10s", fwdPi).build())
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPi).build())
            .setStyle(style)
            .build()
    }

    private fun actionPendingIntent(action: String, code: Int): PendingIntent =
        PendingIntent.getService(
            this,
            code,
            Intent(this, BackgroundAudioService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    interface ControlListener {
        fun onTogglePlay()
        fun onSeek(deltaSec: Int)
        fun onStopAll()
    }

    companion object {
        private const val CHANNEL_ID = "search_bg_audio"
        private const val NOTIF_ID = 4207
        private const val ACTION_PLAY_PAUSE = "com.search.browser.BG_PLAY_PAUSE"
        private const val ACTION_SEEK_BACK = "com.search.browser.BG_SEEK_BACK"
        private const val ACTION_SEEK_FWD = "com.search.browser.BG_SEEK_FWD"
        private const val ACTION_STOP = "com.search.browser.BG_STOP"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUBTITLE = "subtitle"
        private const val EXTRA_PAUSED = "paused"

        @Volatile
        var controlListener: ControlListener? = null

        @Volatile
        private var isRunning: Boolean = false

        fun startOrUpdate(context: Context, title: String, subtitle: String, paused: Boolean = false) {
            try {
                val intent = Intent(context, BackgroundAudioService::class.java).apply {
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_SUBTITLE, subtitle)
                    putExtra(EXTRA_PAUSED, paused)
                }
                if (isRunning) {
                    context.startService(intent)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            if (!isRunning) return
            try {
                context.stopService(Intent(context, BackgroundAudioService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
