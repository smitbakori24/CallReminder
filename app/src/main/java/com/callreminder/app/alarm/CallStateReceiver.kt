package com.callreminder.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import com.callreminder.app.data.PreferencesManager
import com.callreminder.app.data.ReminderDatabase
import com.callreminder.app.util.CallLogHelper
import com.callreminder.app.util.RecentCallType
import com.callreminder.app.util.TimeFormatter

class CallStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val newState = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val prefs = PreferencesManager(context)
        val previousState = prefs.lastPhoneState
        prefs.lastPhoneState = newState

        // Only act when transitioning back to IDLE after a call rings or ends
        if (newState != TelephonyManager.EXTRA_STATE_IDLE) return
        val wasRinging = previousState == TelephonyManager.EXTRA_STATE_RINGING
        val wasInCall = previousState == TelephonyManager.EXTRA_STATE_OFFHOOK
        if (!wasRinging && !wasInCall) return

        if (!CallLogHelper.hasCallLogPermission(context)) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                handleCallEnded(appContext, wasRinging = wasRinging)
            } finally {
                pendingResult.finish()
            }
        }, 1_400L)
    }

    private fun handleCallEnded(context: Context, wasRinging: Boolean) {
        val prefs = PreferencesManager(context)
        val latest = CallLogHelper.getLatestCall(context) ?: return

        // Ignore stale entries (older than 2 minutes) or duplicate broadcasts for the same call
        val now = System.currentTimeMillis()
        if (latest.dateMillis <= 0L || now - latest.dateMillis > 120_000L) return
        if (latest.dateMillis == prefs.lastHandledCallDateMillis) return
        prefs.lastHandledCallDateMillis = latest.dateMillis

        // Auto-complete any active reminder matching an outgoing call just placed
        if (latest.type == RecentCallType.OUTGOING && prefs.autoCompleteOnCall) {
            val normalizedLatest = TimeFormatter.normalizePhoneNumber(latest.phoneNumber)
            if (normalizedLatest.isNotEmpty()) {
                val db = ReminderDatabase.getInstance(context)
                val matching = db.getActiveReminders().filter { reminder ->
                    TimeFormatter.normalizePhoneNumber(reminder.phoneNumber) == normalizedLatest
                }
                for (rem in matching) {
                    AlarmScheduler.completeOrAdvanceRepeat(context, rem)
                }
            }
        }

        val isMissed = latest.type == RecentCallType.MISSED || wasRinging
        val shouldPrompt = (isMissed && prefs.missedCallPromptEnabled) ||
            (!isMissed && prefs.afterCallPromptEnabled)

        if (shouldPrompt) {
            AlarmNotificationHelper.showPostCallPromptNotification(
                context = context,
                contactName = latest.name,
                phoneNumber = latest.phoneNumber,
                isMissed = isMissed
            )
        }
    }
}
