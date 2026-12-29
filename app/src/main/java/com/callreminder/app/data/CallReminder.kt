package com.callreminder.app.data

import java.util.Calendar

enum class ReminderStatus(val code: String) {
    SCHEDULED("scheduled"),
    SNOOZED("snoozed"),
    RINGING("ringing"),
    MISSED("missed"),
    COMPLETED("completed"),
    DISABLED("disabled");

    val isActive: Boolean
        get() = this == SCHEDULED || this == SNOOZED

    companion object {
        fun fromCode(code: String?): ReminderStatus =
            entries.firstOrNull { it.code == code } ?: SCHEDULED
    }
}

enum class RepeatRule(val code: String, val label: String) {
    NONE("none", "Once"),
    DAILY("daily", "Daily"),
    WEEKLY("weekly", "Weekly");

    companion object {
        fun fromCode(code: String?): RepeatRule =
            entries.firstOrNull { it.code == code } ?: NONE
    }
}

data class CallReminder(
    val id: Long = 0L,
    val contactName: String,
    val phoneNumber: String,
    val note: String = "",
    val scheduledTimeMillis: Long,
    val originalTimeMillis: Long = scheduledTimeMillis,
    val repeatRule: RepeatRule = RepeatRule.NONE,
    val status: ReminderStatus = ReminderStatus.SCHEDULED,
    val snoozeCount: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val isTest: Boolean = false
) {
    val initials: String
        get() {
            val parts = contactName.trim()
                .split(Regex("\\s+"))
                .filter { it.isNotEmpty() }
            return when {
                parts.isEmpty() -> phoneNumber.filter { it.isDigit() }.takeLast(2).ifEmpty { "?" }
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "${parts.first().first()}${parts.last().first()}".uppercase()
            }
        }

    val displayName: String
        get() = contactName.trim().ifEmpty { phoneNumber.trim().ifEmpty { "Unknown Contact" } }

    fun nextOccurrenceAfter(referenceMillis: Long = System.currentTimeMillis()): Long? {
        if (repeatRule == RepeatRule.NONE) return null
        val cal = Calendar.getInstance().apply {
            timeInMillis = originalTimeMillis
        }
        val stepField = when (repeatRule) {
            RepeatRule.DAILY -> Calendar.DAY_OF_YEAR
            RepeatRule.WEEKLY -> Calendar.WEEK_OF_YEAR
            RepeatRule.NONE -> return null
        }
        var guard = 0
        while (cal.timeInMillis <= referenceMillis + 5_000L && guard < 1000) {
            cal.add(stepField, 1)
            guard++
        }
        return if (cal.timeInMillis > referenceMillis) cal.timeInMillis else null
    }
}
