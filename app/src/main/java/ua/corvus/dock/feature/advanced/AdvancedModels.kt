package ua.corvus.dock.feature.advanced

import ua.corvus.dock.gesture.GestureId

data class AdvancedToggles(
    val gloveMode: Boolean = false,
    val chargeRing: Boolean = false,
    val macros: Boolean = false,
    val customSkins: Boolean = false,
    val smartPosition: Boolean = false,
)

data class AdvancedSettings(
    val toggles: AdvancedToggles = AdvancedToggles(),
    val macros: Map<GestureId, List<MacroStep>> = emptyMap(),
    val customSkins: List<CustomSkin> = emptyList(),
    val selectedCustomSkinId: String? = null,
    val smartPosition: SmartPositionSettings = SmartPositionSettings(),
) {
    fun normalized(): AdvancedSettings {
        val cleanMacros = LinkedHashMap<GestureId, List<MacroStep>>()
        for ((gesture, steps) in macros) {
            val normalizedSteps = MacroModel.normalizeSteps(steps)
            if (MacroModel.isValid(normalizedSteps)) cleanMacros[gesture] = normalizedSteps
        }
        val cleanSkins = CustomSkinModel.normalizeList(customSkins)
        val cleanSelected = selectedCustomSkinId
            ?.trim()
            ?.takeIf { id -> cleanSkins.any { it.id == id } }
        return copy(
            macros = cleanMacros,
            customSkins = cleanSkins,
            selectedCustomSkinId = cleanSelected,
            smartPosition = SmartPositionModel.normalize(smartPosition),
        )
    }

    fun activeCustomSkin(): CustomSkin? {
        if (!toggles.customSkins) return null
        val id = selectedCustomSkinId ?: return null
        return customSkins.firstOrNull { it.id == id }
    }
}
