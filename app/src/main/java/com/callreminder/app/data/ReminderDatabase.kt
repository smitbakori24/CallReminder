package com.callreminder.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ReminderDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    private val lock = Any()
    private val _reminders = MutableStateFlow<List<CallReminder>>(emptyList())
    val reminders: StateFlow<List<CallReminder>> = _reminders.asStateFlow()

    init {
        refreshFlow()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_REMINDERS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_CONTACT_NAME TEXT NOT NULL,
                $COL_PHONE_NUMBER TEXT NOT NULL,
                $COL_NOTE TEXT NOT NULL DEFAULT '',
                $COL_SCHEDULED_TIME INTEGER NOT NULL,
                $COL_ORIGINAL_TIME INTEGER NOT NULL,
                $COL_REPEAT_RULE TEXT NOT NULL DEFAULT 'none',
                $COL_STATUS TEXT NOT NULL DEFAULT 'scheduled',
                $COL_SNOOZE_COUNT INTEGER NOT NULL DEFAULT 0,
                $COL_CREATED_AT INTEGER NOT NULL,
                $COL_UPDATED_AT INTEGER NOT NULL,
                $COL_IS_TEST INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX idx_reminders_status_time ON $TABLE_REMINDERS ($COL_STATUS, $COL_SCHEDULED_TIME)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < newVersion) {
            db.execSQL("DROP TABLE IF EXISTS $TABLE_REMINDERS")
            onCreate(db)
        }
    }

    fun getAll(): List<CallReminder> = synchronized(lock) {
        val list = mutableListOf<CallReminder>()
        readableDatabase.query(
            TABLE_REMINDERS,
            null,
            "$COL_IS_TEST = 0",
            null,
            null,
            null,
            "$COL_SCHEDULED_TIME ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursor.toReminder())
            }
        }
        list
    }

    fun getActiveReminders(): List<CallReminder> = synchronized(lock) {
        val list = mutableListOf<CallReminder>()
        readableDatabase.query(
            TABLE_REMINDERS,
            null,
            "$COL_IS_TEST = 0 AND ($COL_STATUS = ? OR $COL_STATUS = ?)",
            arrayOf(ReminderStatus.SCHEDULED.code, ReminderStatus.SNOOZED.code),
            null,
            null,
            "$COL_SCHEDULED_TIME ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursor.toReminder())
            }
        }
        list
    }

    fun getById(id: Long): CallReminder? = synchronized(lock) {
        readableDatabase.query(
            TABLE_REMINDERS,
            null,
            "$COL_ID = ?",
            arrayOf(id.toString()),
            null,
            null,
            null,
            "1"
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.toReminder() else null
        }
    }

    fun insert(reminder: CallReminder): CallReminder {
        val now = System.currentTimeMillis()
        val withTimestamps = reminder.copy(createdAtMillis = now, updatedAtMillis = now)
        val id = synchronized(lock) {
            writableDatabase.insertOrThrow(TABLE_REMINDERS, null, withTimestamps.toContentValues(includeId = false))
        }
        val saved = withTimestamps.copy(id = id)
        if (!saved.isTest) {
            refreshFlow()
        }
        return saved
    }

    fun update(reminder: CallReminder): CallReminder {
        val updated = reminder.copy(updatedAtMillis = System.currentTimeMillis())
        synchronized(lock) {
            writableDatabase.update(
                TABLE_REMINDERS,
                updated.toContentValues(includeId = false),
                "$COL_ID = ?",
                arrayOf(updated.id.toString())
            )
        }
        if (!updated.isTest) {
            refreshFlow()
        }
        return updated
    }

    fun delete(id: Long) {
        synchronized(lock) {
            writableDatabase.delete(TABLE_REMINDERS, "$COL_ID = ?", arrayOf(id.toString()))
        }
        refreshFlow()
    }

    fun deleteCompleted() {
        synchronized(lock) {
            writableDatabase.delete(
                TABLE_REMINDERS,
                "$COL_STATUS = ?",
                arrayOf(ReminderStatus.COMPLETED.code)
            )
        }
        refreshFlow()
    }

    fun refreshFlow() {
        _reminders.value = getAll()
    }

    private fun CallReminder.toContentValues(includeId: Boolean): ContentValues =
        ContentValues().apply {
            if (includeId) put(COL_ID, id)
            put(COL_CONTACT_NAME, contactName.trim())
            put(COL_PHONE_NUMBER, phoneNumber.trim())
            put(COL_NOTE, note.trim())
            put(COL_SCHEDULED_TIME, scheduledTimeMillis)
            put(COL_ORIGINAL_TIME, originalTimeMillis)
            put(COL_REPEAT_RULE, repeatRule.code)
            put(COL_STATUS, status.code)
            put(COL_SNOOZE_COUNT, snoozeCount)
            put(COL_CREATED_AT, createdAtMillis)
            put(COL_UPDATED_AT, updatedAtMillis)
            put(COL_IS_TEST, if (isTest) 1 else 0)
        }

    private fun Cursor.toReminder(): CallReminder = CallReminder(
        id = getLong(getColumnIndexOrThrow(COL_ID)),
        contactName = getString(getColumnIndexOrThrow(COL_CONTACT_NAME)),
        phoneNumber = getString(getColumnIndexOrThrow(COL_PHONE_NUMBER)),
        note = getString(getColumnIndexOrThrow(COL_NOTE)),
        scheduledTimeMillis = getLong(getColumnIndexOrThrow(COL_SCHEDULED_TIME)),
        originalTimeMillis = getLong(getColumnIndexOrThrow(COL_ORIGINAL_TIME)),
        repeatRule = RepeatRule.fromCode(getString(getColumnIndexOrThrow(COL_REPEAT_RULE))),
        status = ReminderStatus.fromCode(getString(getColumnIndexOrThrow(COL_STATUS))),
        snoozeCount = getInt(getColumnIndexOrThrow(COL_SNOOZE_COUNT)),
        createdAtMillis = getLong(getColumnIndexOrThrow(COL_CREATED_AT)),
        updatedAtMillis = getLong(getColumnIndexOrThrow(COL_UPDATED_AT)),
        isTest = getInt(getColumnIndexOrThrow(COL_IS_TEST)) == 1
    )

    companion object {
        private const val DATABASE_NAME = "call_reminder.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_REMINDERS = "reminders"
        private const val COL_ID = "id"
        private const val COL_CONTACT_NAME = "contact_name"
        private const val COL_PHONE_NUMBER = "phone_number"
        private const val COL_NOTE = "note"
        private const val COL_SCHEDULED_TIME = "scheduled_time"
        private const val COL_ORIGINAL_TIME = "original_time"
        private const val COL_REPEAT_RULE = "repeat_rule"
        private const val COL_STATUS = "status"
        private const val COL_SNOOZE_COUNT = "snooze_count"
        private const val COL_CREATED_AT = "created_at"
        private const val COL_UPDATED_AT = "updated_at"
        private const val COL_IS_TEST = "is_test"

        @Volatile
        private var INSTANCE: ReminderDatabase? = null

        fun getInstance(context: Context): ReminderDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: ReminderDatabase(context).also { INSTANCE = it }
            }
    }
}
