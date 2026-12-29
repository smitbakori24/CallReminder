package com.callreminder.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.callreminder.app.data.CallReminder
import com.callreminder.app.data.PreferencesManager
import com.callreminder.app.data.ReminderDatabase
import com.callreminder.app.data.ReminderStatus
import com.callreminder.app.data.RepeatRule
import com.callreminder.app.util.CallLogHelper
import com.callreminder.app.util.TimeFormatter

class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_QUICK_SCHEDULE -> {
                val hours = intent.getIntExtra(EXTRA_DELAY_HOURS, 1).coerceIn(1, 24)
                val phone = intent.getStringExtra(EXTRA_PHONE_NUMBER).orEmpty().trim()
                val name = intent.getStringExtra(EXTRA_CONTACT_NAME).orEmpty().trim()
                val promptId = intent.getIntExtra(EXTRA_PROMPT_NOTIFICATION_ID, -1)
                if (promptId != -1) {
                    AlarmNotificationHelper.cancelNotificationById(context, promptId)
                }
                if (TimeFormatter.isValidPhoneNumber(phone)) {
                    val triggerAt = System.currentTimeMillis() + hours * 3_600_000L
                    val saved = ReminderDatabase.getInstance(context).insert(
                        CallReminder(
                            contactName = name,
                            phoneNumber = phone,
                            note = "Quick callback reminder (+${hours}h)",
                            scheduledTimeMillis = triggerAt,
                            originalTimeMillis = triggerAt,
                            repeatRule = RepeatRule.NONE,
                            status = ReminderStatus.SCHEDULED
                        )
                    )
                    AlarmScheduler.schedule(context, saved)
                    Toast.makeText(
                        context,
                        "Call reminder set for ${saved.displayName} in ${hours}h",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                return
            }
        }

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
                ).coerceIn(1, 1440)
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
        const val ACTION_QUICK_SCHEDULE = "com.callreminder.app.action.QUICK_SCHEDULE"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
        const val EXTRA_DELAY_HOURS = "extra_delay_hours"
        const val EXTRA_PHONE_NUMBER = "extra_phone_number"
        const val EXTRA_CONTACT_NAME = "extra_contact_name"
        const val EXTRA_PROMPT_NOTIFICATION_ID = "extra_prompt_notification_id"

        fun openDialer(context: Context, phoneNumber: String) {
            val cleaned = phoneNumber.trim()
            val prefs = PreferencesManager(context)
            val useDirectCall = prefs.directCallEnabled && CallLogHelper.hasCallPhonePermission(context)
            val action = if (useDirectCall) Intent.ACTION_CALL else Intent.ACTION_DIAL

            val callIntent = Intent(action, Uri.parse("tel:$cleaned")).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            try {
                context.startActivity(callIntent)
            } catch (_: SecurityException) {
                try {
                    context.startActivity(
                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                    )
                } catch (_: Exception) {
                }
            } catch (_: Exception) {
                // No dialer installed on device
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
