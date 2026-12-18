package com.example.patrolphoto

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.exifinterface.media.ExifInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private lateinit var status: TextView
    private val prefs by lazy { getSharedPreferences("patrol_photo", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 36)
        }
        status = TextView(this).apply {
            textSize = 16f
            text = "巡逻照片助手 V1.0\n\n此版本用于整理真实拍摄的照片、读取拍摄时间和设置提醒。"
        }
        val choose = Button(this).apply {
            text = "导入巡逻照片（复制记录，不移动原图）"
            setOnClickListener { openPhotoPicker() }
        }
        val reminders = Button(this).apply {
            text = "设置每日 00:30、02:30 提醒"
            setOnClickListener {
                scheduleReminder(0, 30, 1)
                scheduleReminder(2, 30, 2)
                status.text = "已设置每日 00:30 和 02:30 本地提醒。\n提醒用于核对实际巡逻记录。"
            }
        }
        val show = Button(this).apply {
            text = "查看最近导入记录"
            setOnClickListener { showLatest() }
        }
        layout.addView(status)
        layout.addView(choose)
        layout.addView(reminders)
        layout.addView(show)
        setContentView(layout)
    }

    private fun openPhotoPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        startActivityForResult(intent, 100)
    }

    @Deprecated("Legacy callback retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 100 || resultCode != RESULT_OK || data == null) return
        val uris = mutableListOf<Uri>()
        data.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
        } ?: data.data?.let { uris.add(it) }

        val rows = uris.mapNotNull { uri ->
            runCatching {
                contentResolver.openInputStream(uri)?.use { input ->
                    val exif = ExifInterface(input)
                    val date = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                        ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                    val name = queryName(uri)
                    "$name | EXIF拍摄时间：${date ?: "未读取到"}"
                }
            }.getOrNull()
        }
        val old = prefs.getString("imports", "") ?: ""
        prefs.edit().putString("imports", (rows + old).take(100).joinToString("\n")).apply()
        status.text = "本次读取 ${rows.size} 张照片。\n这里只登记拍摄时间，不修改原图。\n\n" +
            rows.take(8).joinToString("\n")
    }

    private fun queryName(uri: Uri): String {
        var name = uri.lastPathSegment ?: "图片"
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) name = it.getString(0) ?: name
        }
        return name
    }

    private fun showLatest() {
        status.text = "最近导入记录：\n" + (prefs.getString("imports", "") ?: "暂无记录")
    }

    private fun scheduleReminder(hour: Int, minute: Int, id: Int) {
        val manager = getSystemService(ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, ReminderReceiver::class.java).putExtra("slot", id)
        val pending = PendingIntent.getBroadcast(
            this, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, minute)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(java.util.Calendar.DAY_OF_YEAR, 1)
        }
        manager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP, cal.timeInMillis,
            AlarmManager.INTERVAL_DAY, pending
        )
    }
}
