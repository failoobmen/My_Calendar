package ru.ilusha.mycalendar

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class AlarmScheduler(private val context: Context) {

    companion object {
        private const val TAG = "AlarmScheduler"
        const val CHANNEL_ID = "task_reminders_channel"
        private const val CHANNEL_NAME = "Напоминания о задачах"
        private const val CHANNEL_DESCRIPTION = "Локальные уведомления о запланированных задачах"

        fun createNotificationChannel(context: Context) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESCRIPTION
            }
            val manager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun schedule(task: Task) {
        if (task.isDone || task.id <= 0) {
            cancel(task.id)
            return
        }

        val triggerAtMillis = parseTriggerTimeMillis(task.date, task.time)
        if (triggerAtMillis == null) {
            Log.e(TAG, "Не удалось распарсить дату/время: ${task.date} ${task.time}")
            return
        }

        val now = System.currentTimeMillis()
        if (triggerAtMillis <= now) {
            Log.w(TAG, "Время уже прошло: ${task.date} ${task.time} (разница ${(triggerAtMillis - now) / 1000}с)")
            return
        }

        val pendingIntent = buildPendingIntent(task.id, task.title, task.description)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
            Log.d(TAG, "ТОЧНОЕ напоминание id=${task.id} запланировано через ${(triggerAtMillis - now) / 1000}с")
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
            Log.w(TAG, "НЕТОЧНОЕ напоминание id=${task.id} (нет права exact alarm)")
        }
    }

    fun cancel(taskId: Int) {
        if (taskId <= 0) return
        val pendingIntent = buildPendingIntent(taskId, "", "")
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
        Log.d(TAG, "Напоминание id=$taskId отменено")
    }

    private fun buildPendingIntent(
        taskId: Int,
        title: String,
        description: String
    ): PendingIntent {
        val intent = Intent(context, TaskReminderReceiver::class.java).apply {
            putExtra(TaskReminderReceiver.EXTRA_TASK_ID, taskId)
            putExtra(TaskReminderReceiver.EXTRA_TASK_TITLE, title)
            putExtra(TaskReminderReceiver.EXTRA_TASK_DESCRIPTION, description)
        }
        return PendingIntent.getBroadcast(
            context,
            taskId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun parseTriggerTimeMillis(dateStr: String, timeStr: String): Long? {
        return try {
            val date = LocalDate.parse(dateStr, dateFormatter)
            val time = LocalTime.parse(timeStr, timeFormatter)
            val dateTime = LocalDateTime.of(date, time)
            dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка парсинга даты/времени", e)
            null
        }
    }
}