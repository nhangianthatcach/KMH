package com.mymoney.app.core.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

object DateUtils {
    private val viZone: ZoneId
        get() = ZoneId.systemDefault()

    private val fullDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd/MM")
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
    private val monthYearSlashFormatter = DateTimeFormatter.ofPattern("yyyy/MM")

    fun todayEpochDay(zoneId: ZoneId = viZone): Long = LocalDate.now(zoneId).toEpochDay()

    fun nowMillis(): Long = Instant.now().toEpochMilli()

    fun toLocalDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    fun toYearMonth(epochDay: Long): YearMonth {
        val d = LocalDate.ofEpochDay(epochDay)
        return YearMonth.of(d.year, d.month)
    }

    fun formatDate(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(fullDateFormatter)

    fun formatShortDate(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(shortDateFormatter)

    fun formatDateTime(epochMillis: Long, zoneId: ZoneId = viZone): String =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), zoneId).format(dateTimeFormatter)

    fun formatMinutesOfDay(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 23 * 60 + 59)
        return String.format("%02d:%02d", clamped / 60, clamped % 60)
    }

    fun formatTimeRange(startMinutes: Int?, endMinutes: Int?): String {
        return when {
            startMinutes != null && endMinutes != null ->
                "${formatMinutesOfDay(startMinutes)} - ${formatMinutesOfDay(endMinutes)}"
            startMinutes != null -> formatMinutesOfDay(startMinutes)
            endMinutes != null -> "Đến ${formatMinutesOfDay(endMinutes)}"
            else -> ""
        }
    }

    fun formatHeaderYearMonth(yearMonth: YearMonth): String =
        yearMonth.atDay(1).format(monthYearSlashFormatter)

    fun formatVietnameseMonthYear(yearMonth: YearMonth): String =
        "Tháng ${yearMonth.monthValue}/${yearMonth.year}"

    fun formatDayOfWeekShortVi(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "T2"
        DayOfWeek.TUESDAY -> "T3"
        DayOfWeek.WEDNESDAY -> "T4"
        DayOfWeek.THURSDAY -> "T5"
        DayOfWeek.FRIDAY -> "T6"
        DayOfWeek.SATURDAY -> "T7"
        DayOfWeek.SUNDAY -> "CN"
    }

    fun formatDayOfWeekFullVi(epochDay: Long): String = when (toLocalDate(epochDay).dayOfWeek) {
        DayOfWeek.MONDAY -> "Thứ Hai"
        DayOfWeek.TUESDAY -> "Thứ Ba"
        DayOfWeek.WEDNESDAY -> "Thứ Tư"
        DayOfWeek.THURSDAY -> "Thứ Năm"
        DayOfWeek.FRIDAY -> "Thứ Sáu"
        DayOfWeek.SATURDAY -> "Thứ Bảy"
        DayOfWeek.SUNDAY -> "Chủ Nhật"
    }

    fun formatRelativeDayLabel(selectedEpochDay: Long, todayEpochDay: Long = todayEpochDay()): String {
        val diff = ChronoUnit.DAYS.between(LocalDate.ofEpochDay(todayEpochDay), LocalDate.ofEpochDay(selectedEpochDay))
        return when {
            diff == 0L -> "Hôm nay"
            diff == -1L -> "Hôm qua"
            diff == 1L -> "Ngày mai"
            diff < 0L -> "${-diff} ngày trước"
            else -> "$diff ngày nữa"
        }
    }

    fun monthStartEpochDay(yearMonth: YearMonth): Long = yearMonth.atDay(1).toEpochDay()

    fun monthEndEpochDay(yearMonth: YearMonth): Long = yearMonth.atEndOfMonth().toEpochDay()

    fun weekRange(anchorEpochDay: Long, firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): Pair<Long, Long> {
        val date = LocalDate.ofEpochDay(anchorEpochDay)
        val start = date.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
        val end = start.plusDays(6)
        return start.toEpochDay() to end.toEpochDay()
    }

    fun quarterRange(year: Int, quarter: Int): Pair<Long, Long> {
        val q = quarter.coerceIn(1, 4)
        val startMonth = (q - 1) * 3 + 1
        val start = LocalDate.of(year, startMonth, 1)
        val end = YearMonth.of(year, startMonth + 2).atEndOfMonth()
        return start.toEpochDay() to end.toEpochDay()
    }

    fun yearRange(year: Int): Pair<Long, Long> =
        LocalDate.of(year, 1, 1).toEpochDay() to LocalDate.of(year, 12, 31).toEpochDay()

    /**
     * Generates a 42-cell (6 weeks x 7 days) or 35-cell grid matching Xiaomi Calendar's clean month grid.
     */
    fun buildMonthCalendarCells(
        yearMonth: YearMonth,
        firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY
    ): List<Long> {
        val firstOfMonth = yearMonth.atDay(1)
        val lastOfMonth = yearMonth.atEndOfMonth()
        val gridStart = firstOfMonth.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
        val daysToEnd = ChronoUnit.DAYS.between(gridStart, lastOfMonth).toInt() + 1
        val rows = ((daysToEnd + 6) / 7).coerceAtLeast(5)
        val totalCells = rows * 7
        return (0 until totalCells).map { offset ->
            gridStart.plusDays(offset.toLong()).toEpochDay()
        }
    }

    fun orderedDaysOfWeek(firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): List<DayOfWeek> {
        val all = DayOfWeek.entries
        val startIdx = all.indexOf(firstDayOfWeek)
        return (0 until 7).map { i -> all[(startIdx + i) % 7] }
    }

    fun yearMonthKey(yearMonth: YearMonth): String =
        String.format("%04d-%02d", yearMonth.year, yearMonth.monthValue)

    fun parseYearMonthKey(key: String): YearMonth {
        val parts = key.split("-")
        return YearMonth.of(parts[0].toInt(), parts[1].toInt())
    }
}
