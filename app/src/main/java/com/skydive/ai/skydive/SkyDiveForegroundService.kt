package com.skydive.ai.skydive

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.skydive.ai.MainActivity
import com.skydive.ai.R
import com.skydive.ai.SkyDiveApp
import com.skydive.ai.core.SkyDiveStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class SkyDiveForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var collectorJob: Job? = null
    private var overlayView: View? = null
    private var overlayLabel: TextView? = null
    private var windowManager: WindowManager? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = (application as SkyDiveApp).container.skyDive
        when (intent?.action) {
            ACTION_STOP -> {
                controller.stopMission()
                removeOverlay()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_EMERGENCY_KILL -> {
                controller.stopMission()
                removeOverlay()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val showOverlay = intent.getBooleanExtra(EXTRA_OVERLAY, true)
                startForeground(NOTIF_ID, buildNotification("SkyDive active", "Preparing mission..."))
                if (showOverlay && Settings.canDrawOverlays(this)) {
                    attachOverlay(controller)
                }
                if (collectorJob == null) {
                    collectorJob = scope.launch {
                        controller.state.collectLatest { st ->
                            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                            nm.notify(NOTIF_ID, buildNotification("SkyDive • Step ${st.stepIndex}/${st.maxSteps}", st.currentBanner))
                            overlayLabel?.text = when (st.status) {
                                SkyDiveStatus.AWAITING_APPROVAL -> "⚠ Tap to approve"
                                SkyDiveStatus.PAUSED -> "⏸ Paused"
                                else -> "◉ ${st.stepIndex}/${st.maxSteps} ${st.currentBanner.take(18)}"
                            }
                            if (st.status == SkyDiveStatus.COMPLETED ||
                                st.status == SkyDiveStatus.FAILED ||
                                st.status == SkyDiveStatus.STOPPED
                            ) {
                                removeOverlay()
                            }
                        }
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        removeOverlay()
        collectorJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "SkyDive Autopilot",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Live status and emergency stop button for active SkyDive missions."
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, SkyDiveForegroundService::class.java).apply { action = ACTION_EMERGENCY_KILL },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_skydive_notif)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "STOP", stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun attachOverlay(controller: SkyDiveController) {
        if (overlayView != null) return
        val dp = { v: Float ->
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()
        }

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12f), dp(8f), dp(10f), dp(8f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24f).toFloat()
                setColor(Color.parseColor("#E60F172A"))
                setStroke(dp(1.2f), Color.parseColor("#FF38BDF8"))
            }
            elevation = dp(10f).toFloat()
        }

        val statusTv = TextView(this).apply {
            text = "◉ SkyDive"
            setTextColor(Color.parseColor("#FFF8FAFC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, 0, dp(10f), 0)
            setOnClickListener {
                val launch = Intent(this@SkyDiveForegroundService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(launch)
            }
        }
        overlayLabel = statusTv

        val stopBtn = TextView(this).apply {
            text = "STOP"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(dp(10f), dp(4f), dp(10f), dp(4f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14f).toFloat()
                setColor(Color.parseColor("#FFE11D48"))
            }
            setOnClickListener {
                controller.stopMission()
                removeOverlay()
            }
        }

        pill.addView(statusTv)
        pill.addView(stopBtn)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(52f)
        }

        // Allow dragging the floating pill anywhere
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        pill.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = ev.rawX
                    touchY = ev.rawY
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initX + (ev.rawX - touchX).toInt()
                    params.y = initY + (ev.rawY - touchY).toInt()
                    runCatching { windowManager?.updateViewLayout(pill, params) }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager?.addView(pill, params)
            overlayView = pill
        }
    }

    private fun removeOverlay() {
        overlayView?.let { v ->
            runCatching { windowManager?.removeView(v) }
        }
        overlayView = null
        overlayLabel = null
    }

    companion object {
        const val CHANNEL_ID = "skydive_autopilot_channel"
        const val NOTIF_ID = 7071
        const val ACTION_START = "com.skydive.ai.START"
        const val ACTION_STOP = "com.skydive.ai.STOP"
        const val ACTION_EMERGENCY_KILL = "com.skydive.ai.KILL"
        const val EXTRA_OVERLAY = "extra_overlay"
    }
}
