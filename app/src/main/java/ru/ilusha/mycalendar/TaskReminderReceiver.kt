package ru.ilusha.mycalendar

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class TaskReminderReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "TaskReminderReceiver"
        const val EXTRA_TASK_ID = "extra_reminder_task_id"
        const val EXTRA_TASK_TITLE = "extra_reminder_task_title"
        const val EXTRA_TASK_DESCRIPTION = "extra_reminder_task_description"
    }

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "onReceive сработал!")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                Log.w(TAG, "Нет разрешения POST_NOTIFICATIONS — уведомление не показано")
                return
            }
        }

        AlarmScheduler.createNotificationChannel(context)

        val taskId = intent.getIntExtra(EXTRA_TASK_ID, 0)
        val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE) ?: "Напоминание о задаче"
        val taskDescription = intent.getStringExtra(EXTRA_TASK_DESCRIPTION).orEmpty()

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            taskId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationText = if (taskDescription.isNotBlank()) {
            taskDescription
        } else {
            "Пора выполнить запланированную задачу"
        }

        val notification = NotificationCompat.Builder(context, AlarmScheduler.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(taskTitle)
            .setContentText(notificationText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(taskId, notification)
        Log.d(TAG, "Уведомление показано для id=$taskId, title=$taskTitle")
    }
}