package com.callreminder.app.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object TimeFormatter {
    fun formatDateTime(timeMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val target = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val timeText = formatTime(timeMillis)

        return when {
            isSameDay(target, now) -> "Today, $timeText"
            isTomorrow(target, now) -> "Tomorrow, $timeText"
            isYesterday(target, now) -> "Yesterday, $timeText"
            target.get(Calendar.YEAR) == now.get(Calendar.YEAR) -> {
                val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
                "${dateFmt.format(Date(timeMillis))}, $timeText"
            }
            else -> {
                val dateFmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
                "${dateFmt.format(Date(timeMillis))}, $timeText"
            }
        }
    }

    fun formatDate(timeMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val target = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return when {
            isSameDay(target, now) -> "Today"
            isTomorrow(target, now) -> "Tomorrow"
            target.get(Calendar.YEAR) == now.get(Calendar.YEAR) ->
                SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(timeMillis))
            else ->
                SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timeMillis))
        }
    }

    fun formatTime(timeMillis: Long): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timeMillis))

    fun formatRelativeCountdown(
        targetMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val diff = targetMillis - nowMillis
        val absMinutes = abs(diff) / 60_000L

        val span = when {
            absMinutes < 1L -> if (diff >= 0) "less than a min" else "just now"
            absMinutes < 60L -> "${absMinutes}m"
            absMinutes < 24L * 60L -> {
                val hours = absMinutes / 60L
                val mins = absMinutes % 60L
                if (mins == 0L) "${hours}h" else "${hours}h ${mins}m"
            }
            else -> {
                val days = absMinutes / (24L * 60L)
                val hours = (absMinutes % (24L * 60L)) / 60L
                if (hours == 0L) "${days}d" else "${days}d ${hours}h"
            }
        }

        return when {
            diff >= 0 && absMinutes < 1L -> "In $span"
            diff >= 0 -> "In $span"
            absMinutes < 1L -> "Overdue $span"
            else -> "$span overdue"
        }
    }

    fun combineDateAndTime(dateMillis: Long, hourOfDay: Int, minute: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = dateMillis
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun nextEveningMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 19)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis + 60_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    fun tomorrowMorningMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun normalizePhoneNumber(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val prefix = if (trimmed.startsWith("+")) "+" else ""
        val digitsAndSeps = trimmed.removePrefix("+").filter { it.isDigit() }
        return if (digitsAndSeps.isEmpty()) "" else prefix + digitsAndSeps
    }

    fun isValidPhoneNumber(raw: String): Boolean {
        val digits = raw.count { it.isDigit() }
        return digits >= 3
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    private fun isTomorrow(target: Calendar, now: Calendar): Boolean {
        val tomorrow = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        return isSameDay(target, tomorrow)
    }

    private fun isYesterday(target: Calendar, now: Calendar): Boolean {
        val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        return isSameDay(target, yesterday)
    }
}
