package ua.corvus.dock.feature.improvements

object TouchZoneModel {
    const val MIN_EXTRA_DP = 0f
    const val MAX_EXTRA_DP = 16f

    fun clampExtraDp(raw: Float): Float {
        if (raw.isNaN()) return 0f
        return raw.coerceIn(MIN_EXTRA_DP, MAX_EXTRA_DP)
    }

    fun isEnabled(settings: ImprovementsSettings): Boolean {
        return settings.touchZoneEnabled && clampExtraDp(settings.touchZoneExtraDp) > 0f
    }

    fun extraPx(extraDp: Float, density: Float): Float {
        val clampedDp = clampExtraDp(extraDp)
        val safeDensity = if (density.isFinite() && density > 0f) density else 0f
        return clampedDp * safeDensity
    }

    fun touchRadiusPx(circleRadiusPx: Float, extraDp: Float, density: Float): Float {
        val base = if (circleRadiusPx.isFinite() && circleRadiusPx > 0f) circleRadiusPx else 0f
        return base + extraPx(extraDp, density)
    }
}
