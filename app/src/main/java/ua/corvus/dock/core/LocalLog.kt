package ua.corvus.dock.core

data class LocalLogEntry(
    val timestampMs: Long,
    val source: String,
    val message: String,
)

object LocalLog {
    private const val MAX_ENTRIES = 200
    private val entries = ArrayDeque<LocalLogEntry>()

    @Synchronized
    fun record(source: String, message: String, timestampMs: Long = System.currentTimeMillis()) {
        if (entries.size >= MAX_ENTRIES) entries.removeFirst()
        entries.addLast(LocalLogEntry(timestampMs, source, message))
    }

    fun error(source: String, hook: String, throwable: Throwable) {
        record(source, "$hook: ${throwable::class.java.simpleName}")
    }

    @Synchronized
    fun snapshot(): List<LocalLogEntry> = entries.toList()

    @Synchronized
    fun clear() {
        entries.clear()
    }
}
