package com.example.hdmiscreenoff

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    private lateinit var statusTitle: TextView
    private lateinit var statusDesc: TextView
    private lateinit var btnGrant: MaterialButton
    private val shizukuRequestCode = 1001
    private val notifRequestCode = 1002

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread { checkShizukuState() }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        runOnUiThread { checkShizukuState() }
    }

    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == shizukuRequestCode) {
                runOnUiThread { checkShizukuState() }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermissionIfNeeded()

        val prefs = getSharedPreferences("hdmi_prefs", Context.MODE_PRIVATE)
        val savedMode = prefs.getString("res_mode", "AUTO")

        val scrollView = ScrollView(this).apply {
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(40), dp(20), dp(28))
        }

        // --- Header ---
        val appTitle = TextView(this).apply {
            text = "HDMI Screen Off"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
        }
        val appSubtitle = TextView(this).apply {
            text = "Tự động tắt màn hình điện thoại & tối ưu độ phân giải khi xuất HDMI"
            textSize = 14f
            alpha = 0.7f
            setPadding(0, dp(4), 0, dp(20))
        }
        root.addView(appTitle)
        root.addView(appSubtitle)

        // --- Card 1: Trạng thái Shizuku ---
        val statusCard = createCard()
        val statusLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }

        statusTitle = TextView(this).apply {
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
        }
        statusDesc = TextView(this).apply {
            textSize = 13f
            alpha = 0.8f
            setPadding(0, dp(4), 0, dp(12))
        }
        btnGrant = MaterialButton(this).apply {
            text = "Cấp quyền Shizuku"
            cornerRadius = dp(12)
            setOnClickListener { checkAndRequestShizuku() }
        }

        statusLayout.addView(statusTitle)
        statusLayout.addView(statusDesc)
        statusLayout.addView(btnGrant)
        statusCard.addView(statusLayout)
        root.addView(statusCard)

        // --- Card 2: Cấu hình độ phân giải ---
        val resCard = createCard()
        val resLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(12))
        }

        val resTitle = TextView(this).apply {
            text = "Độ phân giải xuất HDMI"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(8))
        }

        val radioGroup = RadioGroup(this)
        val options = listOf(
            "AUTO" to "Tự động đồng bộ theo TV / Màn hình",
            "1080P" to "Full HD 16:9 (1080x1920) — Mượt, mát máy",
            "2K" to "2K QHD 16:9 (1440x2560) — Cân bằng",
            "4K" to "4K UHD 16:9 (2160x3840) — Nét tối đa"
        )

        options.forEach { (key, title) ->
            val rb = RadioButton(this).apply {
                text = title
                tag = key
                textSize = 14f
                isChecked = (key == savedMode)
                setPadding(dp(6), dp(10), dp(6), dp(10))
            }
            radioGroup.addView(rb)
        }

        radioGroup.setOnCheckedChangeListener { group, checkedId ->
            val selected = group.findViewById<RadioButton>(checkedId)
            val modeKey = selected?.tag as? String ?: "AUTO"
            prefs.edit().putString("res_mode", modeKey).apply()
            Toast.makeText(this, "Đã lưu: ${selected?.text}", Toast.LENGTH_SHORT).show()
        }

        resLayout.addView(resTitle)
        resLayout.addView(radioGroup)
        resCard.addView(resLayout)
        root.addView(resCard)

        // --- Nút điều khiển chính ---
        val btnStart = MaterialButton(this).apply {
            text = "Bật / Áp dụng chế độ HDMI"
            cornerRadius = dp(14)
            setPadding(0, dp(14), 0, dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(8), 0, dp(10)) }
            setOnClickListener { startMonitorService() }
        }

        val btnStop = MaterialButton(
            this,
            null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle
        ).apply {
            text = "Dừng dịch vụ & Khôi phục màn hình gốc"
            cornerRadius = dp(14)
            setPadding(0, dp(12), 0, dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                stopService(Intent(this@MainActivity, HdmiMonitorService::class.java))
                Toast.makeText(this@MainActivity, "Đã dừng và khôi phục màn hình gốc", Toast.LENGTH_SHORT).show()
            }
        }

        root.addView(btnStart)
        root.addView(btnStop)

        scrollView.addView(root)
        setContentView(scrollView)

        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        checkShizukuState()
    }

    private fun createCard(): MaterialCardView {
        return MaterialCardView(this).apply {
            radius = dp(16).toFloat()
            cardElevation = dp(2).toFloat()
            strokeWidth = dp(1)
            strokeColor = Color.parseColor("#22888888")
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(16)) }
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    notifRequestCode
                )
            }
        }
    }

    private fun checkShizukuState() {
        when {
            !Shizuku.pingBinder() -> {
                statusTitle.text = "● Shizuku chưa chạy"
                statusTitle.setTextColor(Color.parseColor("#D32F2F"))
                statusDesc.text = "Hãy mở ứng dụng Shizuku và kích hoạt qua Gỡ lỗi không dây hoặc ADB."
                btnGrant.visibility = View.VISIBLE
            }
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> {
                statusTitle.text = "● Shizuku đã sẵn sàng"
                statusTitle.setTextColor(Color.parseColor("#2E7D32"))
                statusDesc.text = "Ứng dụng đã được cấp quyền điều khiển màn hình."
                btnGrant.visibility = View.GONE
            }
            else -> {
                statusTitle.text = "● Chưa cấp quyền Shizuku"
                statusTitle.setTextColor(Color.parseColor("#ED6C02"))
                statusDesc.text = "Shizuku đang chạy. Bấm nút bên dưới để cấp quyền cho ứng dụng."
                btnGrant.visibility = View.VISIBLE
            }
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
            checkShizukuState()
        }
    }

    private fun startMonitorService() {
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Cần bật và cấp quyền Shizuku trước!", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(this, HdmiMonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        Toast.makeText(this, "Đã bật chế độ theo dõi HDMI", Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionListener)
    }
}
