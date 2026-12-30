package ua.corvus.dock.feature.clearbg

data class CalPoint(
    val fx: Float,
    val fy: Float,
)

data class ClearCalibration(
    val portrait: CalPoint? = null,
    val landscape: CalPoint? = null,
) {
    fun forOrientation(isLandscape: Boolean): CalPoint? {
        return if (isLandscape) landscape else portrait
    }
}

enum class MatchPriority(val rank: Int) {
    UK(0),
    EN(1),
    RU(2),
    EXISTING(3),
}

data class Match(
    val normalized: String,
    val priority: MatchPriority,
    val exact: Boolean,
) {
    val score: Int
        get() = (if (exact) 0 else PARTIAL_SCORE_OFFSET) + priority.rank

    private companion object {
        const val PARTIAL_SCORE_OFFSET = 100
    }
}

object ClearBackgroundLogic {
    const val TIMEOUT_MS = 2000L
    const val MAX_SCANNED_NODES = 800

    private val VIEW_ID_NAMES = listOf(
        "clearAnimView",
        "clear_all",
        "clear_all_button",
        "clear_all_btn",
        "clear_all_apps",
        "clear_all_recents",
        "clear_all_task",
        "clean_all",
        "clean_all_button",
        "close_all",
        "close_all_button",
        "recent_clear_all",
        "recent_clear_all_button",
        "recents_clear_all",
        "recents_clear_all_button",
        "recents_clear_all_btn",
        "recents_view_clear_all",
    )

    private val EXACT_DESCRIPTIONS: Map<MatchPriority, Set<String>> = mapOf(
        MatchPriority.UK to setOf(
            "очистити все",
            "очистити всі",
            "закрити все",
            "закрити всі",
            "очистити пам'ять",
            "очистити оперативну пам'ять",
        ),
        MatchPriority.EN to setOf(
            "clear all",
            "clean all",
            "close all",
            "clear memory",
            "free up memory",
            "close all apps",
            "clear all apps",
            "clean memory",
        ),
        MatchPriority.RU to setOf(
            "очистить все",
            "очистить всё",
            "закрыть все",
            "закрыть всё",
            "очистить память",
            "очистить оперативную память",
            "закрыть все приложения",
            "очистить озу",
        ),
        MatchPriority.EXISTING to setOf(
            "×",
            "✕",
            "✖",
            "x",
            "х",
            "清理",
            "清除",
            "全部清除",
        ),
    )

    private val DESCRIPTION_PARTS: Map<MatchPriority, List<String>> = mapOf(
        MatchPriority.UK to listOf(
            "очистити все",
            "очистити всі",
            "очистити пам",
            "очистити оперативну",
            "закрити все",
            "закрити всі",
        ),
        MatchPriority.EN to listOf(
            "clear all",
            "clean all",
            "close all",
            "clear memory",
            "free up memory",
            "close all apps",
            "clear all apps",
        ),
        MatchPriority.RU to listOf(
            "очистить все",
            "очистить всё",
            "очистить пам",
            "очистить оперативную",
            "закрыть все",
            "закрыть всё",
            "закрыть все приложения",
            "очистить озу",
        ),
        MatchPriority.EXISTING to listOf(
            "全部清除",
            "清理全部",
        ),
    )

    fun normalizeDescription(description: String?): String {
        if (description.isNullOrEmpty()) return ""
        val builder = StringBuilder(description.length)
        var pendingSpace = false
        for (raw in description) {
            val mapped = when (raw) {
                '\u00A0', '\u2007', '\u202F', '\u200B', '\uFEFF' -> ' '
                '\u2010', '\u2011', '\u2012', '\u2013', '\u2014', '\u2015',
                '\u2212', '\uFE58', '\uFE63', '\uFF0D', '-' -> ' '
                '\u2018', '\u2019', '\u02BC', '\u2032' -> '\''
                else -> raw
            }
            if (mapped == ' ' || mapped.isWhitespace()) {
                if (builder.isNotEmpty()) pendingSpace = true
            } else {
                if (pendingSpace) {
                    builder.append(' ')
                    pendingSpace = false
                }
                builder.append(mapped.lowercaseChar())
            }
        }
        return builder.toString()
    }

    fun match(text: String?): Match? {
        val normalized = normalizeDescription(text)
        if (normalized.isEmpty()) return null
        for (priority in MatchPriority.entries) {
            val exact = EXACT_DESCRIPTIONS[priority].orEmpty()
            if (normalized in exact) return Match(normalized, priority, exact = true)
            val parts = DESCRIPTION_PARTS[priority].orEmpty()
            if (parts.any { normalized.contains(it) }) {
                return Match(normalized, priority, exact = false)
            }
        }
        return null
    }

    fun bestScore(matches: List<Match>): Int? = matches.minOfOrNull { it.score }

    fun selectBest(matches: List<Match>): Match? {
        val best = bestScore(matches) ?: return null
        return matches.filter { it.score == best }.singleOrNull()
    }

    fun sanitizePoint(fx: Float, fy: Float): CalPoint? {
        if (!fx.isFinite() || !fy.isFinite()) return null
        if (fx !in 0f..1f || fy !in 0f..1f) return null
        return CalPoint(fx, fy)
    }

    fun normalizePoint(rawX: Float, rawY: Float, width: Int, height: Int): CalPoint? {
        if (width <= 0 || height <= 0) return null
        if (!rawX.isFinite() || !rawY.isFinite()) return null
        return sanitizePoint(
            (rawX / width).coerceIn(0f, 1f),
            (rawY / height).coerceIn(0f, 1f),
        )
    }

    fun toPixels(point: CalPoint, width: Int, height: Int): Pair<Float, Float>? {
        if (width <= 0 || height <= 0) return null
        val safe = sanitizePoint(point.fx, point.fy) ?: return null
        val maxX = (width - 1).coerceAtLeast(0).toFloat()
        val maxY = (height - 1).coerceAtLeast(0).toFloat()
        return (safe.fx * width).coerceIn(0f, maxX) to (safe.fy * height).coerceIn(0f, maxY)
    }

    fun viewIdCandidates(launcherPackage: String): List<String> {
        if (launcherPackage.isBlank()) return emptyList()
        return VIEW_ID_NAMES.map { "$launcherPackage:id/$it" }
    }

    fun isClearButtonDescription(description: String?): Boolean {
        return match(description) != null
    }
}
