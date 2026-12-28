package com.example.hdmiscreenoff

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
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

        val prefs = getSharedPreferences("hdmi_prefs", Context.MODE_PRIVATE)
        val savedMode = prefs.getString("res_mode", "AUTO")

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }

        statusText = TextView(this).apply {
            textSize = 16f
            setPadding(0, 0, 0, 24)
        }

        val labelRes = TextView(this).apply {
            text = "Chọn độ phân giải khi xuất HDMI:"
            textSize = 15f
            setPadding(0, 8, 0, 12)
        }

        val radioGroup = RadioGroup(this)
        val options = listOf(
            "AUTO" to "Tự động theo độ phân giải TV / Màn hình",
            "1080P" to "Full HD 16:9 (1080x1920) - Mượt, mát máy",
            "2K" to "2K QHD 16:9 (1440x2560) - Cân bằng",
            "4K" to "4K UHD 16:9 (2160x3840) - Nét tối đa"
        )

        options.forEach { (key, title) ->
            val rb = RadioButton(this).apply {
                text = title
                tag = key
                isChecked = (key == savedMode)
                setPadding(8, 12, 8, 12)
            }
            radioGroup.addView(rb)
        }

        radioGroup.setOnCheckedChangeListener { group, checkedId ->
            val selected = group.findViewById<RadioButton>(checkedId)
            val modeKey = selected?.tag as? String ?: "AUTO"
            prefs.edit().putString("res_mode", modeKey).apply()
            Toast.makeText(this, "Đã chọn: ${selected?.text}", Toast.LENGTH_SHORT).show()
        }

        val btnGrant = Button(this).apply {
            text = "1. Cấp quyền Shizuku"
            setOnClickListener { checkAndRequestShizuku() }
        }

        val btnStart = Button(this).apply {
            text = "2. Bật / Áp dụng cấu hình HDMI"
            setOnClickListener { startMonitorService() }
        }

        val btnStop = Button(this).apply {
            text = "3. Dừng dịch vụ & Khôi phục gốc"
            setOnClickListener {
                stopService(Intent(this@MainActivity, HdmiMonitorService::class.java))
                Toast.makeText(this@MainActivity, "Đã dừng và khôi phục 21:9", Toast.LENGTH_SHORT).show()
            }
        }

        layout.addView(statusText)
        layout.addView(labelRes)
        layout.addView(radioGroup)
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
        Toast.makeText(this, "Đã bật / cập nhật cấu hình HDMI", Toast.LENGTH_SHORT).show()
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
