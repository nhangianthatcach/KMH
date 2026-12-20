package com.mymoney.app.domain.calculator

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CalendarNoteParserTest {

    @Test
    fun `parses amounts from calendar event descriptions accurately`() {
        assertEquals(500_000L, CalendarNoteParser.parseAmountFromNote("aeon HD", "500k"))
        assertEquals(500_000L, CalendarNoteParser.parseAmountFromNote("aeon HD", "500"))
        assertEquals(1_500_000L, CalendarNoteParser.parseAmountFromNote("Show", "1.5tr"))
        assertEquals(250_000L, CalendarNoteParser.parseAmountFromNote("Mua đồ", "250.000"))
        assertNull(CalendarNoteParser.parseAmountFromNote("Hà Thu", ""))
        assertNull(CalendarNoteParser.parseAmountFromNote("Trap", "Done"))
    }

    @Test
    fun `detects done status and converts timed vs allDay timestamps cleanly`() {
        assertTrue(CalendarNoteParser.isDoneEvent("Chị Thảo Done", ""))
        assertTrue(CalendarNoteParser.isDoneEvent("cắm hoa ( Done )", ""))
        assertTrue(CalendarNoteParser.isDoneEvent("Trap", "Done"))
        assertFalse(CalendarNoteParser.isDoneEvent("Hà Thu", ""))

        // 2026-12-04 08:00 +07:00
        val (day1, time1) = CalendarNoteParser.eventToEpochDayAndTime(
            dtStartMillis = 1796346000000L,
            allDay = false,
            zoneId = ZoneId.of("Asia/Ho_Chi_Minh")
        )
        assertEquals(LocalDate.of(2026, 12, 4).toEpochDay(), day1)
        assertEquals("08:00", time1)

        // All-day event UTC midnight 2026-11-12
        val (day2, time2) = CalendarNoteParser.eventToEpochDayAndTime(
            dtStartMillis = 1794441600000L,
            allDay = true,
            zoneId = ZoneId.of("Asia/Ho_Chi_Minh")
        )
        assertEquals(LocalDate.of(2026, 11, 12).toEpochDay(), day2)
        assertEquals("Cả ngày", time2)

        // Start & end time range extraction (2026-12-04 08:00 - 22:00)
        val timing = CalendarNoteParser.eventToTiming(
            dtStartMillis = 1796346000000L,
            dtEndMillis = 1796396400000L,
            allDay = false,
            zoneId = ZoneId.of("Asia/Ho_Chi_Minh")
        )
        assertEquals(8 * 60, timing.startTimeMinutes)
        assertEquals(22 * 60, timing.endTimeMinutes)
        assertEquals("08:00 - 22:00", timing.timeLabel)
    }
}
