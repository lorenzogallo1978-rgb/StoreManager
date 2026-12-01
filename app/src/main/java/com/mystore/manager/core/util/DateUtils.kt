package com.mystore.manager.core.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * معالج التواريخ. يعتمد java.time (يعمل على أندرويد 7 بفضل Desugaring المفعّل في Gradle).
 */
object DateUtils {

    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.US)
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd hh:mm a", Locale.US)
    private val timeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)
    private val fileNameFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.US)

    fun now(): Long = System.currentTimeMillis()

    private fun toLocalDate(timestamp: Long): LocalDate =
        Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()

    private fun startOf(date: LocalDate): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    private fun endOf(date: LocalDate): Long =
        date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

    fun formatDate(timestamp: Long): String =
        Instant.ofEpochMilli(timestamp).atZone(zone).format(dateFormatter)

    fun formatDateTime(timestamp: Long): String =
        Instant.ofEpochMilli(timestamp).atZone(zone).format(dateTimeFormatter)

    fun formatTimeOnly(timestamp: Long): String =
        Instant.ofEpochMilli(timestamp).atZone(zone).format(timeFormatter)

    fun formatForFileName(timestamp: Long = now()): String =
        Instant.ofEpochMilli(timestamp).atZone(zone).format(fileNameFormatter)

    fun startOfDay(timestamp: Long = now()): Long = startOf(toLocalDate(timestamp))
    fun endOfDay(timestamp: Long = now()): Long = endOf(toLocalDate(timestamp))

    fun startOfWeek(timestamp: Long = now()): Long {
        var date = toLocalDate(timestamp)
        while (date.dayOfWeek != DayOfWeek.SATURDAY) date = date.minusDays(1)
        return startOf(date)
    }

    fun endOfWeek(timestamp: Long = now()): Long {
        var date = toLocalDate(timestamp)
        while (date.dayOfWeek != DayOfWeek.FRIDAY) date = date.plusDays(1)
        return endOf(date)
    }

    fun startOfMonth(timestamp: Long = now()): Long = startOf(toLocalDate(timestamp).withDayOfMonth(1))

    fun endOfMonth(timestamp: Long = now()): Long {
        val date = toLocalDate(timestamp)
        return endOf(date.withDayOfMonth(date.lengthOfMonth()))
    }

    fun startOfYear(timestamp: Long = now()): Long = startOf(toLocalDate(timestamp).withDayOfYear(1))

    fun endOfYear(timestamp: Long = now()): Long {
        val date = toLocalDate(timestamp)
        return endOf(date.withDayOfYear(date.lengthOfYear()))
    }

    fun daysBetween(from: Long, to: Long): Long {
        val a = toLocalDate(from)
        val b = toLocalDate(to)
        return java.time.temporal.ChronoUnit.DAYS.between(a, b)
    }

    fun plusDays(timestamp: Long, days: Long): Long = timestamp + days * 24L * 60L * 60L * 1000L
}
