package ua.corvus.dock.feature.appearance

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorMathTest {
    @Test
    fun parseHexHandlesSupportedFormats() {
        assertEquals(0xFF0E1016.toInt(), ColorMath.parseHex("#0E1016"))
        assertEquals(0xFF0E1016.toInt(), ColorMath.parseHex("0e1016"))
        assertEquals(0xFFAABBCC.toInt(), ColorMath.parseHex("#abc"))
        assertEquals(0x80FF0000.toInt(), ColorMath.parseHex("#80FF0000"))
        assertEquals(0xFF112233.toInt(), ColorMath.parseHex("#123"))
        assertNull(ColorMath.parseHex("#12"))
        assertNull(ColorMath.parseHex("zzzzzz"))
        assertNull(ColorMath.parseHex(""))
    }

    @Test
    fun toHexPrintsRgb() {
        assertEquals("#0E1016", ColorMath.toHex(0xFF0E1016.toInt()))
        assertEquals("#AABBCC", ColorMath.toHex(0x80AABBCC.toInt()))
        assertEquals("#000000", ColorMath.toHex(0xFF000000.toInt()))
    }

    @Test
    fun hsvRoundTripKeepsPrimaryColors() {
        val samples = listOf(
            0xFFFF0000.toInt(),
            0xFF00FF00.toInt(),
            0xFF0000FF.toInt(),
            0xFF000000.toInt(),
            0xFFFFFFFF.toInt(),
            0xFF0E1016.toInt(),
            0xFF3B4A8C.toInt(),
            0xFF8A5FC4.toInt(),
        )
        for (color in samples) {
            val hsv = ColorMath.rgbToHsv(color)
            val restored = ColorMath.hsvToColor(hsv.hue, hsv.saturation, hsv.value)
            assertEquals(color, restored)
        }
    }

    @Test
    fun rgbToHsvKnownValues() {
        val red = ColorMath.rgbToHsv(0xFFFF0000.toInt())
        assertTrue(abs(red.hue - 0f) < 0.01f)
        assertEquals(1f, red.saturation, 0.001f)
        assertEquals(1f, red.value, 0.001f)

        val blue = ColorMath.rgbToHsv(0xFF0000FF.toInt())
        assertTrue(abs(blue.hue - 240f) < 0.01f)

        val gray = ColorMath.rgbToHsv(0xFF808080.toInt())
        assertEquals(0f, gray.hue, 0.001f)
        assertEquals(0f, gray.saturation, 0.001f)
        assertEquals(128f / 255f, gray.value, 0.001f)
    }

    @Test
    fun hsvToColorClampsBrokenValues() {
        assertEquals(0xFF000000.toInt(), ColorMath.hsvToColor(Float.NaN, Float.NaN, Float.NaN))
        assertEquals(0xFFFF0000.toInt(), ColorMath.hsvToColor(-360f, 5f, 5f, 0xFF))
        assertEquals(0x80FF0000.toInt(), ColorMath.hsvToColor(720f, 1f, 1f, 0x80))
    }

    @Test
    fun recentColorsDeduplicateAndStayBounded() {
        var recent = emptyList<Int>()
        for (index in 0 until 10) {
            recent = ColorMath.addRecent(recent, 0xFF000000.toInt() + index)
        }
        assertEquals(ColorMath.MAX_RECENT_COLORS, recent.size)
        recent = ColorMath.addRecent(recent, 0xFF000003.toInt())
        assertEquals(ColorMath.MAX_RECENT_COLORS, recent.size)
        assertEquals(0xFF000003.toInt(), recent.first())
        assertEquals(recent.size, recent.toSet().size)
        assertEquals(
            listOf(0xFF112233.toInt()),
            ColorMath.normalizeRecent(listOf(0x00112233, 0xFF112233.toInt(), 0xFF112233.toInt())),
        )
    }

    @Test
    fun mixAndAlphaStayOpaque() {
        assertEquals(0xFF808080.toInt(), ColorMath.mix(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0.5f))
        assertEquals(0x80FF0000.toInt(), ColorMath.withAlpha(0xFFFF0000.toInt(), 128f / 255f))
        assertEquals(0xFFFFFFFF.toInt(), ColorMath.lighten(0xFF000000.toInt(), 1f))
        assertEquals(0xFF000000.toInt(), ColorMath.darken(0xFFFFFFFF.toInt(), 1f))
    }
}
