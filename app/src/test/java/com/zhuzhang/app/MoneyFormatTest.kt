package com.zhuzhang.app

import com.zhuzhang.app.domain.DateFormatters
import com.zhuzhang.app.domain.MoneyFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class MoneyFormatTest {

    @Test
    fun parseYuanToFenHandlesVariousFormats() {
        assertEquals(1500000L, MoneyFormat.parseYuanToFen("15000"))
        assertEquals(1500050L, MoneyFormat.parseYuanToFen("15,000.5"))
        assertEquals(12345L, MoneyFormat.parseYuanToFen("¥123.45"))
        assertEquals(0L, MoneyFormat.parseYuanToFen("0"))
        assertNull(MoneyFormat.parseYuanToFen("-100"))
        assertNull(MoneyFormat.parseYuanToFen(""))
        assertNull(MoneyFormat.parseYuanToFen("abc"))
    }

    @Test
    fun formatYuanDisplaysCleanNumbers() {
        assertEquals("¥15,000", MoneyFormat.formatYuan(1500000L))
        assertEquals("¥125.50", MoneyFormat.formatYuan(12550L))
        assertEquals("-¥8,000", MoneyFormat.formatYuan(-800000L))
        assertEquals("¥15万", MoneyFormat.formatCompact(15000000L))
        assertEquals("¥6,500", MoneyFormat.formatCompact(650000L))
        assertEquals("125.5", MoneyFormat.fenToEditString(12550L))
        assertEquals("15000", MoneyFormat.fenToEditString(1500000L))
    }

    @Test
    fun datePickerUtcConversionDoesNotShiftDayInEarlyMorningUtcPlus8() {
        // 2026-12-08 02:30 Asia/Shanghai == 2026-12-07 18:30 UTC
        val shanghai = ZoneId.of("Asia/Shanghai")
        val earlyMorningMillis = LocalDateTime.of(2026, 12, 8, 2, 30)
            .atZone(shanghai)
            .toInstant()
            .toEpochMilli()

        val utcPickerMillis = DateFormatters.localMillisToUtcPickerMillis(earlyMorningMillis, shanghai)
        val roundTrippedLocalMillis = DateFormatters.utcPickerMillisToLocalMillis(utcPickerMillis, shanghai)

        assertEquals(LocalDate.of(2026, 12, 8), DateFormatters.millisToLocalDate(roundTrippedLocalMillis, shanghai))
        assertEquals("2026-12-08", DateFormatters.formatDate(roundTrippedLocalMillis, shanghai))
    }

    @Test
    fun moneyFormatIsThreadSafeUnderConcurrentAccess() {
        val pool = Executors.newFixedThreadPool(8)
        try {
            val tasks = (1..8).map {
                Callable {
                    repeat(500) { i ->
                        val fen = (i + 1) * 12345L
                        val expected = MoneyFormat.formatYuan(fen)
                        if (expected.isEmpty()) error("Empty format")
                    }
                    true
                }
            }
            val results = pool.invokeAll(tasks).map { it.get() }
            assertEquals(8, results.count { it })
        } finally {
            pool.shutdownNow()
        }
    }
}
