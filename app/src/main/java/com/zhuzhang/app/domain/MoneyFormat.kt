package com.zhuzhang.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object MoneyFormat {
    private val usSymbols = DecimalFormatSymbols(Locale.US)

    // ThreadLocal DecimalFormats guarantee full thread-safety across UI main thread,
    // Dispatchers.Default (long-image renderer), and Dispatchers.IO (Excel exporter).
    private val integerFormatter = ThreadLocal.withInitial { DecimalFormat("#,##0", usSymbols) }
    private val decimalFormatter = ThreadLocal.withInitial { DecimalFormat("#,##0.00", usSymbols) }
    private val compactDecimalFormatter = ThreadLocal.withInitial { DecimalFormat("#,##0.##", usSymbols) }

    /**
     * Parses a user-entered yuan string (e.g., "15000", "328.5", "1,200.50") into fen (Long).
     * Returns null if invalid or negative.
     */
    fun parseYuanToFen(input: String): Long? {
        val cleaned = input.trim().replace(",", "").replace("¥", "").replace("￥", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO) return null
            bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Converts fen to an editable decimal string (no thousand separators), e.g., 1500000 -> "15000", 12550 -> "125.5".
     */
    fun fenToEditString(fen: Long): String {
        val yuan = BigDecimal(fen).divide(BigDecimal(100), 2, RoundingMode.HALF_UP)
        return yuan.stripTrailingZeros().toPlainString()
    }

    /**
     * Formats fen for UI display, e.g., 1500000 -> "¥15,000", 12550 -> "¥125.50", -5000 -> "-¥50".
     */
    fun formatYuan(fen: Long, showSymbol: Boolean = true, alwaysShowCents: Boolean = false): String {
        val sign = if (fen < 0) "-" else ""
        val absFen = abs(fen)
        val yuanDouble = absFen / 100.0
        val numStr = when {
            alwaysShowCents -> decimalFormatter.get()!!.format(yuanDouble)
            absFen % 100L == 0L -> integerFormatter.get()!!.format(absFen / 100L)
            else -> decimalFormatter.get()!!.format(yuanDouble)
        }
        val sym = if (showSymbol) "¥" else ""
        return "$sign$sym$numStr"
    }

    /**
     * Compact format for tight chart labels, e.g., 15000000 -> "¥15万", 650000 -> "¥6,500".
     */
    fun formatCompact(fen: Long): String {
        val sign = if (fen < 0) "-" else ""
        val absFen = abs(fen)
        val yuan = absFen / 100.0
        return if (yuan >= 10000.0) {
            "$sign¥${compactDecimalFormatter.get()!!.format(yuan / 10000.0)}万"
        } else {
            formatYuan(fen)
        }
    }
}

object DateFormatters {
    private val ymd = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val md = DateTimeFormatter.ofPattern("M月d日")
    private val ym = DateTimeFormatter.ofPattern("yyyy年M月")
    private val ymdCn = DateTimeFormatter.ofPattern("yyyy年M月d日")
    private val fileStamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")

    private fun currentZone(): ZoneId = ZoneId.systemDefault()

    fun formatDate(epochMillis: Long, zone: ZoneId = currentZone()): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate().format(ymd)
    }

    fun formatMonthDay(epochMillis: Long, zone: ZoneId = currentZone()): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate().format(md)
    }

    fun formatDateCn(epochMillis: Long, zone: ZoneId = currentZone()): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate().format(ymdCn)
    }

    fun formatYearMonth(ymValue: YearMonth): String = ymValue.format(ym)

    fun toYearMonth(epochMillis: Long, zone: ZoneId = currentZone()): YearMonth {
        val ld = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
        return YearMonth.of(ld.year, ld.month)
    }

    fun localDateToMillis(date: LocalDate, zone: ZoneId = currentZone()): Long {
        return date.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun millisToLocalDate(epochMillis: Long, zone: ZoneId = currentZone()): LocalDate {
        return Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
    }

    /**
     * Converts a local epoch timestamp to UTC midnight millis expected by Material3 DatePickerState.
     * Prevents off-by-one-day bugs during early morning hours (e.g., 00:00-08:00 in UTC+8).
     */
    fun localMillisToUtcPickerMillis(localEpochMillis: Long, zone: ZoneId = currentZone()): Long {
        val localDate = Instant.ofEpochMilli(localEpochMillis).atZone(zone).toLocalDate()
        return localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    /**
     * Converts Material3 DatePickerState UTC midnight millis back into local start-of-day epoch millis.
     */
    fun utcPickerMillisToLocalMillis(utcPickerMillis: Long, zone: ZoneId = currentZone()): Long {
        val pickedDate = Instant.ofEpochMilli(utcPickerMillis).atZone(ZoneOffset.UTC).toLocalDate()
        return pickedDate.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun formatFileTimestamp(epochMillis: Long = System.currentTimeMillis(), zone: ZoneId = currentZone()): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDateTime().format(fileStamp)
    }
}
