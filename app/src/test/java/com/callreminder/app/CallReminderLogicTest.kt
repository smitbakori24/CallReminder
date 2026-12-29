package com.callreminder.app

import com.callreminder.app.data.CallReminder
import com.callreminder.app.data.RepeatRule
import com.callreminder.app.util.TimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CallReminderLogicTest {

    @Test
    fun initials_handlesFullSingleAndPhoneOnlyNames() {
        val full = CallReminder(contactName = "Aarav Sharma", phoneNumber = "+91 9876543210", scheduledTimeMillis = 0L)
        assertEquals("AS", full.initials)

        val single = CallReminder(contactName = "Mom", phoneNumber = "555-1234", scheduledTimeMillis = 0L)
        assertEquals("MO", single.initials)

        val blankName = CallReminder(contactName = "  ", phoneNumber = "+1 555-0199", scheduledTimeMillis = 0L)
        assertEquals("99", blankName.initials)
        assertEquals("+1 555-0199", blankName.displayName)
    }

    @Test
    fun nextOccurrence_advancesDailyAndWeekly() {
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 29, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val oneTime = CallReminder(
            contactName = "Alice",
            phoneNumber = "555-0100",
            scheduledTimeMillis = base,
            repeatRule = RepeatRule.NONE
        )
        assertNull(oneTime.nextOccurrenceAfter(base))

        val daily = oneTime.copy(repeatRule = RepeatRule.DAILY)
        val nextDay = daily.nextOccurrenceAfter(base)
        assertNotNull(nextDay)
        val nextDayCal = Calendar.getInstance().apply { timeInMillis = nextDay!! }
        assertEquals(30, nextDayCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(10, nextDayCal.get(Calendar.HOUR_OF_DAY))

        val weekly = oneTime.copy(repeatRule = RepeatRule.WEEKLY)
        val nextWeek = weekly.nextOccurrenceAfter(base + 24L * 60 * 60 * 1000)
        assertNotNull(nextWeek)
        assertEquals(base + 7L * 24 * 60 * 60 * 1000, nextWeek)
    }

    @Test
    fun relativeCountdown_formatsFutureAndOverdueCleanly() {
        val now = 1_700_000_000_000L
        assertEquals("In 15m", TimeFormatter.formatRelativeCountdown(now + 15 * 60_000L, now))
        assertEquals("In 2h 30m", TimeFormatter.formatRelativeCountdown(now + 150 * 60_000L, now))
        assertEquals("In 1d 2h", TimeFormatter.formatRelativeCountdown(now + 26 * 60 * 60_000L, now))
        assertEquals("10m overdue", TimeFormatter.formatRelativeCountdown(now - 10 * 60_000L, now))
    }

    @Test
    fun phoneValidation_andNormalization_workCorrectly() {
        assertTrue(TimeFormatter.isValidPhoneNumber("+91 98765 43210"))
        assertTrue(TimeFormatter.isValidPhoneNumber("100"))
        assertFalse(TimeFormatter.isValidPhoneNumber("ab"))
        assertFalse(TimeFormatter.isValidPhoneNumber(""))
        assertEquals("+919876543210", TimeFormatter.normalizePhoneNumber("+91 (98765) 43210"))
        assertEquals("5550199", TimeFormatter.normalizePhoneNumber("555-0199"))
    }

    @Test
    fun combineDateAndTime_zeroesSecondsAndMillis() {
        val dateCal = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 5, 14, 42, 37)
            set(Calendar.MILLISECOND, 555)
        }
        val combined = TimeFormatter.combineDateAndTime(dateCal.timeInMillis, 9, 15)
        val result = Calendar.getInstance().apply { timeInMillis = combined }
        assertEquals(2027, result.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, result.get(Calendar.MONTH))
        assertEquals(5, result.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, result.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, result.get(Calendar.MINUTE))
        assertEquals(0, result.get(Calendar.SECOND))
        assertEquals(0, result.get(Calendar.MILLISECOND))
    }

    @Test
    fun contactShareParser_parsesTelUriPlainTextAndVCard() {
        val tel = com.callreminder.app.util.ContactShareParser.parseSharedText("tel:+919876543210")
        assertNotNull(tel)
        assertEquals("", tel!!.name)
        assertEquals("+919876543210", tel.phoneNumber)

        val plain = com.callreminder.app.util.ContactShareParser.parseSharedText("Dr. Patel\n+91 98765 43210")
        assertNotNull(plain)
        assertEquals("Dr. Patel", plain!!.name)
        assertEquals("+91 98765 43210", plain.phoneNumber)

        val vcard = """
            BEGIN:VCARD
            VERSION:3.0
            FN:Mom
            TEL;TYPE=CELL:+91 91234 56789
            END:VCARD
        """.trimIndent()
        val card = com.callreminder.app.util.ContactShareParser.parseSharedText(vcard)
        assertNotNull(card)
        assertEquals("Mom", card!!.name)
        assertEquals("+91 91234 56789", card.phoneNumber)

        assertNull(com.callreminder.app.util.ContactShareParser.parseSharedText("no phone number here"))
    }
}
