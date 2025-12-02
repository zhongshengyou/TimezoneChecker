package com.example.timezonechecker // This line was changed from "com.example.timezonechecker.ui"

import android.Manifest
import android.os.Bundle
import android.os.Environment
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.timezonechecker.R
import com.example.timezonechecker.TimezoneChecker
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.time.ZoneId

class MainActivity : AppCompatActivity() {

    private lateinit var tvResult: TextView
    private lateinit var tvStatus: TextView
    private val REQUEST_WRITE_STORAGE = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // 初始化视图
        tvResult = findViewById(R.id.tv_result)
        tvStatus = findViewById(R.id.tv_status)

        val btnAll = findViewById<Button>(R.id.btn_all_timezones)
        val btnPalestine = findViewById<Button>(R.id.btn_palestine)
        val btnExport = findViewById<Button>(R.id.btn_export)

        // 请求存储权限
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                REQUEST_WRITE_STORAGE)
        }

        // 显示全部时区按钮点击事件
        btnAll.setOnClickListener {
            tvStatus.text = "正在获取所有时区信息..."
            tvResult.text = "请稍候..."

            Thread {
                val startTime = System.currentTimeMillis()
                val result = TimezoneChecker.getAllTimezonesFormatted()
                val timeTaken = System.currentTimeMillis() - startTime
                val zoneCount = ZoneId.getAvailableZoneIds().size

                runOnUiThread {
                    tvResult.text = result
                    tvStatus.text = "完成！耗时: ${timeTaken} ms | 时区总数: ${zoneCount}"
                }
            }.start()
        }

        // 检查巴勒斯坦时区按钮点击事件
        btnPalestine.setOnClickListener {
            val palestineZones = arrayOf(
                "Asia/Hebron",
                "Asia/Gaza",
                "Asia/Jerusalem",
                "Asia/Tel_Aviv",
                "Europe/Istanbul"
            )

            tvStatus.text = "正在检查巴勒斯坦相关时区..."

            Thread {
                val result = TimezoneChecker.getSpecificTimezones(palestineZones)

                runOnUiThread {
                    tvResult.text = result
                    tvStatus.text = "巴勒斯坦时区检查完成"
                }
            }.start()
        }

        // 导出到文件按钮点击事件
        btnExport.setOnClickListener {
            if (tvResult.text.toString().isEmpty()) {
                Toast.makeText(this, "请先获取时区数据", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "需要存储权限", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "timezone_report_$timestamp.txt"
            val exportDir = File(Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOCUMENTS), "TimezoneReports")

            if (!exportDir.exists()) {
                exportDir.mkdirs()
            }

            val exportFile = File(exportDir, fileName)
            val content = tvResult.text.toString()

            val success = TimezoneChecker.exportToFile(content, exportFile)

            if (success) {
                tvStatus.text = "已导出到: ${exportFile.absolutePath}"
                Toast.makeText(this, "导出成功", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "导出失败", Toast.LENGTH_SHORT).show()
            }
        }

        // 显示初始状态
        tvStatus.text = "就绪 | API Level: ${android.os.Build.VERSION.SDK_INT}"
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_WRITE_STORAGE) {
            if (grantResults.isNotEmpty() && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                tvStatus.text = "存储权限已授予"
            }
        }
    }
}
