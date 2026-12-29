package com.callreminder.app.util

data class ParsedContact(
    val name: String,
    val phoneNumber: String
)

object ContactShareParser {
    private val phoneRegex = Regex("""(\+?\d[\d\s\-()]{2,}\d)""")

    fun parseSharedText(raw: String?): ParsedContact? {
        if (raw.isNullOrBlank()) return null
        val text = raw.trim()

        // Handle tel: URI strings
        if (text.startsWith("tel:", ignoreCase = true)) {
            val number = text.substringAfter(":").substringBefore("?").trim()
            return if (TimeFormatter.isValidPhoneNumber(number)) {
                ParsedContact(name = "", phoneNumber = number)
            } else {
                null
            }
        }

        // Handle basic vCard payloads shared from Google Contacts / Phone
        if (text.contains("BEGIN:VCARD", ignoreCase = true)) {
            return parseVCard(text)
        }

        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val phoneMatch = phoneRegex.find(text) ?: return null
        val phone = phoneMatch.value.trim()
        if (!TimeFormatter.isValidPhoneNumber(phone)) return null

        val nameLine = lines.firstOrNull { line ->
            line != phone && !line.contains(phone) && !line.startsWith("http", ignoreCase = true)
        } ?: text.replace(phone, "").trim().trim(',', '-', ':', '|')

        return ParsedContact(
            name = nameLine.take(60).trim(),
            phoneNumber = phone
        )
    }

    fun parseVCard(vcard: String): ParsedContact? {
        var name = ""
        var phone = ""

        for (rawLine in vcard.lines()) {
            val line = rawLine.trim()
            when {
                line.startsWith("FN:", ignoreCase = true) && name.isEmpty() -> {
                    name = line.substringAfter(":").trim()
                }
                line.startsWith("FN;", ignoreCase = true) && name.isEmpty() -> {
                    name = line.substringAfter(":").trim()
                }
                (line.startsWith("TEL:", ignoreCase = true) || line.startsWith("TEL;", ignoreCase = true)) &&
                    phone.isEmpty() -> {
                    val candidate = line.substringAfter(":").trim()
                    if (TimeFormatter.isValidPhoneNumber(candidate)) {
                        phone = candidate
                    }
                }
            }
        }

        return if (phone.isNotEmpty()) ParsedContact(name = name, phoneNumber = phone) else null
    }
}
