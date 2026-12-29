package com.callreminder.app.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.core.content.ContextCompat

enum class RecentCallType(val label: String) {
    MISSED("Missed"),
    INCOMING("Incoming"),
    OUTGOING("Outgoing"),
    OTHER("Call")
}

data class RecentCallEntry(
    val name: String,
    val phoneNumber: String,
    val dateMillis: Long,
    val type: RecentCallType
) {
    val displayName: String
        get() = name.trim().ifEmpty { phoneNumber.trim() }
}

object CallLogHelper {
    fun hasCallLogPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED

    fun hasPhoneStatePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

    fun hasCallPhonePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

    fun getRecentCalls(context: Context, limit: Int = 30): List<RecentCallEntry> {
        if (!hasCallLogPermission(context)) return emptyList()
        val results = mutableListOf<RecentCallEntry>()
        val seenNumbers = mutableSetOf<String>()

        val projection = arrayOf(
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.DATE,
            CallLog.Calls.TYPE
        )

        return try {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)

                while (cursor.moveToNext() && results.size < limit) {
                    val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                    if (number.isEmpty() || !TimeFormatter.isValidPhoneNumber(number)) continue
                    val normalized = TimeFormatter.normalizePhoneNumber(number)
                    if (!seenNumbers.add(normalized)) continue

                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                    val rawType = if (typeIdx >= 0) cursor.getInt(typeIdx) else -1
                    val type = mapCallType(rawType)

                    results.add(
                        RecentCallEntry(
                            name = name,
                            phoneNumber = number,
                            dateMillis = date,
                            type = type
                        )
                    )
                }
            }
            results
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getLatestCall(context: Context): RecentCallEntry? {
        if (!hasCallLogPermission(context)) return null
        val projection = arrayOf(
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.DATE,
            CallLog.Calls.TYPE
        )
        return try {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)

                val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                if (number.isEmpty() || !TimeFormatter.isValidPhoneNumber(number)) return@use null

                RecentCallEntry(
                    name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else "",
                    phoneNumber = number,
                    dateMillis = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L,
                    type = mapCallType(if (typeIdx >= 0) cursor.getInt(typeIdx) else -1)
                )
            }
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun mapCallType(rawType: Int): RecentCallType = when (rawType) {
        CallLog.Calls.MISSED_TYPE,
        CallLog.Calls.REJECTED_TYPE -> RecentCallType.MISSED
        CallLog.Calls.INCOMING_TYPE -> RecentCallType.INCOMING
        CallLog.Calls.OUTGOING_TYPE -> RecentCallType.OUTGOING
        else -> RecentCallType.OTHER
    }
}
