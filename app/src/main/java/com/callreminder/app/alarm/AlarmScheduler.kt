package com.callreminder.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.callreminder.app.data.CallReminder
import com.callreminder.app.data.ReminderDatabase
import com.callreminder.app.data.ReminderStatus
import com.callreminder.app.data.RepeatRule
import com.callreminder.app.ui.MainActivity

object AlarmScheduler {
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_IS_TEST = "extra_is_test"

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    fun schedule(context: Context, reminder: CallReminder): Boolean {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        val triggerAt = maxOf(reminder.scheduledTimeMillis, System.currentTimeMillis() + 1_000L)
        val pendingIntent = buildAlarmPendingIntent(context, reminder.id, reminder.isTest) ?: return false

        return try {
            if (canScheduleExactAlarms(context)) {
                val showIntent = PendingIntent.getActivity(
                    context,
                    reminder.id.toInt() + 100_000,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val info = AlarmManager.AlarmClockInfo(triggerAt, showIntent)
                alarmManager.setAlarmClock(info, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            }
            true
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent
            )
            false
        }
    }

    fun cancel(context: Context, reminderId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = buildAlarmPendingIntent(context, reminderId, isTest = false, create = false)
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun scheduleTestAlarm(context: Context, delaySeconds: Int = 5): CallReminder {
        val db = ReminderDatabase.getInstance(context)
        val triggerTime = System.currentTimeMillis() + delaySeconds * 1_000L
        val testReminder = db.insert(
            CallReminder(
                contactName = "Test Call Reminder",
                phoneNumber = "+1 555-0199",
                note = "Alarm sound, vibration & full-screen check",
                scheduledTimeMillis = triggerTime,
                originalTimeMillis = triggerTime,
                repeatRule = RepeatRule.NONE,
                status = ReminderStatus.SCHEDULED,
                isTest = true
            )
        )
        schedule(context, testReminder)
        return testReminder
    }

    fun snooze(context: Context, reminder: CallReminder, minutes: Int) {
        val db = ReminderDatabase.getInstance(context)
        val newTime = System.currentTimeMillis() + minutes * 60_000L
        if (reminder.isTest) {
            db.delete(reminder.id)
            val reTest = db.insert(
                reminder.copy(
                    id = 0L,
                    scheduledTimeMillis = newTime,
                    status = ReminderStatus.SNOOZED,
                    snoozeCount = reminder.snoozeCount + 1
                )
            )
            schedule(context, reTest)
        } else {
            val updated = db.update(
                reminder.copy(
                    scheduledTimeMillis = newTime,
                    status = ReminderStatus.SNOOZED,
                    snoozeCount = reminder.snoozeCount + 1
                )
            )
            schedule(context, updated)
        }
        AlarmNotificationHelper.cancelNotification(context, reminder.id)
        AlarmRingService.stopIfMatching(context, reminder.id)
    }

    fun completeOrAdvanceRepeat(context: Context, reminder: CallReminder) {
        val db = ReminderDatabase.getInstance(context)
        cancel(context, reminder.id)
        AlarmNotificationHelper.cancelNotification(context, reminder.id)
        AlarmRingService.stopIfMatching(context, reminder.id)

        if (reminder.isTest) {
            db.delete(reminder.id)
            return
        }

        val nextTime = reminder.nextOccurrenceAfter(System.currentTimeMillis())
        if (nextTime != null) {
            val nextReminder = db.update(
                reminder.copy(
                    scheduledTimeMillis = nextTime,
                    originalTimeMillis = nextTime,
                    status = ReminderStatus.SCHEDULED,
                    snoozeCount = 0
                )
            )
            schedule(context, nextReminder)
        } else {
            db.update(
                reminder.copy(
                    status = ReminderStatus.COMPLETED
                )
            )
        }
    }

    fun markMissedOrAdvanceRepeat(context: Context, reminder: CallReminder) {
        val db = ReminderDatabase.getInstance(context)
        if (reminder.isTest) {
            db.delete(reminder.id)
            return
        }
        val updated = db.update(reminder.copy(status = ReminderStatus.MISSED))
        AlarmNotificationHelper.showMissedNotification(context, updated)
    }

    fun rescheduleAll(context: Context) {
        val db = ReminderDatabase.getInstance(context)
        val now = System.currentTimeMillis()
        val active = db.getActiveReminders()

        for (reminder in active) {
            if (reminder.scheduledTimeMillis > now + 2_000L) {
                schedule(context, reminder)
            } else {
                // Missed while device was off or clock jumped forward
                val nextRepeat = reminder.nextOccurrenceAfter(now)
                if (nextRepeat != null) {
                    val missedCopy = reminder.copy(status = ReminderStatus.MISSED)
                    AlarmNotificationHelper.showMissedNotification(context, missedCopy)
                    val updated = db.update(
                        reminder.copy(
                            scheduledTimeMillis = nextRepeat,
                            originalTimeMillis = nextRepeat,
                            status = ReminderStatus.SCHEDULED,
                            snoozeCount = 0
                        )
                    )
                    schedule(context, updated)
                } else {
                    val missed = db.update(reminder.copy(status = ReminderStatus.MISSED))
                    AlarmNotificationHelper.showMissedNotification(context, missed)
                }
            }
        }
    }

    private fun buildAlarmPendingIntent(
        context: Context,
        reminderId: Long,
        isTest: Boolean,
        create: Boolean = true
    ): PendingIntent? {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_TRIGGER_ALARM
            data = Uri.parse("callreminder://alarm/$reminderId")
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_IS_TEST, isTest)
        }
        val flags = (if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE) or
            PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            flags
        )
    }
}
