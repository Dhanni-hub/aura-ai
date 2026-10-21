package com.auraai.app.tasks

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.auraai.app.MainActivity
import com.auraai.app.memory.SqliteAuraMemoryRepository
import com.auraai.app.persistence.AuraDatabaseExecutor

enum class ReminderScheduleResult {
    SCHEDULED,
    CANCELLED,
    NOT_CONFIGURED,
    PERMISSION_REQUIRED,
    INVALID_TIME,
    UNAVAILABLE
}

class AuraTaskReminderScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)

    fun schedule(task: AuraTask): ReminderScheduleResult {
        val permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val eligibility = taskReminderEligibility(
            task.reminderAt,
            System.currentTimeMillis(),
            permissionGranted && NotificationManagerCompat.from(appContext).areNotificationsEnabled()
        )
        when (eligibility) {
            ReminderEligibility.NOT_CONFIGURED -> {
                cancel(task.id)
                return ReminderScheduleResult.NOT_CONFIGURED
            }
            ReminderEligibility.PERMISSION_REQUIRED -> {
                cancel(task.id)
                return ReminderScheduleResult.PERMISSION_REQUIRED
            }
            ReminderEligibility.INVALID_TIME -> {
                cancel(task.id)
                return ReminderScheduleResult.INVALID_TIME
            }
            ReminderEligibility.READY -> Unit
        }
        val manager = alarmManager ?: return ReminderScheduleResult.UNAVAILABLE
        return try {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, task.reminderAt!!, reminderIntent(task.id))
            ReminderScheduleResult.SCHEDULED
        } catch (exception: SecurityException) {
            android.util.Log.e("AuraTasks", "TASK_REMINDER_SCHEDULE_FAILED task=${task.id} reason=permission", exception)
            ReminderScheduleResult.UNAVAILABLE
        } catch (exception: IllegalArgumentException) {
            android.util.Log.e("AuraTasks", "TASK_REMINDER_SCHEDULE_FAILED task=${task.id} reason=invalid-parameters", exception)
            ReminderScheduleResult.UNAVAILABLE
        }
    }

    fun cancel(taskId: String): ReminderScheduleResult {
        val pendingIntent = reminderIntent(taskId)
        alarmManager?.cancel(pendingIntent)
        pendingIntent.cancel()
        NotificationManagerCompat.from(appContext).cancel(taskId.hashCode())
        return ReminderScheduleResult.CANCELLED
    }

    private fun reminderIntent(taskId: String): PendingIntent {
        val intent = Intent(appContext, AuraTaskReminderReceiver::class.java)
            .setAction(ACTION_SHOW_REMINDER)
            .setData(android.net.Uri.parse("aura-task://reminder/$taskId"))
            .putExtra(EXTRA_TASK_ID, taskId)
        return PendingIntent.getBroadcast(
            appContext,
            taskId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_SHOW_REMINDER = "com.auraai.app.tasks.SHOW_REMINDER"
        const val ACTION_COMPLETE_TASK = "com.auraai.app.tasks.COMPLETE_TASK"
        const val ACTION_DISMISS_REMINDER = "com.auraai.app.tasks.DISMISS_REMINDER"
        const val EXTRA_TASK_ID = "aura_task_id"
        private const val CHANNEL_ID = "aura_task_reminders"

        internal fun postReminder(context: Context, task: AuraTask): Boolean {
            val manager = NotificationManagerCompat.from(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return false
            if (!manager.areNotificationsEnabled()) return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val systemManager = context.getSystemService(android.app.NotificationManager::class.java)
                systemManager.createNotificationChannel(
                    android.app.NotificationChannel(
                        CHANNEL_ID,
                        "Task reminders",
                        android.app.NotificationManager.IMPORTANCE_DEFAULT
                    )
                )
            }
            val notificationId = task.id.hashCode()
            val openIntent = PendingIntent.getActivity(
                context,
                notificationId,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(EXTRA_TASK_ID, task.id)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val completeIntent = actionIntent(context, task.id, ACTION_COMPLETE_TASK, "complete")
            val dismissIntent = actionIntent(context, task.id, ACTION_DISMISS_REMINDER, "dismiss")
            val dueText = task.dueAt?.let {
                "Due ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it))}"
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(com.auraai.app.R.drawable.aura_app_icon)
                .setContentTitle(task.title)
                .setContentText(dueText ?: "Your Aura follow-through reminder")
                .setStyle(NotificationCompat.BigTextStyle().bigText(dueText ?: task.description ?: task.title))
                .setContentIntent(openIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .addAction(0, "Done", completeIntent)
                .addAction(0, "Dismiss", dismissIntent)
                .build()
            return try {
                manager.notify(notificationId, notification)
                true
            } catch (exception: SecurityException) {
                android.util.Log.e("AuraTasks", "TASK_REMINDER_NOTIFICATION_PERMISSION_REVOKED task=${task.id}", exception)
                false
            }
        }

        private fun actionIntent(context: Context, taskId: String, action: String, identity: String) =
            PendingIntent.getBroadcast(
                context,
                taskId.hashCode() xor identity.hashCode(),
                Intent(context, AuraTaskReminderReceiver::class.java)
                    .setAction(action)
                    .setData(android.net.Uri.parse("aura-task://$identity/$taskId"))
                    .putExtra(EXTRA_TASK_ID, taskId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
    }
}

class AuraTaskReminderReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(AuraTaskReminderScheduler.EXTRA_TASK_ID) ?: return
        val pendingResult = goAsync()
        AuraDatabaseExecutor.execute {
            val repository = SqliteAuraMemoryRepository(context)
            val scheduler = AuraTaskReminderScheduler(context)
            try {
                when (intent.action) {
                    AuraTaskReminderScheduler.ACTION_SHOW_REMINDER -> {
                        val task = repository.find(taskId) ?: return@execute
                        if (task.status == AuraTaskStatus.PENDING && task.reminderAt != null) {
                            if (task.reminderAt > System.currentTimeMillis()) {
                                val result = scheduler.schedule(task)
                                if (result != ReminderScheduleResult.SCHEDULED) {
                                    android.util.Log.w("AuraTasks", "TASK_REMINDER_RESCHEDULE_FAILED task=$taskId result=$result")
                                }
                            } else if (!AuraTaskReminderScheduler.postReminder(context, task)) {
                                android.util.Log.w("AuraTasks", "TASK_REMINDER_NOT_SHOWN task=$taskId reason=notifications-disabled")
                            }
                        }
                    }
                    AuraTaskReminderScheduler.ACTION_COMPLETE_TASK,
                    AuraTaskReminderScheduler.ACTION_DISMISS_REMINDER -> {
                        val task = repository.find(taskId) ?: return@execute
                        val status = if (intent.action == AuraTaskReminderScheduler.ACTION_COMPLETE_TASK) {
                            AuraTaskStatus.COMPLETED
                        } else {
                            AuraTaskStatus.DISMISSED
                        }
                        if (!repository.update(task.copy(status = status, reminderAt = null))) {
                            android.util.Log.w("AuraTasks", "TASK_REMINDER_ACTION_IGNORED task=$taskId reason=task-changed")
                        }
                        scheduler.cancel(taskId)
                        NotificationManagerCompat.from(context).cancel(taskId.hashCode())
                    }
                }
            } catch (exception: RuntimeException) {
                android.util.Log.e("AuraTasks", "TASK_REMINDER_ACTION_FAILED task=$taskId action=${intent.action}", exception)
            } finally {
                try {
                    repository.close()
                } catch (exception: RuntimeException) {
                    android.util.Log.e("AuraTasks", "TASK_REMINDER_DATABASE_CLOSE_FAILED task=$taskId", exception)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}

class AuraTaskBootReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        AuraDatabaseExecutor.execute {
            val repository = SqliteAuraMemoryRepository(context)
            try {
                val now = System.currentTimeMillis()
                val scheduler = AuraTaskReminderScheduler(context)
                repository.list(AuraTaskStatus.PENDING).forEach { task ->
                    when (reminderRestoreAction(task.reminderAt, now)) {
                        ReminderRestoreAction.NONE -> Unit
                        ReminderRestoreAction.SCHEDULE -> {
                            val result = scheduler.schedule(task)
                            if (result != ReminderScheduleResult.SCHEDULED) {
                                android.util.Log.w("AuraTasks", "TASK_REMINDER_RESTORE_FAILED task=${task.id} result=$result")
                            }
                        }
                        ReminderRestoreAction.SHOW_OVERDUE -> {
                            if (!AuraTaskReminderScheduler.postReminder(context, task)) {
                                android.util.Log.w("AuraTasks", "TASK_OVERDUE_REMINDER_NOT_SHOWN task=${task.id} reason=notifications-disabled")
                            }
                        }
                    }
                }
            } catch (exception: RuntimeException) {
                android.util.Log.e("AuraTasks", "TASK_REMINDERS_RESTORE_FAILED", exception)
            } finally {
                try {
                    repository.close()
                } catch (exception: RuntimeException) {
                    android.util.Log.e("AuraTasks", "TASK_REMINDER_DATABASE_CLOSE_FAILED", exception)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
