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

object ClearBackgroundLogic {
    const val TIMEOUT_MS = 2000L
    const val MAX_SCANNED_NODES = 800

    private val VIEW_ID_NAMES = listOf(
        "clearAnimView",
        "clear_all",
        "clear_all_button",
        "clean_all",
        "recents_clear_all",
        "recent_clear_all_button",
    )

    private val EXACT_DESCRIPTIONS = setOf(
        "×",
        "✕",
        "✖",
        "x",
        "х",
        "clear",
        "clean",
        "clear all",
        "close all",
        "clean all",
        "очистити",
        "очистити все",
        "закрити",
        "закрити все",
        "清理",
        "清除",
        "全部清除",
    )

    private val DESCRIPTION_PARTS = listOf(
        "clear all",
        "close all",
        "clean all",
        "clear memory",
        "free up memory",
        "close all apps",
        "очистити все",
        "очистити пам",
        "закрити все",
        "全部清除",
        "清理全部",
    )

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
        val text = description?.trim()?.lowercase() ?: return false
        if (text.isEmpty()) return false
        if (text in EXACT_DESCRIPTIONS) return true
        return DESCRIPTION_PARTS.any { text.contains(it) }
    }
}
