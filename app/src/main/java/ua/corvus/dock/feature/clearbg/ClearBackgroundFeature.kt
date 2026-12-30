package ua.corvus.dock.feature.clearbg

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Path
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import androidx.compose.runtime.mutableStateOf
import ua.corvus.dock.R
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.ActionHook
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.DockWindowEvent
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.ServiceHook
import ua.corvus.dock.core.SettingsHook
import ua.corvus.dock.core.SettingsSection
import ua.corvus.dock.overlay.WindowCompat

class ClearBackgroundFeature : DockFeature, ActionHook, ServiceHook, SettingsHook {

    override val id: String = ID
    override val actions: ActionHook get() = this
    override val service: ServiceHook get() = this
    override val settings: SettingsHook get() = this

    private var hostRef: DockServiceHost? = null
    private var launcherPackage: String? = null
    private var pendingClear = false
    private var actionIssued = false
    private var scanRetriesLeft = 0
    private var retryScheduled = false
    private var calibrationExpectedLandscape = false
    private var calibrationOverlay: ClearCalibrationOverlay? = null

    private var store: ClearCalibrationStore? = null
    private val calibrationState = mutableStateOf(ClearCalibration())

    internal fun ensureCalibration(context: Context): ClearCalibrationStore {
        val existing = store
        if (existing != null) return existing
        val created = ClearCalibrationStore(context.applicationContext)
        store = created
        calibrationState.value = created.load()
        return created
    }

    fun calibration(): ClearCalibration = calibrationState.value

    fun beginCalibration(context: Context, expectedLandscape: Boolean) {
        val host = hostRef
        if (host == null) {
            showContextToast(context, R.string.clearbg_service_not_running)
            return
        }
        if (isLandscape(host.service) != expectedLandscape) {
            host.showToast(R.string.clearbg_wrong_orientation)
            return
        }
        cancelCalibration(host, showToast = false)
        val started = try {
            host.service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "recents.calibration", throwable)
            false
        }
        if (!started) {
            host.showToast(
                R.string.action_rejected,
                host.service.getString(R.string.action_clear_background),
            )
            return
        }
        calibrationExpectedLandscape = expectedLandscape
        host.schedule(TAG_CALIBRATION_SHOW, CALIBRATION_OPEN_DELAY_MS) {
            if (hostRef === host) showCalibrationOverlay(host)
        }
    }

    fun resetCalibration(context: Context) {
        val current = ensureCalibration(context)
        current.clear()
        calibrationState.value = ClearCalibration()
        showContextToast(context, R.string.clearbg_calibration_reset)
    }

    override fun execute(host: DockServiceHost, action: ActionId): Boolean {
        if (action != ActionId.CLEAR_BACKGROUND) return false
        hostRef = host
        cancelPendingClear(host)
        val pkg = resolveLauncherPackage(host.service)
        if (pkg == null) {
            host.showToast(R.string.clearbg_no_launcher)
            return true
        }
        launcherPackage = pkg
        val started = try {
            host.service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "recents", throwable)
            false
        }
        if (!started) {
            host.showToast(
                R.string.action_rejected,
                host.service.getString(R.string.action_clear_background),
            )
            return true
        }
        pendingClear = true
        actionIssued = false
        scanRetriesLeft = MAX_SCAN_RETRIES
        retryScheduled = false
        host.schedule(TAG_CLEAR_TIMEOUT, ClearBackgroundLogic.TIMEOUT_MS) {
            onClearTimeout(host)
        }
        return true
    }

    override fun onServiceConnected(host: DockServiceHost) {
        hostRef = host
        cancelPendingClear(host)
        cancelCalibration(host, showToast = false)
        ensureCalibration(host.service)
        launcherPackage = resolveLauncherPackage(host.service)
    }

    override fun onServiceDestroyed(host: DockServiceHost) {
        cancelPendingClear(host)
        host.cancelScheduled(TAG_CALIBRATION_SHOW)
        host.cancelScheduled(TAG_CALIBRATION_TIMEOUT)
        dismissCalibrationOverlay()
        if (hostRef === host) hostRef = null
        launcherPackage = null
    }

    override fun onWindowEvent(host: DockServiceHost, event: DockWindowEvent) {
        if (!pendingClear) return
        val pkg = launcherPackage ?: return
        if (event.packageName != null && event.packageName != pkg) return
        attemptClear(host, allowRetry = true)
    }

    override fun onConfigurationChanged(host: DockServiceHost, newConfig: Configuration) {
        if (pendingClear) cancelPendingClear(host)
        if (calibrationOverlay != null) {
            cancelCalibration(host, showToast = false)
            host.showToast(R.string.clearbg_wrong_orientation)
        }
    }

    override fun sections(): List<SettingsSection> {
        return listOf(
            SettingsSection(
                id = ID,
                titleRes = R.string.clearbg_section_title,
            ) {
                ClearBackgroundSettingsSection(this)
            },
        )
    }

    private fun showCalibrationOverlay(host: DockServiceHost) {
        if (hostRef !== host || calibrationOverlay != null) return
        val overlay = ClearCalibrationOverlay(
            context = host.service,
            onPoint = { x, y -> onCalibrationPoint(host, x, y) },
            onCancel = { cancelCalibration(host, showToast = true) },
        )
        if (!overlay.show()) {
            host.showToast(R.string.clearbg_calibration_failed)
            return
        }
        calibrationOverlay = overlay
        host.schedule(TAG_CALIBRATION_TIMEOUT, CALIBRATION_TIMEOUT_MS) {
            if (hostRef === host) cancelCalibration(host, showToast = true)
        }
    }

    private fun onCalibrationPoint(host: DockServiceHost, rawX: Float, rawY: Float) {
        val overlay = calibrationOverlay ?: return
        val service = host.service
        val actualLandscape = isLandscape(service)
        if (actualLandscape != calibrationExpectedLandscape) {
            cancelCalibration(host, showToast = false)
            host.showToast(R.string.clearbg_wrong_orientation)
            return
        }
        val (width, height) = displaySize(service)
        val point = ClearBackgroundLogic.normalizePoint(rawX, rawY, width, height)
        if (point == null) {
            cancelCalibration(host, showToast = false)
            host.showToast(R.string.clearbg_calibration_failed)
            return
        }
        val saved = ensureCalibration(service)
        saved.save(actualLandscape, point)
        calibrationState.value = saved.load()
        host.cancelScheduled(TAG_CALIBRATION_SHOW)
        host.cancelScheduled(TAG_CALIBRATION_TIMEOUT)
        overlay.dismiss()
        calibrationOverlay = null
        host.showToast(R.string.clearbg_calibration_saved)
    }

    private fun cancelCalibration(host: DockServiceHost, showToast: Boolean) {
        host.cancelScheduled(TAG_CALIBRATION_SHOW)
        host.cancelScheduled(TAG_CALIBRATION_TIMEOUT)
        dismissCalibrationOverlay()
        if (showToast) host.showToast(R.string.clearbg_calibration_cancelled)
    }

    private fun dismissCalibrationOverlay() {
        val overlay = calibrationOverlay
        calibrationOverlay = null
        overlay?.dismiss()
    }

    private fun cancelPendingClear(host: DockServiceHost) {
        pendingClear = false
        actionIssued = false
        retryScheduled = false
        host.cancelScheduled(TAG_CLEAR_TIMEOUT)
        host.cancelScheduled(TAG_CLEAR_RETRY)
    }

    private fun finishPending(host: DockServiceHost) {
        pendingClear = false
        retryScheduled = false
        host.cancelScheduled(TAG_CLEAR_TIMEOUT)
        host.cancelScheduled(TAG_CLEAR_RETRY)
    }

    private fun onClearTimeout(host: DockServiceHost) {
        if (!pendingClear) return
        scanRetriesLeft = 0
        retryScheduled = false
        host.cancelScheduled(TAG_CLEAR_RETRY)
        attemptClear(host, allowRetry = false)
    }

    private fun attemptClear(host: DockServiceHost, allowRetry: Boolean) {
        if (!pendingClear || actionIssued) return
        if (allowRetry && retryScheduled) return
        val pkg = launcherPackage ?: return
        val roots = launcherRootsIfForeground(host.service, pkg)
        if (roots.isNullOrEmpty()) {
            if (allowRetry && canRetry()) {
                scheduleRetry(host, pkg)
                return
            }
            finishPending(host)
            tapCalibration(host)
            return
        }
        if (clickByViewId(roots, pkg) || clickByContentDescription(roots)) {
            actionIssued = true
            finishPending(host)
            return
        }
        if (allowRetry && canRetry()) {
            scheduleRetry(host, pkg)
            return
        }
        finishPending(host)
        tapCalibration(host)
    }

    private fun canRetry(): Boolean = scanRetriesLeft > 0 && !retryScheduled

    private fun scheduleRetry(host: DockServiceHost, pkg: String) {
        scanRetriesLeft--
        retryScheduled = true
        host.cancelScheduled(TAG_CLEAR_RETRY)
        host.schedule(TAG_CLEAR_RETRY, RETRY_DELAY_MS) {
            retryScheduled = false
            if (hostRef === host && pendingClear && launcherPackage == pkg) {
                attemptClear(host, allowRetry = false)
            }
        }
    }

    private fun tapCalibration(host: DockServiceHost) {
        if (actionIssued) return
        val point = ensureCalibration(host.service).load()
            .forOrientation(isLandscape(host.service))
        if (point == null) {
            host.showToast(R.string.clearbg_button_not_found)
            return
        }
        val (width, height) = displaySize(host.service)
        val pixels = ClearBackgroundLogic.toPixels(point, width, height)
        if (pixels == null) {
            host.showToast(R.string.clearbg_dispatch_failed)
            return
        }
        if (dispatchTap(host.service, pixels.first, pixels.second)) {
            actionIssued = true
        } else {
            host.showToast(R.string.clearbg_dispatch_failed)
        }
    }

    private fun launcherRootsIfForeground(
        service: AccessibilityService,
        launcherPackage: String,
    ): List<AccessibilityNodeInfo>? {
        val windows = try {
            service.windows ?: emptyList()
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "windows", throwable)
            emptyList()
        }
        val rootInActive = try {
            service.rootInActiveWindow
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "rootInActiveWindow", throwable)
            null
        }
        val activeRoot = windows.firstOrNull { it.isActive }?.let { window ->
            try {
                window.root
            } catch (throwable: Throwable) {
                LocalLog.error(ID, "activeWindow.root", throwable)
                null
            }
        }
        val foregroundPackage = (activeRoot ?: rootInActive)?.packageName?.toString() ?: return null
        if (foregroundPackage != launcherPackage) return null
        val roots = ArrayList<AccessibilityNodeInfo>()
        for (window in windows) {
            val root = try {
                window.root
            } catch (throwable: Throwable) {
                LocalLog.error(ID, "window.root", throwable)
                null
            } ?: continue
            if (root.packageName?.toString() == launcherPackage) roots += root
        }
        if (roots.isEmpty() && rootInActive?.packageName?.toString() == launcherPackage) {
            roots += rootInActive
        }
        return if (roots.isEmpty()) null else roots
    }

    private fun clickByViewId(
        roots: List<AccessibilityNodeInfo>,
        launcherPackage: String,
    ): Boolean {
        for (viewId in ClearBackgroundLogic.viewIdCandidates(launcherPackage)) {
            for (root in roots) {
                val nodes = try {
                    root.findAccessibilityNodeInfosByViewId(viewId)
                } catch (throwable: Throwable) {
                    emptyList()
                }
                for (node in nodes) {
                    if (clickNode(node)) return true
                }
            }
        }
        return false
    }

    private fun clickByContentDescription(roots: List<AccessibilityNodeInfo>): Boolean {
        val matches = ArrayList<Pair<AccessibilityNodeInfo, Match>>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        roots.forEach { queue.addLast(it) }
        var visited = 0
        while (queue.isNotEmpty() && visited < ClearBackgroundLogic.MAX_SCANNED_NODES) {
            val node = queue.removeFirst()
            visited++
            val description = try {
                node.contentDescription?.toString()
            } catch (throwable: Throwable) {
                null
            }
            val match = ClearBackgroundLogic.match(description)
            if (match != null) matches += node to match
            val childCount = try {
                node.childCount
            } catch (throwable: Throwable) {
                0
            }
            for (index in 0 until childCount) {
                val child = try {
                    node.getChild(index)
                } catch (throwable: Throwable) {
                    null
                } ?: continue
                queue.addLast(child)
            }
        }
        if (matches.isEmpty()) return false
        val bestScore = ClearBackgroundLogic.bestScore(matches.map { it.second }) ?: return false
        val best = matches.filter { it.second.score == bestScore }
        if (best.size != 1) return false
        return clickNode(best.single().first)
    }

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 8) {
            val target = current
            val enabled = try {
                target.isEnabled
            } catch (throwable: Throwable) {
                false
            }
            val clickable = try {
                target.isClickable
            } catch (throwable: Throwable) {
                false
            }
            if (enabled && clickable) {
                val clicked = try {
                    target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                } catch (throwable: Throwable) {
                    LocalLog.error(ID, "ACTION_CLICK", throwable)
                    false
                }
                if (clicked) return true
            }
            current = try {
                target.parent
            } catch (throwable: Throwable) {
                null
            }
            depth++
        }
        return false
    }

    private fun dispatchTap(service: AccessibilityService, x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, TAP_DURATION_MS))
            .build()
        return try {
            service.dispatchGesture(gesture, null, null)
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "dispatchGesture", throwable)
            false
        }
    }

    private fun resolveLauncherPackage(context: Context): String? {
        return try {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            resolved?.activityInfo?.packageName
                ?: pm.queryIntentActivities(intent, 0).firstOrNull()?.activityInfo?.packageName
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "resolveLauncher", throwable)
            null
        }
    }

    private fun isLandscape(service: AccessibilityService): Boolean {
        return service.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    }

    private fun displaySize(service: AccessibilityService): Pair<Int, Int> {
        return try {
            val windowManager = service.getSystemService(WindowManager::class.java)
            val metrics = windowManager?.let {
                WindowCompat.readScreenMetrics(service, it)
            }
            if (metrics != null && metrics.widthPx > 0 && metrics.heightPx > 0) {
                metrics.widthPx to metrics.heightPx
            } else {
                val dm = service.resources.displayMetrics
                dm.widthPixels to dm.heightPixels
            }
        } catch (throwable: Throwable) {
            val dm = service.resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }
    }

    private fun showContextToast(context: Context, messageRes: Int) {
        runCatching {
            Toast.makeText(context.applicationContext, messageRes, Toast.LENGTH_SHORT).show()
        }
    }

    private companion object {
        const val ID = "clearbg"
        const val TAG_CLEAR_TIMEOUT = "clearbg.clear.timeout"
        const val TAG_CLEAR_RETRY = "clearbg.clear.retry"
        const val RETRY_DELAY_MS = 250L
        const val MAX_SCAN_RETRIES = 1
        const val TAG_CALIBRATION_SHOW = "clearbg.calibration.show"
        const val TAG_CALIBRATION_TIMEOUT = "clearbg.calibration.timeout"
        const val TAP_DURATION_MS = 60L
        const val CALIBRATION_OPEN_DELAY_MS = 350L
        const val CALIBRATION_TIMEOUT_MS = 20000L
    }
}
