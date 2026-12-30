package ua.corvus.dock.core

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DiagnosticsPermission(
    val title: String,
    val granted: Boolean,
)

data class DiagnosticsFacts(
    val manufacturer: String = "",
    val model: String = "",
    val sdkInt: Int = 0,
    val versionName: String = "",
    val packageName: String = "",
    val accessibilityEnabled: Boolean = false,
    val serviceToggleEnabled: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val permissions: List<DiagnosticsPermission> = emptyList(),
)

object DiagnosticsReport {
    const val MAX_LOG_ENTRIES = 50

    private const val EMPTY_VALUE = "—"
    private const val YES = "так"
    private const val NO = "ні"

    private val timestampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT)
            .withZone(ZoneOffset.UTC)

    fun build(facts: DiagnosticsFacts, entries: List<LocalLogEntry>): String {
        val recent = entries.takeLast(MAX_LOG_ENTRIES)
        val lines = ArrayList<String>()
        lines += "Діагностика CorvusDock"
        lines += "Виробник: ${field(facts.manufacturer)}"
        lines += "Модель: ${field(facts.model)}"
        lines += "Android API: ${facts.sdkInt}"
        lines += "Версія застосунку: ${field(facts.versionName)}"
        lines += "Пакет: ${field(facts.packageName)}"
        lines += "Служба доступності: ${flag(facts.accessibilityEnabled)}"
        lines += "Перемикач M08: ${flag(facts.serviceToggleEnabled)}"
        lines += "Сповіщення: ${flag(facts.notificationsEnabled)}"
        lines += ""
        lines += "Дозволи:"
        if (facts.permissions.isEmpty()) {
            lines += "- $EMPTY_VALUE"
        } else {
            for (permission in facts.permissions) {
                lines += "- ${field(permission.title)}: ${flag(permission.granted)}"
            }
        }
        lines += ""
        lines += "Останні події LocalLog (${recent.size}):"
        if (recent.isEmpty()) {
            lines += "- $EMPTY_VALUE"
        } else {
            for (entry in recent) {
                lines += "${formatUtc(entry.timestampMs)} ${field(entry.source)}: ${field(entry.message)}"
            }
        }
        return lines.joinToString("\n")
    }

    private fun flag(value: Boolean): String = if (value) YES else NO

    private fun field(value: String): String {
        val singleLine = value.replace('\r', ' ').replace('\n', ' ')
        return singleLine.ifBlank { EMPTY_VALUE }
    }

    private fun formatUtc(timestampMs: Long): String {
        return timestampFormatter.format(Instant.ofEpochMilli(timestampMs))
    }
}
