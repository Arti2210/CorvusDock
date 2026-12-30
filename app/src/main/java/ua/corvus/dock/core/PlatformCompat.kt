package ua.corvus.dock.core

data class LegacyInsets(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

object PlatformCompat {
    const val SDK_R = 30
    const val SDK_S = 31
    const val SDK_TIRAMISU = 33
    const val SDK_UPSIDE_DOWN_CAKE = 34
    const val SDK_BAKLAVA = 36

    fun supportsWindowMetrics(sdkInt: Int): Boolean = sdkInt >= SDK_R

    fun supportsRoundedCorner(sdkInt: Int): Boolean = sdkInt >= SDK_S

    fun supportsVibratorManager(sdkInt: Int): Boolean = sdkInt >= SDK_S

    fun supportsSystemActions(sdkInt: Int): Boolean = sdkInt >= SDK_R

    fun supportsRootSurfaceTouchableRegion(sdkInt: Int): Boolean = sdkInt >= SDK_TIRAMISU

    fun supportsRequestAddTile(sdkInt: Int): Boolean = sdkInt >= SDK_TIRAMISU

    fun requiresNotificationPermission(sdkInt: Int): Boolean = sdkInt >= SDK_TIRAMISU

    fun notificationsGrantedByDefault(sdkInt: Int): Boolean = sdkInt < SDK_TIRAMISU

    fun supportsPerAppLocale(sdkInt: Int): Boolean = sdkInt >= SDK_TIRAMISU

    fun supportsImeInsets(sdkInt: Int): Boolean = sdkInt >= SDK_R

    fun supportsAlwaysCutoutMode(sdkInt: Int): Boolean = sdkInt >= SDK_R

    fun supportsSystemPalette(sdkInt: Int): Boolean = sdkInt >= SDK_S

    fun supportsStartActivityAndCollapsePendingIntent(sdkInt: Int): Boolean =
        sdkInt >= SDK_UPSIDE_DOWN_CAKE

    fun legacyInsets(
        widthPx: Int,
        heightPx: Int,
        usableWidthPx: Int,
        usableHeightPx: Int,
        statusBarHeightPx: Int,
    ): LegacyInsets {
        if (widthPx <= 0 || heightPx <= 0) {
            return LegacyInsets(0, 0, 0, 0)
        }
        val horizontal = (widthPx - usableWidthPx).coerceAtLeast(0)
        val vertical = (heightPx - usableHeightPx).coerceAtLeast(0)
        val top = vertical.coerceAtMost(statusBarHeightPx.coerceAtLeast(0))
        return if (widthPx > heightPx) {
            LegacyInsets(left = 0, top = top, right = horizontal, bottom = 0)
        } else {
            LegacyInsets(left = 0, top = top, right = 0, bottom = (vertical - top).coerceAtLeast(0))
        }
    }
}
