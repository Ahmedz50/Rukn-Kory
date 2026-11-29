package com.example.domain.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object DateTimeUtils {
    private val arabicLocale = Locale.forLanguageTag("ar")
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.US)
    private val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a", arabicLocale)
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd - hh:mm a", arabicLocale)
    private val backupFileDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm", Locale.US)

    fun zone(): ZoneId = ZoneId.systemDefault()

    fun formatDate(millis: Long): String {
        val ldt = Instant.ofEpochMilli(millis).atZone(zone()).toLocalDate()
        return ldt.format(dateFormatter)
    }

    fun formatTime(millis: Long): String {
        val ldt = Instant.ofEpochMilli(millis).atZone(zone()).toLocalTime()
        return ldt.format(timeFormatter)
    }

    fun formatDateTime(millis: Long): String {
        val ldt = Instant.ofEpochMilli(millis).atZone(zone()).toLocalDateTime()
        return ldt.format(dateTimeFormatter)
    }

    fun formatBackupFileTimestamp(millis: Long): String {
        val ldt = Instant.ofEpochMilli(millis).atZone(zone()).toLocalDateTime()
        return ldt.format(backupFileDateFormatter)
    }

    fun toLocalDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone()).toLocalDate()

    fun toLocalTime(millis: Long): LocalTime =
        Instant.ofEpochMilli(millis).atZone(zone()).toLocalTime()

    fun combineDateAndTime(date: LocalDate, time: LocalTime): Long {
        return LocalDateTime.of(date, time).atZone(zone()).toInstant().toEpochMilli()
    }

    fun startOfDay(date: LocalDate = LocalDate.now()): Long =
        date.atStartOfDay(zone()).toInstant().toEpochMilli()

    fun endOfDay(date: LocalDate = LocalDate.now()): Long =
        date.atTime(LocalTime.MAX).atZone(zone()).toInstant().toEpochMilli()

    fun startOfCurrentWeek(today: LocalDate = LocalDate.now()): Long {
        // Saturday is typical start of business week in Sudan/Arab region
        val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY))
        return startOfDay(start)
    }

    fun startOfCurrentMonth(today: LocalDate = LocalDate.now()): Long {
        val start = today.withDayOfMonth(1)
        return startOfDay(start)
    }
}
