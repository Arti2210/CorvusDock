package ua.corvus.dock.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSchemaTest {
    @Test
    fun emptyConfigNeedsMigrationToCurrent() {
        val raw = emptyMap<String, Any?>()
        assertTrue(SettingsSchema.needsMigration(raw))
        val migrated = SettingsSchema.migrate(raw)
        assertEquals(SettingsSchema.CURRENT_VERSION, migrated[SettingsKeys.SCHEMA_VERSION])
        assertEquals(56f, SettingsCodec.decode(migrated).appearance.diameterDp)
        assertFalse(SettingsSchema.needsMigration(migrated))
    }

    @Test
    fun legacySizeMigratesToAppearanceDiameter() {
        val raw = mapOf(
            SettingsKeys.SCHEMA_VERSION to 1,
            SettingsSchema.LEGACY_SIZE_DP to 42.5f,
        )
        assertTrue(SettingsSchema.needsMigration(raw))
        val migrated = SettingsSchema.migrate(raw)
        assertEquals(2, migrated[SettingsKeys.SCHEMA_VERSION])
        assertNull(migrated[SettingsSchema.LEGACY_SIZE_DP])
        assertEquals(42.5f, migrated[SettingsKeys.APPEARANCE_DIAMETER_DP])
        assertEquals(42.5f, SettingsCodec.decode(migrated).appearance.diameterDp)
    }

    @Test
    fun legacySizeDoesNotOverrideExistingDiameter() {
        val raw = mapOf(
            SettingsKeys.SCHEMA_VERSION to 1,
            SettingsSchema.LEGACY_SIZE_DP to 42f,
            SettingsKeys.APPEARANCE_DIAMETER_DP to 30f,
        )
        val migrated = SettingsSchema.migrate(raw)
        assertEquals(30f, migrated[SettingsKeys.APPEARANCE_DIAMETER_DP])
    }

    @Test
    fun invalidLegacySizeIgnored() {
        val raw = mapOf(
            SettingsKeys.SCHEMA_VERSION to 1,
            SettingsSchema.LEGACY_SIZE_DP to -5f,
        )
        val migrated = SettingsSchema.migrate(raw)
        assertNull(migrated[SettingsKeys.APPEARANCE_DIAMETER_DP])
        assertEquals(56f, SettingsCodec.decode(migrated).appearance.diameterDp)
    }

    @Test
    fun currentSchemaIsStable() {
        val raw = mapOf(SettingsKeys.SCHEMA_VERSION to SettingsSchema.CURRENT_VERSION)
        assertFalse(SettingsSchema.needsMigration(raw))
        val migrated = SettingsSchema.migrate(raw)
        assertEquals(SettingsSchema.CURRENT_VERSION, migrated[SettingsKeys.SCHEMA_VERSION])
    }
}
