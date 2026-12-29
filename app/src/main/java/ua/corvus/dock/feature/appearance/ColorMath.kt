package ua.corvus.dock.feature.appearance

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class HsvColor(
    val hue: Float,
    val saturation: Float,
    val value: Float,
)

object ColorMath {
    const val MAX_RECENT_COLORS = 8

    fun parseHex(raw: String): Int? {
        val cleaned = raw.trim().removePrefix("#").uppercase(Locale.ROOT)
        val expanded = when (cleaned.length) {
            3 -> "FF" + cleaned.map { "$it$it" }.joinToString("")
            4 -> cleaned.flatMap { listOf(it.toString(), it.toString()) }.joinToString("")
            6 -> "FF$cleaned"
            8 -> cleaned
            else -> return null
        }
        val parsed = expanded.toLongOrNull(16) ?: return null
        return parsed.toInt()
    }

    fun toHex(color: Int): String {
        return String.format(Locale.ROOT, "#%06X", color and 0x00FFFFFF)
    }

    fun toHexArgb(color: Int): String {
        return String.format(Locale.ROOT, "#%08X", color)
    }

    fun rgbToHsv(color: Int): HsvColor {
        val r = ((color ushr 16) and 0xFF) / 255f
        val g = ((color ushr 8) and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        val maximum = max(r, max(g, b))
        val minimum = min(r, min(g, b))
        val delta = maximum - minimum
        val hue = when {
            delta <= 0.00001f -> 0f
            maximum == r -> 60f * (((g - b) / delta) % 6f)
            maximum == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }
        val saturation = if (maximum <= 0f) 0f else delta / maximum
        return HsvColor(
            hue = hue.coerceIn(0f, 360f),
            saturation = saturation.coerceIn(0f, 1f),
            value = maximum.coerceIn(0f, 1f),
        )
    }

    fun hsvToColor(hue: Float, saturation: Float, value: Float, alpha: Int = 0xFF): Int {
        val safeHue = if (hue.isFinite()) ((hue % 360f) + 360f) % 360f else 0f
        val s = if (saturation.isFinite()) saturation.coerceIn(0f, 1f) else 0f
        val v = if (value.isFinite()) value.coerceIn(0f, 1f) else 0f
        val c = v * s
        val x = c * (1f - abs((safeHue / 60f) % 2f - 1f))
        val m = v - c
        val (rPrime, gPrime, bPrime) = when {
            safeHue < 60f -> Triple(c, x, 0f)
            safeHue < 120f -> Triple(x, c, 0f)
            safeHue < 180f -> Triple(0f, c, x)
            safeHue < 240f -> Triple(0f, x, c)
            safeHue < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val r = ((rPrime + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((gPrime + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((bPrime + m) * 255f).roundToInt().coerceIn(0, 255)
        return ((alpha.coerceIn(0, 255)) shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun opaque(color: Int): Int = color or 0xFF000000.toInt()

    fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (color and 0x00FFFFFF)
    }

    fun mix(first: Int, second: Int, fraction: Float): Int {
        val f = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        val channels = intArrayOf(16, 8, 0).map { shift ->
            val a = (first ushr shift) and 0xFF
            val b = (second ushr shift) and 0xFF
            (a + (b - a) * f).roundToInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (channels[0] shl 16) or (channels[1] shl 8) or channels[2]
    }

    fun lighten(color: Int, amount: Float): Int = mix(color, 0xFFFFFFFF.toInt(), amount)

    fun darken(color: Int, amount: Float): Int = mix(color, 0xFF000000.toInt(), amount)

    fun normalizeRecent(colors: List<Int>): List<Int> {
        val result = ArrayList<Int>()
        for (raw in colors) {
            val color = opaque(raw)
            if (color in result) continue
            result += color
            if (result.size >= MAX_RECENT_COLORS) break
        }
        return result
    }

    fun addRecent(existing: List<Int>, color: Int): List<Int> {
        val opaque = opaque(color)
        return normalizeRecent(listOf(opaque) + existing)
    }
}
