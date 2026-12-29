package com.callreminder.app.data

import android.content.Context
import android.content.SharedPreferences

class PreferencesManager(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var defaultSnoozeMinutes: Int
        get() = prefs.getInt(KEY_DEFAULT_SNOOZE_MIN, 10)
        set(value) = prefs.edit().putInt(KEY_DEFAULT_SNOOZE_MIN, value).apply()

    var ringTimeoutSeconds: Int
        get() = prefs.getInt(KEY_RING_TIMEOUT_SEC, 60)
        set(value) = prefs.edit().putInt(KEY_RING_TIMEOUT_SEC, value).apply()

    var vibrateEnabled: Boolean
        get() = prefs.getBoolean(KEY_VIBRATE, true)
        set(value) = prefs.edit().putBoolean(KEY_VIBRATE, value).apply()

    var playSoundEnabled: Boolean
        get() = prefs.getBoolean(KEY_PLAY_SOUND, true)
        set(value) = prefs.edit().putBoolean(KEY_PLAY_SOUND, value).apply()

    var autoCompleteOnCall: Boolean
        get() = prefs.getBoolean(KEY_AUTO_COMPLETE_ON_CALL, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_COMPLETE_ON_CALL, value).apply()

    var missedCallPromptEnabled: Boolean
        get() = prefs.getBoolean(KEY_MISSED_CALL_PROMPT, true)
        set(value) = prefs.edit().putBoolean(KEY_MISSED_CALL_PROMPT, value).apply()

    var afterCallPromptEnabled: Boolean
        get() = prefs.getBoolean(KEY_AFTER_CALL_PROMPT, true)
        set(value) = prefs.edit().putBoolean(KEY_AFTER_CALL_PROMPT, value).apply()

    var directCallEnabled: Boolean
        get() = prefs.getBoolean(KEY_DIRECT_CALL, false)
        set(value) = prefs.edit().putBoolean(KEY_DIRECT_CALL, value).apply()

    var lastPhoneState: String
        get() = prefs.getString(KEY_LAST_PHONE_STATE, "IDLE") ?: "IDLE"
        set(value) = prefs.edit().putString(KEY_LAST_PHONE_STATE, value).apply()

    var lastHandledCallDateMillis: Long
        get() = prefs.getLong(KEY_LAST_HANDLED_CALL_DATE, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_HANDLED_CALL_DATE, value).apply()

    companion object {
        private const val PREFS_NAME = "call_reminder_prefs"
        private const val KEY_DEFAULT_SNOOZE_MIN = "default_snooze_min"
        private const val KEY_RING_TIMEOUT_SEC = "ring_timeout_sec"
        private const val KEY_VIBRATE = "vibrate_enabled"
        private const val KEY_PLAY_SOUND = "play_sound_enabled"
        private const val KEY_AUTO_COMPLETE_ON_CALL = "auto_complete_on_call"
        private const val KEY_MISSED_CALL_PROMPT = "missed_call_prompt"
        private const val KEY_AFTER_CALL_PROMPT = "after_call_prompt"
        private const val KEY_DIRECT_CALL = "direct_call_enabled"
        private const val KEY_LAST_PHONE_STATE = "last_phone_state"
        private const val KEY_LAST_HANDLED_CALL_DATE = "last_handled_call_date"
    }
}
