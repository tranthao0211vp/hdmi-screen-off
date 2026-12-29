package com.example.hdmiscreenoff

import android.annotation.SuppressLint
import android.os.Build
import android.os.IBinder
import android.util.Log
import dalvik.system.PathClassLoader
import kotlin.system.exitProcess

class ScreenControlUserService : IScreenControlService.Stub() {

    companion object {
        private const val TAG = "ScreenControlUserSvc"
        private const val POWER_MODE_OFF = 0
        private const val POWER_MODE_NORMAL = 2
    }

    override fun destroy() {
        exitProcess(0)
    }

    @SuppressLint("PrivateApi")
    override fun setInternalDisplayPower(turnOn: Boolean): Boolean {
        return try {
            val scClass = Class.forName("android.view.SurfaceControl")
            val displayToken = getInternalDisplayToken(scClass)
                ?: throw IllegalStateException("Không lấy được displayToken")

            val setPowerModeMethod = scClass.getMethod(
                "setDisplayPowerMode",
                IBinder::class.java,
                Int::class.javaPrimitiveType
            )

            val mode = if (turnOn) POWER_MODE_NORMAL else POWER_MODE_OFF
            setPowerModeMethod.invoke(null, displayToken, mode)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Lỗi khi thay đổi trạng thái màn hình", e)
            false
        }
    }

    override fun setDisplayConfig(width: Int, height: Int, density: Int): Boolean {
        return try {
            val cmd = if (density > 0) {
                "wm size ${width}x${height} && wm density $density"
            } else {
                "wm size ${width}x${height}"
            }
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", cmd))
            process.waitFor() == 0
        } catch (e: Exception) {
            Log.e(TAG, "Lỗi khi đổi độ phân giải/DPI", e)
            false
        }
    }

    override fun resetDisplayConfig(): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", "wm size reset && wm density reset"))
            process.waitFor() == 0
        } catch (e: Exception) {
            Log.e(TAG, "Lỗi khi khôi phục độ phân giải/DPI", e)
            false
        }
    }

    @SuppressLint("PrivateApi")
    private fun getInternalDisplayToken(scClass: Class<*>): IBinder? {
        // Android 14+ (API 34+) dùng DisplayControl trong services.jar
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                val classLoader = PathClassLoader(
                    "/system/framework/services.jar",
                    ClassLoader.getSystemClassLoader()
                )
                val dcClass = classLoader.loadClass("com.android.server.display.DisplayControl")
                val getIdsMethod = dcClass.getMethod("getPhysicalDisplayIds")
                val ids = getIdsMethod.invoke(null) as? LongArray
                if (ids != null && ids.isNotEmpty()) {
                    val getTokenMethod = dcClass.getMethod(
                        "getPhysicalDisplayToken",
                        Long::class.javaPrimitiveType
                    )
                    return getTokenMethod.invoke(null, ids[0]) as? IBinder
                }
            } catch (e: Exception) {
                Log.e(TAG, "Lỗi lấy token trên Android 14+", e)
            }
        }

        // Android 10 - 13 (API 29 - 33)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val method = scClass.getMethod("getInternalDisplayToken")
            return method.invoke(null) as? IBinder
        }

        // Android 9 (API 28)
        val method = scClass.getMethod("getBuiltInDisplay", Int::class.javaPrimitiveType)
        return method.invoke(null, 0) as? IBinder
    }
}
