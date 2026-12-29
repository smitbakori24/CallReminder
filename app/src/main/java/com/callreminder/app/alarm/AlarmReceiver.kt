package com.callreminder.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.callreminder.app.data.ReminderDatabase
import com.callreminder.app.data.ReminderStatus

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TRIGGER_ALARM) return
        val reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L)
        if (reminderId == -1L) return

        val db = ReminderDatabase.getInstance(context)
        val reminder = db.getById(reminderId) ?: return

        // Ignore stale broadcasts for cancelled, disabled, or already completed reminders
        if (!reminder.isTest && !reminder.status.isActive) return

        if (!reminder.isTest) {
            db.update(reminder.copy(status = ReminderStatus.RINGING))
        }

        AlarmRingService.start(context, reminderId)
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.callreminder.app.action.TRIGGER_ALARM"
    }
}
