package com.callreminder.app

import android.app.Application
import com.callreminder.app.alarm.AlarmNotificationHelper
import com.callreminder.app.data.PreferencesManager
import com.callreminder.app.data.ReminderDatabase

class CallReminderApp : Application() {
    lateinit var database: ReminderDatabase
        private set

    lateinit var preferences: PreferencesManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = ReminderDatabase.getInstance(this)
        preferences = PreferencesManager(this)
        AlarmNotificationHelper.ensureChannels(this)
    }
}
