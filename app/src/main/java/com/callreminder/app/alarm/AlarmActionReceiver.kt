package com.callreminder.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.callreminder.app.data.PreferencesManager
import com.callreminder.app.data.ReminderDatabase

class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L)
        if (reminderId == -1L) return

        val db = ReminderDatabase.getInstance(context)
        val reminder = db.getById(reminderId)

        when (intent.action) {
            ACTION_CALL_NOW -> {
                if (reminder != null) {
                    val prefs = PreferencesManager(context)
                    if (prefs.autoCompleteOnCall || reminder.isTest) {
                        AlarmScheduler.completeOrAdvanceRepeat(context, reminder)
                    } else {
                        AlarmNotificationHelper.cancelNotification(context, reminder.id)
                        AlarmRingService.stopIfMatching(context, reminder.id)
                    }
                    openDialer(context, reminder.phoneNumber)
                } else {
                    AlarmNotificationHelper.cancelNotification(context, reminderId)
                    AlarmRingService.stopIfMatching(context, reminderId)
                }
            }

            ACTION_SNOOZE -> {
                val mins = intent.getIntExtra(
                    EXTRA_SNOOZE_MINUTES,
                    PreferencesManager(context).defaultSnoozeMinutes
                ).coerceIn(1, 240)
                if (reminder != null) {
                    AlarmScheduler.snooze(context, reminder, mins)
                } else {
                    AlarmNotificationHelper.cancelNotification(context, reminderId)
                    AlarmRingService.stopIfMatching(context, reminderId)
                }
            }

            ACTION_DISMISS -> {
                if (reminder != null) {
                    AlarmScheduler.completeOrAdvanceRepeat(context, reminder)
                } else {
                    AlarmNotificationHelper.cancelNotification(context, reminderId)
                    AlarmRingService.stopIfMatching(context, reminderId)
                }
            }
        }
    }

    companion object {
        const val ACTION_CALL_NOW = "com.callreminder.app.action.CALL_NOW"
        const val ACTION_SNOOZE = "com.callreminder.app.action.SNOOZE"
        const val ACTION_DISMISS = "com.callreminder.app.action.DISMISS"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"

        fun openDialer(context: Context, phoneNumber: String) {
            val cleaned = phoneNumber.trim()
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            try {
                context.startActivity(dialIntent)
            } catch (_: Exception) {
                // No dialer installed on device (rare tablet edge case)
            }
        }

        fun openSms(context: Context, phoneNumber: String) {
            val cleaned = phoneNumber.trim()
            val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleaned")).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            try {
                context.startActivity(smsIntent)
            } catch (_: Exception) {
            }
        }
    }
}
