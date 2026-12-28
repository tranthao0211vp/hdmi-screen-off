package com.example.hdmiscreenoff

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private val shizukuRequestCode = 1001

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread { checkShizukuState() }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        runOnUiThread { updateStatus("Shizuku đã dừng. Hãy bật lại Shizuku.") }
    }

    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == shizukuRequestCode) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    updateStatus("Shizuku: Đã cấp quyền. Sẵn sàng!")
                } else {
                    updateStatus("Shizuku: Bị từ chối quyền.")
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
        }

        statusText = TextView(this).apply {
            textSize = 16f
            setPadding(0, 0, 0, 32)
        }

        val btnGrant = Button(this).apply {
            text = "1. Cấp quyền Shizuku"
            setOnClickListener { checkAndRequestShizuku() }
        }

        val btnStart = Button(this).apply {
            text = "2. Bật tự động tắt màn hình HDMI"
            setOnClickListener { startMonitorService() }
        }

        val btnStop = Button(this).apply {
            text = "3. Dừng dịch vụ"
            setOnClickListener {
                stopService(Intent(this@MainActivity, HdmiMonitorService::class.java))
                Toast.makeText(this@MainActivity, "Đã dừng dịch vụ", Toast.LENGTH_SHORT).show()
            }
        }

        layout.addView(statusText)
        layout.addView(btnGrant)
        layout.addView(btnStart)
        layout.addView(btnStop)
        setContentView(layout)

        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        checkShizukuState()
    }

    private fun checkShizukuState() {
        when {
            !Shizuku.pingBinder() -> updateStatus("Shizuku chưa kết nối. Đang chờ Shizuku...")
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> updateStatus("Shizuku: Đã sẵn sàng!")
            else -> updateStatus("Shizuku đang chạy nhưng chưa cấp quyền cho app này.")
        }
    }

    private fun checkAndRequestShizuku() {
        if (!Shizuku.pingBinder()) {
            Toast.makeText(this, "Vui lòng bật Shizuku trước!", Toast.LENGTH_LONG).show()
            return
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(shizukuRequestCode)
        } else {
            updateStatus("Shizuku: Đã sẵn sàng!")
            Toast.makeText(this, "Đã có quyền Shizuku!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startMonitorService() {
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Cần cấp quyền Shizuku trước!", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(this, HdmiMonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        Toast.makeText(this, "Đã bật theo dõi HDMI", Toast.LENGTH_SHORT).show()
    }

    private fun updateStatus(msg: String) {
        statusText.text = msg
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionListener)
    }
}
