package com.example.patrolphoto

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val slot = intent.getIntExtra("slot", 0)
        val channelId = "patrol_reminders"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "巡逻记录提醒", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val time = if (slot == 1) "00:30" else "02:30"
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("巡逻记录核对提醒")
            .setContentText("现在是 $time，请核对实际巡逻照片及记录。")
            .setAutoCancel(true)
            .build()
        manager.notify(slot, notification)
    }
}
