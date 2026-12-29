package ua.corvus.dock.feature.advanced

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.core.DockLayoutState
import ua.corvus.dock.overlay.Insets4
import ua.corvus.dock.overlay.Pos
import ua.corvus.dock.settings.DockAnchor
import ua.corvus.dock.settings.DockEdge
import ua.corvus.dock.settings.PositionSettings

class SmartPositionModelTest {
    @Test
    fun isValidPackageName_rejectsBlankAndWhitespace() {
        assertTrue(SmartPositionModel.isValidPackageName("com.example.app"))
        assertFalse(SmartPositionModel.isValidPackageName(""))
        assertFalse(SmartPositionModel.isValidPackageName("   "))
        assertFalse(SmartPositionModel.isValidPackageName("com.example app"))
        assertFalse(SmartPositionModel.isValidPackageName("a".repeat(256)))
    }

    @Test
    fun normalizeAnchor_clampsFractionAndUsesFallbackEdge() {
        assertEquals(
            DockAnchor(edge = DockEdge.LEFT, fraction = 0f),
            SmartPositionModel.normalizeAnchor(DockAnchor(DockEdge.LEFT, -1f)),
        )
        assertEquals(
            DockAnchor(edge = DockEdge.LEFT, fraction = 1f),
            SmartPositionModel.normalizeAnchor(DockAnchor(DockEdge.LEFT, 5f)),
        )
        assertEquals(
            DockAnchor(edge = DockEdge.RIGHT, fraction = 0.4f),
            SmartPositionModel.normalizeAnchor(
                DockAnchor(DockEdge.FREE, Float.NaN),
                fallback = DockAnchor(DockEdge.RIGHT, 0.4f),
            ),
        )
    }

    @Test
    fun normalize_trimsFiltersAndCapsSelectedPackages() {
        val raw = SmartPositionSettings(
            selectedPackages = buildSet {
                add(" com.example.one ")
                add("")
                add("bad package")
                add("com.example.two")
                for (index in 0 until 100) add("com.example.app$index")
            },
            positions = mapOf(
                "com.example.one" to AppPosition(
                    portrait = DockAnchor(DockEdge.TOP, 2f),
                    landscape = DockAnchor(DockEdge.LEFT, -2f),
                ),
                "unselected" to AppPosition(),
            ),
        )
        val normalized = SmartPositionModel.normalize(raw)
        assertEquals(SmartPositionModel.MAX_APPS, normalized.selectedPackages.size)
        assertTrue("com.example.one" in normalized.selectedPackages)
        assertTrue("com.example.two" in normalized.selectedPackages)
        assertFalse("bad package" in normalized.selectedPackages)
        assertTrue("unselected" !in normalized.positions)
        assertEquals(1f, normalized.positions["com.example.one"]?.portrait?.fraction ?: 0f, 0f)
        assertEquals(0f, normalized.positions["com.example.one"]?.landscape?.fraction ?: 1f, 0f)
    }

    @Test
    fun selectAndUnselect_removePositionWithPackage() {
        val initial = SmartPositionSettings()
        val selected = SmartPositionModel.selectPackage(initial, "com.example.app")
        assertTrue("com.example.app" in selected.selectedPackages)
        assertEquals(selected, SmartPositionModel.selectPackage(selected, "com.example.app"))
        assertEquals(selected, SmartPositionModel.selectPackage(selected, ""))
        assertTrue(SmartPositionModel.isSelected(selected, " com.example.app "))

        val remembered = SmartPositionModel.remember(
            settings = selected,
            packageName = "com.example.app",
            anchor = DockAnchor(DockEdge.BOTTOM, 0.75f),
            landscape = false,
        )
        assertTrue(remembered.positions.containsKey("com.example.app"))

        val removed = SmartPositionModel.unselectPackage(remembered, "com.example.app")
        assertFalse("com.example.app" in removed.selectedPackages)
        assertFalse(removed.positions.containsKey("com.example.app"))
        assertEquals(removed, SmartPositionModel.unselectPackage(removed, "com.example.app"))
    }

    @Test
    fun remember_onlyWorksForSelectedPackageAndKeepsOtherOrientation() {
        val initial = SmartPositionSettings(selectedPackages = setOf("com.example.app"))
        val ignored = SmartPositionModel.remember(
            initial,
            "com.example.other",
            DockAnchor(DockEdge.LEFT, 0.2f),
            landscape = false,
        )
        assertTrue(ignored.positions.isEmpty())

        val portrait = SmartPositionModel.remember(
            initial,
            "com.example.app",
            DockAnchor(DockEdge.LEFT, 0.2f),
            landscape = false,
        )
        val both = SmartPositionModel.remember(
            portrait,
            "com.example.app",
            DockAnchor(DockEdge.TOP, 0.8f),
            landscape = true,
        )
        assertEquals(DockEdge.LEFT, both.positions.getValue("com.example.app").portrait.edge)
        assertEquals(0.2f, both.positions.getValue("com.example.app").portrait.fraction, 0f)
        assertEquals(DockEdge.TOP, both.positions.getValue("com.example.app").landscape.edge)
        assertEquals(0.8f, both.positions.getValue("com.example.app").landscape.fraction, 0f)
    }

    @Test
    fun effectiveAnchor_requiresEnabledSelectedAndStoredPosition() {
        val fallback = DockAnchor(DockEdge.BOTTOM, 0.3f)
        val settings = SmartPositionModel.remember(
            SmartPositionModel.selectPackage(SmartPositionSettings(), "com.example.app"),
            "com.example.app",
            DockAnchor(DockEdge.LEFT, 0.25f),
            landscape = false,
        )
        assertEquals(
            fallback,
            SmartPositionModel.effectiveAnchor(settings, false, "com.example.app", false, fallback),
        )
        assertEquals(
            fallback,
            SmartPositionModel.effectiveAnchor(settings, true, null, false, fallback),
        )
        assertEquals(
            fallback,
            SmartPositionModel.effectiveAnchor(settings, true, "com.example.other", false, fallback),
        )
        assertEquals(
            DockAnchor(DockEdge.LEFT, 0.25f),
            SmartPositionModel.effectiveAnchor(settings, true, "com.example.app", false, fallback),
        )
        assertEquals(
            DockAnchor(DockEdge.RIGHT, 0.6f),
            SmartPositionModel.effectiveAnchor(settings, true, "com.example.app", true, fallback),
        )
    }

    @Test
    fun encodeDecodePosition_roundTripsBounds() {
        val position = AppPosition(
            portrait = DockAnchor(DockEdge.LEFT, 0.25f),
            landscape = DockAnchor(DockEdge.TOP, 1f),
        )
        val encoded = SmartPositionModel.encodePosition(position)
        assertEquals("left:0.25|top:1.0", encoded)
        assertEquals(position, SmartPositionModel.decodePosition(encoded))
    }

    @Test
    fun encodePosition_normalizesOutOfRangeValues() {
        val encoded = SmartPositionModel.encodePosition(
            AppPosition(
                portrait = DockAnchor(DockEdge.LEFT, -5f),
                landscape = DockAnchor(DockEdge.TOP, 5f),
            ),
        )
        assertEquals("left:0.0|top:1.0", encoded)
    }

    @Test
    fun decodePosition_rejectsMalformedValues() {
        assertNull(SmartPositionModel.decodePosition(null))
        assertNull(SmartPositionModel.decodePosition(""))
        assertNull(SmartPositionModel.decodePosition("left:0.2"))
        assertNull(SmartPositionModel.decodePosition("diagonal:0.2|left:0.3"))
        assertNull(SmartPositionModel.decodePosition("left:0.2|right:bad"))
        assertNull(SmartPositionModel.decodePosition("left:NaN|right:0.2"))
        assertNull(SmartPositionModel.decodePosition("left:Infinity|right:0.2"))
    }

    @Test
    fun decodePosition_clampsFraction() {
        val decoded = SmartPositionModel.decodePosition("left:-2|right:5")
        assertEquals(0f, decoded?.portrait?.fraction ?: -1f, 0f)
        assertEquals(1f, decoded?.landscape?.fraction ?: -1f, 0f)
    }

    private fun layout(
        position: Pos = Pos(0, 0),
        landscape: Boolean = false,
    ): DockLayoutState {
        return DockLayoutState(
            position = position,
            displayWidth = 1080,
            displayHeight = 2400,
            windowSizePx = 200,
            density = 3f,
            insets = Insets4(0, 100, 0, 100),
            landscape = landscape,
        )
    }

    @Test
    fun placeAnchor_placesAtEdgesAndClampsFraction() {
        val state = layout()
        assertEquals(Pos(0, 100), SmartPositionModel.placeAnchor(DockAnchor(DockEdge.LEFT, 0f), state))
        assertEquals(Pos(880, 2100), SmartPositionModel.placeAnchor(DockAnchor(DockEdge.RIGHT, 1f), state))
        assertEquals(Pos(440, 100), SmartPositionModel.placeAnchor(DockAnchor(DockEdge.TOP, 0.5f), state))
        assertEquals(Pos(440, 2100), SmartPositionModel.placeAnchor(DockAnchor(DockEdge.BOTTOM, 0.5f), state))
        assertEquals(
            DockAnchor(DockEdge.RIGHT, 0.6f),
            SmartPositionModel.normalizeAnchor(DockAnchor(DockEdge.FREE, 0.6f)),
        )
    }

    @Test
    fun anchorFromPosition_picksNearestEdgeAndFraction() {
        val state = layout()
        assertEquals(
            DockAnchor(DockEdge.LEFT, 0.5f),
            SmartPositionModel.anchorFromPosition(Pos(0, 1100), state),
        )
        assertEquals(
            DockAnchor(DockEdge.RIGHT, 0.5f),
            SmartPositionModel.anchorFromPosition(Pos(880, 1100), state),
        )
        assertEquals(
            DockAnchor(DockEdge.TOP, 0.5f),
            SmartPositionModel.anchorFromPosition(Pos(440, 100), state),
        )
        assertEquals(
            DockAnchor(DockEdge.BOTTOM, 0.5f),
            SmartPositionModel.anchorFromPosition(Pos(440, 2100), state),
        )
    }

    @Test
    fun placePosition_usesOrientationAnchor() {
        val position = PositionSettings(
            portrait = DockAnchor(DockEdge.RIGHT, 0.5f),
            landscape = DockAnchor(DockEdge.TOP, 1f),
        )
        assertEquals(
            Pos(880, 1100),
            SmartPositionModel.placePosition(position, layout(landscape = false)),
        )
        assertEquals(
            Pos(880, 100),
            SmartPositionModel.placePosition(position, layout(landscape = true)),
        )
    }
}
