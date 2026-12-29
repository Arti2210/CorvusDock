package ua.corvus.dock.feature.advanced

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AdvancedRuntimeState {
    @Volatile
    var settings: AdvancedSettings = AdvancedSettings()
        private set

    @Volatile
    var foregroundPackage: String? = null
        private set

    private val _chargeRing = MutableStateFlow(ChargeRingState())
    val chargeRing: StateFlow<ChargeRingState> get() = _chargeRing.asStateFlow()

    fun updateSettings(settings: AdvancedSettings) {
        val normalized = settings.normalized()
        this.settings = normalized
        if (!normalized.toggles.chargeRing) {
            _chargeRing.value = ChargeRingState()
        }
    }

    fun updateChargeRing(state: ChargeRingState) {
        _chargeRing.value = state
    }

    fun setForegroundPackage(packageName: String?) {
        foregroundPackage = packageName?.trim()?.takeIf { it.isNotEmpty() }
    }
}
