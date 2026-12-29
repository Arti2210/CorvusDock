package ua.corvus.dock.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {
    @Test
    fun emptyQueryMatchesEverything() {
        assertTrue(SettingsSearch.matches("", "Відгук", emptyList()))
        assertTrue(SettingsSearch.matches("   ", "Відгук", emptyList()))
    }

    @Test
    fun matchesTitleAndKeywordsCaseInsensitive() {
        assertTrue(SettingsSearch.matches("відгук", "Відгук", emptyList()))
        assertTrue(SettingsSearch.matches("ВІБРАЦІЯ", "Відгук", listOf("хаптика вібрація")))
        assertFalse(SettingsSearch.matches("камера", "Відгук", listOf("хаптика")))
    }

    @Test
    fun allTokensMustMatch() {
        assertTrue(SettingsSearch.matches("експорт json", "Система", listOf("експорт імпорт json")))
        assertFalse(SettingsSearch.matches("експорт камера", "Система", listOf("експорт json")))
    }
}
