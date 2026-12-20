package com.mymoney.app.domain.calculator

import com.mymoney.app.core.util.DateUtils
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

data class ParsedEventTiming(
    val epochDay: Long,
    val startTimeMinutes: Int?,
    val endTimeMinutes: Int?,
    val timeLabel: String
)

object CalendarNoteParser {

    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val kRegex = Regex("""(\d+(?:[.,]\d+)?)\s*[kK]\b""")
    private val trRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(?:tr|m|M)\b""")
    private val plainThousandsRegex = Regex("""^\s*(\d{2,4})\s*$""")
    private val fullNumberRegex = Regex("""\b(\d{1,3}(?:[.,]\d{3})+|\d{5,9})\b""")
    private val doneRegex = Regex("""\bdone\b""", RegexOption.IGNORE_CASE)

    fun eventToTiming(
        dtStartMillis: Long,
        dtEndMillis: Long?,
        allDay: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ParsedEventTiming {
        return if (allDay) {
            val date = Instant.ofEpochMilli(dtStartMillis).atZone(ZoneOffset.UTC).toLocalDate()
            ParsedEventTiming(
                epochDay = date.toEpochDay(),
                startTimeMinutes = null,
                endTimeMinutes = null,
                timeLabel = "Cả ngày"
            )
        } else {
            val startLdt = LocalDateTime.ofInstant(Instant.ofEpochMilli(dtStartMillis), zoneId)
            val startMins = startLdt.hour * 60 + startLdt.minute
            val endMins = if (dtEndMillis != null && dtEndMillis > dtStartMillis) {
                val endLdt = LocalDateTime.ofInstant(Instant.ofEpochMilli(dtEndMillis), zoneId)
                if (endLdt.toLocalDate() == startLdt.toLocalDate()) {
                    endLdt.hour * 60 + endLdt.minute
                } else {
                    23 * 60 + 59
                }
            } else {
                null
            }
            val label = DateUtils.formatTimeRange(startMins, endMins)
            ParsedEventTiming(
                epochDay = startLdt.toLocalDate().toEpochDay(),
                startTimeMinutes = startMins,
                endTimeMinutes = endMins,
                timeLabel = label
            )
        }
    }

    fun eventToEpochDayAndTime(
        dtStartMillis: Long,
        allDay: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<Long, String> {
        return if (allDay) {
            val date = Instant.ofEpochMilli(dtStartMillis).atZone(ZoneOffset.UTC).toLocalDate()
            date.toEpochDay() to "Cả ngày"
        } else {
            val ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(dtStartMillis), zoneId)
            ldt.toLocalDate().toEpochDay() to ldt.format(timeFormatter)
        }
    }

    fun isDoneEvent(title: String, description: String): Boolean =
        doneRegex.containsMatchIn(title) || doneRegex.containsMatchIn(description)

    fun parseAmountFromNote(title: String, description: String): Long? {
        val descTrim = description.trim()
        if (descTrim.isNotEmpty()) {
            parseFromSingleText(descTrim, allowShortPlain = true)?.let { return it }
        }
        return parseFromSingleText(title.trim(), allowShortPlain = false)
    }

    private fun parseFromSingleText(text: String, allowShortPlain: Boolean): Long? {
        if (text.isEmpty()) return null

        trRegex.find(text)?.let { match ->
            val num = match.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (num != null && num > 0) return kotlin.math.round(num * 1_000_000.0).toLong()
        }
        kRegex.find(text)?.let { match ->
            val num = match.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (num != null && num > 0) return kotlin.math.round(num * 1_000.0).toLong()
        }
        if (allowShortPlain) {
            plainThousandsRegex.find(text)?.let { match ->
                val num = match.groupValues[1].toLongOrNull()
                if (num != null && num in 10L..9999L) return num * 1_000L
            }
        }
        fullNumberRegex.find(text)?.let { match ->
            val digits = match.groupValues[1].replace(".", "").replace(",", "")
            val num = digits.toLongOrNull()
            if (num != null && num >= 1_000L) return num
        }
        return null
    }
}
