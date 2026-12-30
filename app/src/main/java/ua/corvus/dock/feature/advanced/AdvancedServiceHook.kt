package ua.corvus.dock.feature.advanced

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.BatteryManager
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.DockWindowEvent
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.ServiceHook
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.core.VisibilityState
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.settings.DockSettings

class AdvancedServiceHook : ServiceHook {
    private var currentHost: DockServiceHost? = null
    private var scope: CoroutineScope? = null
    private var settings = AdvancedSettings()
    private var batteryReceiver: BroadcastReceiver? = null
    private var connected = false
    private var macroToken = 0L

    override fun onServiceConnected(host: DockServiceHost) {
        currentHost = host
        connected = true
        try {
            scope?.cancel()
            val repository = AdvancedSettingsRepository.get(host.service)
            val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            scope = newScope
            newScope.launch {
                repository.settings.collect { updated ->
                    if (!connected || currentHost !== host) return@collect
                    val previous = settings
                    val normalized = updated.normalized()
                    settings = normalized
                    AdvancedRuntimeState.updateSettings(normalized)

                    applyChargeRing(host)

                    val gestureChanged = previous.toggles.gloveMode != normalized.toggles.gloveMode ||
                        previous.toggles.macros != normalized.toggles.macros ||
                        previous.macros != normalized.macros
                    val visualChanged = previous.toggles.chargeRing != normalized.toggles.chargeRing ||
                        previous.toggles.customSkins != normalized.toggles.customSkins ||
                        previous.selectedCustomSkinId != normalized.selectedCustomSkinId ||
                        previous.customSkins != normalized.customSkins
                    if (previous.toggles.macros && !normalized.toggles.macros) {
                        cancelMacro(host)
                    }
                    if (gestureChanged) refreshServiceConfiguration(host)
                    if (visualChanged) refreshDockView(host)

                    if (normalized.toggles.smartPosition) {
                        applySmartPosition(host, normalized)
                    } else if (previous.toggles.smartPosition) {
                        applyBasePosition(host)
                    }
                }
            }
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "onServiceConnected", throwable)
        }
    }

    override fun onServiceDestroyed(host: DockServiceHost) {
        connected = false
        scope?.cancel()
        scope = null
        cancelMacro(host)
        unregisterBattery(host.service)
        currentHost = null
        settings = AdvancedSettings()
        AdvancedRuntimeState.setForegroundPackage(null)
        AdvancedRuntimeState.updateChargeRing(ChargeRingState())
    }

    override fun onVisibilityChanged(
        host: DockServiceHost,
        state: VisibilityState,
        reasons: Set<VisibilityReason>,
    ) {
        if (state == VisibilityState.HIDDEN) cancelMacro(host)
    }

    override fun onConfigurationChanged(host: DockServiceHost, newConfig: Configuration) {
        cancelMacro(host)
    }

    override fun onSettingsChanged(host: DockServiceHost, settings: DockSettings) = Unit

    override fun onWindowEvent(host: DockServiceHost, event: DockWindowEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return
        val previous = AdvancedRuntimeState.foregroundPackage
        if (previous == packageName) return
        val active = settings.toggles.smartPosition
        if (active && previous != null && SmartPositionModel.isSelected(settings.smartPosition, previous)) {
            val layout = host.layoutState()
            val anchor = SmartPositionModel.anchorFromPosition(layout.position, layout)
            rememberSmartAnchor(host.service, previous, anchor, layout.landscape)
        }
        AdvancedRuntimeState.setForegroundPackage(packageName)
        if (active) {
            applySmartPosition(host, settings)
        }
    }

    override fun onGesture(host: DockServiceHost, event: GestureEvent): Boolean = false

    fun handleRecognizedGesture(gesture: GestureId): Boolean {
        val host = currentHost ?: return false
        if (!connected || !settings.toggles.macros) return false
        val steps = settings.macros[gesture] ?: return false
        val plan = MacroModel.compile(steps)
        if (plan.isEmpty()) return false
        cancelMacro(host)
        val token = macroToken
        for ((index, invocation) in plan.withIndex()) {
            if (invocation.delayMs <= 0L) {
                executeMacroAction(host, invocation.action)
            } else {
                host.schedule(macroTag(index), invocation.delayMs, Runnable {
                    if (token != macroToken) return@Runnable
                    executeMacroAction(host, invocation.action)
                })
            }
        }
        return true
    }

    private fun executeMacroAction(host: DockServiceHost, action: ActionId) {
        try {
            host.dispatchAction(action)
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "macroAction", throwable)
        }
    }

    private fun cancelMacro(host: DockServiceHost) {
        macroToken++
        for (index in 0 until MacroModel.MAX_STEPS) {
            host.cancelScheduled(macroTag(index))
        }
    }

    private fun macroTag(index: Int): String = "$TAG_MACRO$index"

    private fun refreshServiceConfiguration(host: DockServiceHost) {
        try {
            host.service.onConfigurationChanged(host.service.resources.configuration)
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "refreshServiceConfiguration", throwable)
        }
    }

    private fun refreshDockView(host: DockServiceHost) {
        try {
            host.invalidateDock()
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "refreshDockView", throwable)
        }
    }

    private fun applySmartPosition(host: DockServiceHost, current: AdvancedSettings) {
        if (!current.toggles.smartPosition) return
        val packageName = AdvancedRuntimeState.foregroundPackage ?: return
        val smart = current.smartPosition
        val layout = host.layoutState()
        val storedAnchor = if (SmartPositionModel.isSelected(smart, packageName)) {
            val appPosition = smart.positions[packageName]
            if (appPosition != null) {
                if (layout.landscape) appPosition.landscape else appPosition.portrait
            } else {
                null
            }
        } else {
            null
        }
        val target = if (SmartPositionModel.isSelected(smart, packageName)) {
            if (storedAnchor != null) {
                SmartPositionModel.placeAnchor(storedAnchor, layout)
            } else {
                SmartPositionModel.placePosition(smart.fallbackPosition(), layout)
            }
        } else {
            SmartPositionModel.placePosition(host.settings.position, layout)
        }
        try {
            host.setDockPosition(target)
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "applySmartPosition", throwable)
        }
    }

    private fun applyBasePosition(host: DockServiceHost) {
        try {
            val layout = host.layoutState()
            host.setDockPosition(SmartPositionModel.placePosition(host.settings.position, layout))
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "applyBasePosition", throwable)
        }
    }

    private fun rememberSmartAnchor(
        context: Context,
        packageName: String,
        anchor: ua.corvus.dock.settings.DockAnchor,
        landscape: Boolean,
    ) {
        val targetScope = scope ?: return
        val repository = AdvancedSettingsRepository.get(context)
        targetScope.launch {
            try {
                repository.update { current ->
                    current.copy(
                        smartPosition = SmartPositionModel.remember(
                            settings = current.smartPosition,
                            packageName = packageName,
                            anchor = anchor,
                            landscape = landscape,
                        ),
                    )
                }
            } catch (throwable: Throwable) {
                LocalLog.error(ID, "rememberSmartAnchor", throwable)
            }
        }
    }

    private fun applyChargeRing(host: DockServiceHost) {
        if (!connected || currentHost !== host) return
        if (settings.toggles.chargeRing) {
            registerBattery(host.service)
        } else {
            unregisterBattery(host.service)
            AdvancedRuntimeState.updateChargeRing(ChargeRingState())
        }
    }

    private fun registerBattery(context: Context) {
        if (batteryReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent == null) return
                handleBatteryIntent(intent)
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        try {
            val sticky = ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
            batteryReceiver = receiver
            if (sticky != null) handleBatteryIntent(sticky)
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "registerBattery", throwable)
        }
    }

    private fun handleBatteryIntent(intent: Intent) {
        try {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL ||
                plugged
            val state = ChargeRingModel.state(
                level = level,
                scale = scale,
                charging = charging,
                enabled = settings.toggles.chargeRing,
            )
            AdvancedRuntimeState.updateChargeRing(state)
            val currentHost = currentHost
            if (connected && currentHost != null) {
                currentHost.invalidateDock()
            }
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "handleBattery", throwable)
        }
    }

    private fun unregisterBattery(context: Context) {
        val receiver = batteryReceiver ?: return
        try {
            context.unregisterReceiver(receiver)
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "unregisterBattery", throwable)
        } finally {
            batteryReceiver = null
        }
    }

    private companion object {
        const val ID = "m14-advanced"
        const val TAG_MACRO = "m14.macro."
    }
}
