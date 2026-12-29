package com.callreminder.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.callreminder.app.R
import com.callreminder.app.data.CallReminder
import com.callreminder.app.data.PreferencesManager
import com.callreminder.app.ui.AlarmActivity
import com.callreminder.app.ui.MainActivity

object AlarmNotificationHelper {
    const val CHANNEL_ALARM = "call_reminder_alarm_v2"
    const val CHANNEL_MISSED = "call_reminder_missed_v1"

    private const val NOTIFICATION_ID_OFFSET = 10_000
    private const val MISSED_ID_OFFSET = 20_000

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            context.getString(R.string.channel_alarm_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_alarm_desc)
            // Sound & vibration are handled continuously by AlarmRingService so there's no double tone
            setSound(null, null)
            enableVibration(false)
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableLights(true)
        }

        val defaultNotifUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val missedChannel = NotificationChannel(
            CHANNEL_MISSED,
            context.getString(R.string.channel_missed_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_missed_desc)
            if (defaultNotifUri != null) {
                setSound(
                    defaultNotifUri,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(alarmChannel)
        manager.createNotificationChannel(missedChannel)
    }

    fun buildAlarmNotification(context: Context, reminder: CallReminder): Notification {
        ensureChannels(context)
        val prefs = PreferencesManager(context)
        val snoozeMins = prefs.defaultSnoozeMinutes

        val fullScreenIntent = Intent(context, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminder.id)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            reminder.id.toInt() + 200_000,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callPendingIntent = actionPendingIntent(
            context = context,
            action = AlarmActionReceiver.ACTION_CALL_NOW,
            reminderId = reminder.id,
            requestCode = reminder.id.toInt() + 300_000
        )
        val snoozePendingIntent = actionPendingIntent(
            context = context,
            action = AlarmActionReceiver.ACTION_SNOOZE,
            reminderId = reminder.id,
            requestCode = reminder.id.toInt() + 400_000,
            snoozeMinutes = snoozeMins
        )
        val dismissPendingIntent = actionPendingIntent(
            context = context,
            action = AlarmActionReceiver.ACTION_DISMISS,
            reminderId = reminder.id,
            requestCode = reminder.id.toInt() + 500_000
        )

        val subtitle = buildString {
            append(reminder.phoneNumber)
            if (reminder.note.isNotBlank()) {
                append(" • ")
                append(reminder.note)
            }
        }

        return NotificationCompat.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_stat_call_alarm)
            .setContentTitle("Call ${reminder.displayName}")
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .addAction(R.drawable.ic_stat_call_alarm, "Call Now", callPendingIntent)
            .addAction(0, "Snooze ${snoozeMins}m", snoozePendingIntent)
            .addAction(0, "Dismiss", dismissPendingIntent)
            .build()
    }

    fun showMissedNotification(context: Context, reminder: CallReminder) {
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val openAppIntent = PendingIntent.getActivity(
            context,
            reminder.id.toInt() + 600_000,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callPendingIntent = actionPendingIntent(
            context = context,
            action = AlarmActionReceiver.ACTION_CALL_NOW,
            reminderId = reminder.id,
            requestCode = reminder.id.toInt() + 700_000
        )
        val snoozePendingIntent = actionPendingIntent(
            context = context,
            action = AlarmActionReceiver.ACTION_SNOOZE,
            reminderId = reminder.id,
            requestCode = reminder.id.toInt() + 800_000,
            snoozeMinutes = PreferencesManager(context).defaultSnoozeMinutes
        )

        val text = if (reminder.note.isNotBlank()) {
            "${reminder.phoneNumber} • ${reminder.note}"
        } else {
            reminder.phoneNumber
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_MISSED)
            .setSmallIcon(R.drawable.ic_stat_call_alarm)
            .setContentTitle("Missed call reminder: ${reminder.displayName}")
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .addAction(R.drawable.ic_stat_call_alarm, "Call Now", callPendingIntent)
            .addAction(0, "Remind in ${PreferencesManager(context).defaultSnoozeMinutes}m", snoozePendingIntent)
            .build()

        manager.notify(missedNotificationId(reminder.id), notification)
    }

    fun alarmNotificationId(reminderId: Long): Int = NOTIFICATION_ID_OFFSET + reminderId.toInt()

    fun missedNotificationId(reminderId: Long): Int = MISSED_ID_OFFSET + reminderId.toInt()

    fun cancelNotification(context: Context, reminderId: Long) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(alarmNotificationId(reminderId))
        manager.cancel(missedNotificationId(reminderId))
    }

    private fun actionPendingIntent(
        context: Context,
        action: String,
        reminderId: Long,
        requestCode: Int,
        snoozeMinutes: Int = 10
    ): PendingIntent {
        val intent = Intent(context, AlarmActionReceiver::class.java).apply {
            this.action = action
            data = Uri.parse("callreminder://action/$action/$reminderId")
            putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
            putExtra(AlarmActionReceiver.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
