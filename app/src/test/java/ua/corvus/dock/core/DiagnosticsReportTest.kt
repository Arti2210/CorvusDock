package ua.corvus.dock.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

class DiagnosticsReportTest {

    private val baseFacts = DiagnosticsFacts(
        manufacturer = "Xiaomi",
        model = "14T Pro",
        sdkInt = 36,
        versionName = "0.2.0",
        packageName = "ua.corvus.dock",
        accessibilityEnabled = true,
        serviceToggleEnabled = true,
        notificationsEnabled = false,
        permissions = listOf(
            DiagnosticsPermission("Служба доступності", true),
            DiagnosticsPermission("Сповіщення", false),
        ),
    )

    @Test
    fun deterministicOutputForFakeFacts() {
        val entries = listOf(
            LocalLogEntry(0L, "m08", "start"),
        )
        val expected = listOf(
            "Діагностика CorvusDock",
            "Виробник: Xiaomi",
            "Модель: 14T Pro",
            "Android API: 36",
            "Версія застосунку: 0.2.0",
            "Пакет: ua.corvus.dock",
            "Служба доступності: так",
            "Перемикач M08: так",
            "Сповіщення: ні",
            "",
            "Дозволи:",
            "- Служба доступності: так",
            "- Сповіщення: ні",
            "",
            "Останні події LocalLog (1):",
            "1970-01-01T00:00:00.000Z m08: start",
        ).joinToString("\n")

        val first = DiagnosticsReport.build(baseFacts, entries)
        val second = DiagnosticsReport.build(baseFacts, entries)
        assertEquals(expected, first)
        assertEquals(first, second)
    }

    @Test
    fun outputIsIndependentOfLocaleAndTimeZone() {
        val entries = listOf(LocalLogEntry(1700000000000L, "svc", "event"))
        val originalLocale = Locale.getDefault()
        val originalZone = TimeZone.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ru-RU"))
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            val first = DiagnosticsReport.build(baseFacts, entries)

            Locale.setDefault(Locale.forLanguageTag("en-US"))
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
            val second = DiagnosticsReport.build(baseFacts, entries)

            assertEquals(first, second)
            assertTrue(first.contains("2023-11-14T22:13:20.000Z svc: event"))
        } finally {
            Locale.setDefault(originalLocale)
            TimeZone.setDefault(originalZone)
        }
    }

    @Test
    fun logIsTrimmedToLastFiftyEntries() {
        val entries = (0 until 60).map { index ->
            LocalLogEntry(index * 1000L, "s", "m$index")
        }

        val report = DiagnosticsReport.build(baseFacts, entries)
        val logLines = report.lines().filter { it.contains(" s: m") }

        assertEquals(DiagnosticsReport.MAX_LOG_ENTRIES, logLines.size)
        assertFalse(logLines.any { it.endsWith("s: m9") })
        assertTrue(logLines.first().endsWith("s: m10"))
        assertTrue(logLines.last().endsWith("s: m59"))
        assertTrue(report.contains("Останні події LocalLog (50):"))
    }

    @Test
    fun emptyLogDoesNotBreakFormat() {
        val report = DiagnosticsReport.build(baseFacts, emptyList())
        assertTrue(report.contains("Останні події LocalLog (0):"))
        assertTrue(report.lines().last() == "- —")
    }

    @Test
    fun emptyFieldsDoNotBreakFormat() {
        val report = DiagnosticsReport.build(DiagnosticsFacts(), emptyList())
        assertTrue(report.contains("Виробник: —"))
        assertTrue(report.contains("Модель: —"))
        assertTrue(report.contains("Android API: 0"))
        assertTrue(report.contains("Версія застосунку: —"))
        assertTrue(report.contains("Пакет: —"))
        assertTrue(report.contains("Служба доступності: ні"))
        assertTrue(report.contains("Дозволи:\n- —"))
        assertTrue(report.contains("Останні події LocalLog (0):"))
    }

    @Test
    fun emptyLogEntryFieldsAreSanitized() {
        val entries = listOf(LocalLogEntry(1000L, "", "line1\nline2"))
        val report = DiagnosticsReport.build(baseFacts, entries)
        assertTrue(report.contains("1970-01-01T00:00:01.000Z —: line1 line2"))
    }
}
