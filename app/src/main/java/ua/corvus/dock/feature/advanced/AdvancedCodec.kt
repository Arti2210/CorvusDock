package ua.corvus.dock.feature.advanced

import ua.corvus.dock.gesture.GestureId

object AdvancedKeys {
    const val PREFIX = "corvus.advanced."
    const val GLOVE_MODE = PREFIX + "glove_mode"
    const val CHARGE_RING = PREFIX + "charge_ring"
    const val MACROS_ENABLED = PREFIX + "macros_enabled"
    const val CUSTOM_SKINS_ENABLED = PREFIX + "custom_skins_enabled"
    const val SMART_POSITION_ENABLED = PREFIX + "smart_position_enabled"
    const val MACRO_PREFIX = PREFIX + "macro."
    const val CUSTOM_SKINS = PREFIX + "custom_skins"
    const val SELECTED_CUSTOM_SKIN = PREFIX + "selected_custom_skin"
    const val SMART_PACKAGES = PREFIX + "smart_packages"
    const val SMART_BASE = PREFIX + "smart_base"
    const val SMART_POSITION_PREFIX = PREFIX + "smart_position."

    fun macro(gesture: GestureId): String = MACRO_PREFIX + gesture.id

    fun smartPosition(packageName: String): String = SMART_POSITION_PREFIX + packageName
}

object AdvancedCodec {
    fun decode(raw: Map<String, Any?>): AdvancedSettings {
        val defaults = AdvancedSettings()
        val toggles = AdvancedToggles(
            gloveMode = raw.bool(AdvancedKeys.GLOVE_MODE, defaults.toggles.gloveMode),
            chargeRing = raw.bool(AdvancedKeys.CHARGE_RING, defaults.toggles.chargeRing),
            macros = raw.bool(AdvancedKeys.MACROS_ENABLED, defaults.toggles.macros),
            customSkins = raw.bool(AdvancedKeys.CUSTOM_SKINS_ENABLED, defaults.toggles.customSkins),
            smartPosition = raw.bool(
                AdvancedKeys.SMART_POSITION_ENABLED,
                defaults.toggles.smartPosition,
            ),
        )

        val macros = LinkedHashMap<GestureId, List<MacroStep>>()
        for (gesture in GestureId.entries) {
            val steps = MacroModel.decodeSteps(raw[AdvancedKeys.macro(gesture)] as? String)
            if (MacroModel.isValid(steps)) macros[gesture] = steps
        }

        val skins = CustomSkinCodec.decode(raw[AdvancedKeys.CUSTOM_SKINS] as? String)
        val selectedSkin = (raw[AdvancedKeys.SELECTED_CUSTOM_SKIN] as? String)?.trim()

        val selectedPackages = (raw[AdvancedKeys.SMART_PACKAGES] as? String)
            .orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        val fallback = SmartPositionModel.decodePosition(raw[AdvancedKeys.SMART_BASE] as? String)
            ?: AppPosition()

        val positions = LinkedHashMap<String, AppPosition>()
        for ((key, value) in raw) {
            if (!key.startsWith(AdvancedKeys.SMART_POSITION_PREFIX)) continue
            val packageName = key.removePrefix(AdvancedKeys.SMART_POSITION_PREFIX)
            val position = SmartPositionModel.decodePosition(value as? String) ?: continue
            positions[packageName] = position
        }

        return AdvancedSettings(
            toggles = toggles,
            macros = macros,
            customSkins = skins,
            selectedCustomSkinId = selectedSkin,
            smartPosition = SmartPositionSettings(
                selectedPackages = selectedPackages,
                positions = positions,
                fallback = fallback,
            ),
        ).normalized()
    }

    fun encode(settings: AdvancedSettings): Map<String, Any?> {
        val normalized = settings.normalized()
        val result = LinkedHashMap<String, Any?>()
        result[AdvancedKeys.GLOVE_MODE] = normalized.toggles.gloveMode
        result[AdvancedKeys.CHARGE_RING] = normalized.toggles.chargeRing
        result[AdvancedKeys.MACROS_ENABLED] = normalized.toggles.macros
        result[AdvancedKeys.CUSTOM_SKINS_ENABLED] = normalized.toggles.customSkins
        result[AdvancedKeys.SMART_POSITION_ENABLED] = normalized.toggles.smartPosition
        for ((gesture, steps) in normalized.macros) {
            result[AdvancedKeys.macro(gesture)] = MacroModel.encodeSteps(steps)
        }
        if (normalized.customSkins.isNotEmpty()) {
            result[AdvancedKeys.CUSTOM_SKINS] = CustomSkinCodec.encode(normalized.customSkins)
        }
        normalized.selectedCustomSkinId?.let { id ->
            result[AdvancedKeys.SELECTED_CUSTOM_SKIN] = id
        }
        val smart = normalized.smartPosition
        if (smart.fallback != AppPosition()) {
            result[AdvancedKeys.SMART_BASE] = SmartPositionModel.encodePosition(smart.fallback)
        }
        if (smart.selectedPackages.isNotEmpty()) {
            result[AdvancedKeys.SMART_PACKAGES] = smart.selectedPackages.sorted().joinToString(",")
        }
        for ((packageName, position) in smart.positions) {
            result[AdvancedKeys.smartPosition(packageName)] =
                SmartPositionModel.encodePosition(position)
        }
        return result
    }

    private fun Map<String, Any?>.bool(key: String, default: Boolean): Boolean {
        return this[key] as? Boolean ?: default
    }
}
