package ua.corvus.dock.feature.autohide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForegroundStateReducerTest {
    @Test
    fun initialSignalsAreEmpty() {
        val signals = ForegroundState().signals(setOf("com.example.home"))
        assertEquals(null, signals.foregroundPackage)
        assertFalse(signals.isFullscreen)
        assertFalse(signals.isLandscape)
        assertFalse(signals.isLocked)
        assertFalse(signals.isHome)
    }

    @Test
    fun onWindowEvent_setsForegroundAndFullscreen() {
        val next = ForegroundStateReducer.onWindowEvent(
            state = ForegroundState(),
            packageName = "com.example.video",
            fullscreen = true,
        )
        assertEquals("com.example.video", next.packageName)
        assertTrue(next.isFullscreen)
    }

    @Test
    fun onWindowEvent_blankPackageKeepsCurrentState() {
        val current = ForegroundState(
            packageName = "com.example.video",
            isFullscreen = true,
        )
        val next = ForegroundStateReducer.onWindowEvent(current, "   ")
        assertEquals(current, next)
    }

    @Test
    fun onWindowEvent_packageChangeResetsFullscreenUnlessProvided() {
        val current = ForegroundState(
            packageName = "com.example.video",
            isFullscreen = true,
        )
        val switched = ForegroundStateReducer.onWindowEvent(current, "com.example.chat")
        assertEquals("com.example.chat", switched.packageName)
        assertFalse(switched.isFullscreen)

        val explicit = ForegroundStateReducer.onWindowEvent(
            switched,
            "com.example.game",
            fullscreen = true,
        )
        assertTrue(explicit.isFullscreen)
    }

    @Test
    fun onWindowEvent_systemOverlayClearsFullscreenAndPackage() {
        val current = ForegroundState(
            packageName = "com.example.game",
            isFullscreen = true,
        )
        val overlay = ForegroundStateReducer.onWindowEvent(
            state = current,
            packageName = null,
            fullscreen = false,
            systemOverlay = true,
        )
        assertNull(overlay.packageName)
        assertFalse(overlay.isFullscreen)

        val named = ForegroundStateReducer.onWindowEvent(
            state = overlay,
            packageName = "com.android.systemui",
            fullscreen = false,
            systemOverlay = true,
        )
        assertEquals("com.android.systemui", named.packageName)
        assertFalse(named.isFullscreen)
    }

    @Test
    fun configurationAndLockUpdateSeparateFlags() {
        val state = ForegroundState(packageName = "com.example.app")
        val rotated = ForegroundStateReducer.onConfiguration(state, isLandscape = true)
        assertTrue(rotated.isLandscape)
        assertEquals("com.example.app", rotated.packageName)

        val locked = ForegroundStateReducer.onLockChanged(rotated, isLocked = true)
        assertTrue(locked.isLocked)
        assertTrue(locked.isLandscape)
    }

    @Test
    fun signals_detectsHomePackageWithoutHistory() {
        val state = ForegroundState(packageName = "com.example.home")
        val signals = state.signals(setOf("com.example.home", "com.example.launcher"))
        assertTrue(signals.isHome)
        assertEquals("com.example.home", signals.foregroundPackage)

        val other = state.copy(packageName = "com.example.bank")
            .signals(setOf("com.example.home"))
        assertFalse(other.isHome)
    }
}
