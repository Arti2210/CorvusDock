package ua.corvus.dock.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class LocalLogEntry(
    val timestampMs: Long,
    val source: String,
    val message: String,
)

object LocalLog {
    private const val MAX_ENTRIES = 200
    private val entries = ArrayDeque<LocalLogEntry>()
    private val revisions = MutableStateFlow(0)

    val changes: StateFlow<Int> get() = revisions

    @Synchronized
    fun record(source: String, message: String, timestampMs: Long = System.currentTimeMillis()) {
        if (entries.size >= MAX_ENTRIES) entries.removeFirst()
        entries.addLast(LocalLogEntry(timestampMs, source, message))
        revisions.value += 1
    }

    fun error(source: String, hook: String, throwable: Throwable) {
        record(source, "$hook: ${throwable::class.java.simpleName}")
    }

    @Synchronized
    fun snapshot(): List<LocalLogEntry> = entries.toList()

    @Synchronized
    fun clear() {
        entries.clear()
        revisions.value += 1
    }
}
