package com.temurbek.pockettouchlock.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.TileService
import android.view.GestureDetector
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.temurbek.pockettouchlock.R
import com.temurbek.pockettouchlock.data.OverlayStateHolder
import com.temurbek.pockettouchlock.data.PreferencesManager
import com.temurbek.pockettouchlock.data.UnlockMode
import com.temurbek.pockettouchlock.ui.MainActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class BlackScreenService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: PreferencesManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var overlayView: View? = null
    private var hudContainer: LinearLayout? = null
    private var tvClock: TextView? = null
    private var tvUnlockHint: TextView? = null

    private var audioManager: AudioManager? = null
    private var audioModeListener: AudioManager.OnModeChangedListener? = null

    private val hideHudRunnable = Runnable {
        hudContainer?.animate()
            ?.alpha(0f)
            ?.setDuration(250L)
            ?.withEndAction { hudContainer?.visibility = View.GONE }
            ?.start()
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs = PreferencesManager(this)
        createNotificationChannel()
        OverlayStateHolder.setServiceRunning(true)
        registerCallDetectionIfSupported()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification(OverlayStateHolder.isOverlayVisible.value))

        when (intent?.action) {
            ACTION_SHOW_OVERLAY -> showOverlay()
            ACTION_HIDE_OVERLAY -> hideOverlay()
            ACTION_TOGGLE_OVERLAY -> {
                if (OverlayStateHolder.isOverlayVisible.value) {
                    hideOverlay()
                } else {
                    showOverlay()
                }
            }
            ACTION_STOP_SERVICE -> {
                hideOverlay()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> showOverlay()
        }

        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (overlayView != null) {
            val params = createOverlayLayoutParams()
            runCatching { windowManager.updateViewLayout(overlayView, params) }
        }
    }

    override fun onDestroy() {
        unregisterCallDetection()
        hideOverlay()
        OverlayStateHolder.setServiceRunning(false)
        requestTileUpdate()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showOverlay() {
        if (overlayView != null) return

        val view = LayoutInflater.from(this).inflate(R.layout.overlay_black_screen, null)
        hudContainer = view.findViewById(R.id.hudContainer)
        tvClock = view.findViewById(R.id.tvClock)
        tvUnlockHint = view.findViewById(R.id.tvUnlockHint)

        val gestureDetector = GestureDetector(
            this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = true

                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    showTemporaryHud()
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    if (prefs.unlockMode == UnlockMode.DOUBLE_TAP) {
                        hideOverlay()
                        return true
                    }
                    return false
                }

                override fun onLongPress(e: MotionEvent) {
                    if (prefs.unlockMode == UnlockMode.LONG_PRESS) {
                        hideOverlay()
                    }
                }
            }
        )

        view.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            true // Barcha teginishlarni ushlab qoladi — pastdagi ilovaga o'tmaydi
        }

        val params = createOverlayLayoutParams()
        runCatching {
            windowManager.addView(view, params)
            overlayView = view
            OverlayStateHolder.setOverlayVisible(true)
            updateNotification(isLocked = true)
            requestTileUpdate()
        }.onFailure {
            overlayView = null
            OverlayStateHolder.setOverlayVisible(false)
        }
    }

    private fun hideOverlay() {
        mainHandler.removeCallbacks(hideHudRunnable)
        overlayView?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        overlayView = null
        hudContainer = null
        tvClock = null
        tvUnlockHint = null
        OverlayStateHolder.setOverlayVisible(false)
        updateNotification(isLocked = false)
        requestTileUpdate()
    }

    /**
     * Muhim: FLAG_NOT_FOCUSABLE va tizim panellari (status bar + navigation bar)
     * chegara chekinishlari (fitInsetsTypes) saqlanadi, shuning uchun yuqori
     * bildirishnoma pardasi va pastki navigatsiya tugmalari ishlab turadi.
     */
    private fun createOverlayLayoutParams(): WindowManager.LayoutParams {
        var layoutFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH

        if (prefs.keepScreenOn) {
            layoutFlags = layoutFlags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            layoutFlags,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            screenBrightness = if (prefs.dimBrightness) {
                0.01f
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Status bar va navigatsiya panelini qoplamasdan ochiq qoldiradi
            params.fitInsetsTypes = WindowInsets.Type.systemBars()
        }

        return params
    }

    /**
     * Ekranga tekkanda 2.5 soniyaga xira soat va qulfdan chiqarish yo'riqnomasini ko'rsatadi.
     * AMOLED ekran yonib qolmasligi (burn-in) uchun har safar vertikal joylashuv biroz siljiydi.
     */
    private fun showTemporaryHud() {
        val container = hudContainer ?: return
        mainHandler.removeCallbacks(hideHudRunnable)

        if (prefs.showClockOnTouch) {
            val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
            tvClock?.text = timeFormat.format(Date())
            tvClock?.visibility = View.VISIBLE
        } else {
            tvClock?.visibility = View.GONE
        }

        tvUnlockHint?.text = when (prefs.unlockMode) {
            UnlockMode.DOUBLE_TAP -> getString(R.string.overlay_hint_double_tap)
            UnlockMode.LONG_PRESS -> getString(R.string.overlay_hint_long_press)
        }

        // Burn-in himoyasi uchun kichik tasodifiy siljish (-60px .. +60px)
        container.translationY = Random.nextInt(-60, 61).toFloat()
        container.alpha = 0f
        container.visibility = View.VISIBLE
        container.animate()
            .alpha(0.65f)
            .setDuration(180L)
            .start()

        mainHandler.postDelayed(hideHudRunnable, HUD_AUTO_HIDE_MS)
    }

    private fun registerCallDetectionIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val listener = AudioManager.OnModeChangedListener { mode ->
                if (prefs.autoUnlockOnCall &&
                    (mode == AudioManager.MODE_RINGTONE || mode == AudioManager.MODE_IN_CALL)
                ) {
                    mainHandler.post { hideOverlay() }
                }
            }
            manager.addOnModeChangedListener(ContextCompat.getMainExecutor(this), listener)
            audioManager = manager
            audioModeListener = listener
        }
    }

    private fun unregisterCallDetection() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val listener = audioModeListener
            if (listener != null) {
                audioManager?.removeOnModeChangedListener(listener)
            }
        }
        audioModeListener = null
        audioManager = null
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(isLocked: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleActionIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BlackScreenService::class.java).apply {
                action = ACTION_TOGGLE_OVERLAY
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, BlackScreenService::class.java).apply {
                action = ACTION_STOP_SERVICE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleLabel = if (isLocked) {
            getString(R.string.action_unlock_screen)
        } else {
            getString(R.string.action_lock_screen)
        }

        val contentText = if (isLocked) {
            getString(R.string.notification_text_locked)
        } else {
            getString(R.string.notification_text_ready)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_black_screen_tile)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(0, toggleLabel, toggleActionIntent)
            .addAction(0, getString(R.string.action_stop_service), stopIntent)
            .build()
    }

    private fun updateNotification(isLocked: Boolean) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(isLocked))
    }

    private fun requestTileUpdate() {
        runCatching {
            TileService.requestListeningState(
                this,
                ComponentName(this, BlackScreenTileService::class.java)
            )
        }
    }

    companion object {
        const val ACTION_SHOW_OVERLAY = "com.temurbek.pockettouchlock.ACTION_SHOW_OVERLAY"
        const val ACTION_HIDE_OVERLAY = "com.temurbek.pockettouchlock.ACTION_HIDE_OVERLAY"
        const val ACTION_TOGGLE_OVERLAY = "com.temurbek.pockettouchlock.ACTION_TOGGLE_OVERLAY"
        const val ACTION_STOP_SERVICE = "com.temurbek.pockettouchlock.ACTION_STOP_SERVICE"

        private const val CHANNEL_ID = "pocket_touch_lock_channel"
        private const val NOTIFICATION_ID = 1001
        private const val HUD_AUTO_HIDE_MS = 2500L

        fun startWithAction(context: Context, action: String) {
            val intent = Intent(context, BlackScreenService::class.java).apply {
                this.action = action
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
