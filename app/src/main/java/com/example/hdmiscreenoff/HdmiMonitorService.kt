package com.example.hdmiscreenoff

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Display
import androidx.core.app.NotificationCompat
import rikka.shizuku.Shizuku

class HdmiMonitorService : Service() {

    private lateinit var displayManager: DisplayManager
    private var screenControlService: IScreenControlService? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(packageName, ScreenControlUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("screen_control")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) {
                screenControlService = IScreenControlService.Stub.asInterface(binder)
                checkExistingExternalDisplay()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            screenControlService = null
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) {
                applyHdmiMode()
            }
        }

        override fun onDisplayRemoved(displayId: Int) {
            if (!hasExternalDisplay()) {
                restoreNormalMode()
            }
        }

        override fun onDisplayChanged(displayId: Int) {}
    }

    override fun onCreate() {
        super.onCreate()
        startForeground(101, createNotification())

        displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        displayManager.registerDisplayListener(displayListener, mainHandler)

        if (Shizuku.pingBinder()) {
            Shizuku.bindUserService(userServiceArgs, userServiceConnection)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Nếu người dùng đổi chế độ phân giải khi đang cắm cáp HDMI, bấm nút 2 sẽ áp dụng ngay
        if (screenControlService != null && hasExternalDisplay()) {
            applyHdmiMode()
        }
        return START_STICKY
    }

    private fun checkExistingExternalDisplay() {
        if (hasExternalDisplay()) {
            applyHdmiMode()
        }
    }

    private fun getTargetResolution(): Triple<Int, Int, Int> {
        val prefs = getSharedPreferences("hdmi_prefs", Context.MODE_PRIVATE)
        return when (prefs.getString("res_mode", "AUTO")) {
            "1080P" -> Triple(1080, 1920, 320)
            "2K" -> Triple(1440, 2560, 420)
            "4K" -> Triple(2160, 3840, 640)
            else -> {
                // Chế độ AUTO: đọc độ phân giải vật lý của TV/màn hình ngoài
                val extDisplay = displayManager.displays.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
                val mode = extDisplay?.mode
                val pw = mode?.physicalWidth ?: 1920
                val ph = mode?.physicalHeight ?: 1080

                // wm size trên điện thoại luôn nhận dạng (cạnh ngắn x cạnh dài)
                val w = minOf(pw, ph)
                val h = maxOf(pw, ph)
                val dpi = ((w * 320) / 1080).coerceIn(240, 640)
                Triple(w, h, dpi)
            }
        }
    }

    private fun applyHdmiMode() {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            val (w, h, dpi) = getTargetResolution()
            try {
                screenControlService?.setDisplayConfig(w, h, dpi)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            mainHandler.postDelayed({
                setPhoneScreen(turnOn = false)
            }, 600)
        }, 500)
    }

    private fun restoreNormalMode() {
        mainHandler.removeCallbacksAndMessages(null)
        try {
            screenControlService?.resetDisplayConfig()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        setPhoneScreen(turnOn = true)
    }

    private fun hasExternalDisplay(): Boolean {
        return displayManager.displays.any { it.displayId != Display.DEFAULT_DISPLAY }
    }

    private fun setPhoneScreen(turnOn: Boolean) {
        try {
            screenControlService?.setInternalDisplayPower(turnOn)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        restoreNormalMode()
        displayManager.unregisterDisplayListener(displayListener)
        try {
            Shizuku.unbindUserService(userServiceArgs, userServiceConnection, true)
        } catch (_: Exception) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotification(): Notification {
        val channelId = "hdmi_monitor_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "HDMI Screen Monitor",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("HDMI Screen Off đang chạy")
            .setContentText("Tự động đồng bộ độ phân giải và tắt màn hình khi cắm HDMI")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()
    }
}
