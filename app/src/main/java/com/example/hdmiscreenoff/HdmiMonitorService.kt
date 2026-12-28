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
                mainHandler.postDelayed({
                    setPhoneScreen(turnOn = false)
                }, 500)
            }
        }

        override fun onDisplayRemoved(displayId: Int) {
            if (!hasExternalDisplay()) {
                setPhoneScreen(turnOn = true)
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

    private fun checkExistingExternalDisplay() {
        if (hasExternalDisplay()) {
            setPhoneScreen(turnOn = false)
        }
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
        setPhoneScreen(turnOn = true)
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
            .setContentText("Màn hình điện thoại sẽ tự tắt khi kết nối HDMI")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()
    }
}
