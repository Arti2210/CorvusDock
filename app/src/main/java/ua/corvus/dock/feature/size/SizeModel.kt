package ua.corvus.dock.feature.size

import kotlin.math.roundToInt

object SizeModel {
    const val MIN_DIAMETER_DP = 20
    const val MAX_DIAMETER_DP = 88
    const val DEFAULT_DIAMETER_DP = 34
    const val MIDDLE_SLIDER = 0.5f

    private const val LOWER_SPAN_DP = 28f
    private const val UPPER_SPAN_DP = 108f
    private const val MARGIN_RADIUS_FACTOR = 0.5f

    fun sizeFromSlider(slider: Float): Int {
        val clamped = if (slider.isNaN()) MIDDLE_SLIDER else slider.coerceIn(0f, 1f)
        val raw = if (clamped <= MIDDLE_SLIDER) {
            MIN_DIAMETER_DP + LOWER_SPAN_DP * clamped
        } else {
            DEFAULT_DIAMETER_DP + UPPER_SPAN_DP * (clamped - MIDDLE_SLIDER)
        }
        return raw.roundToInt().coerceIn(MIN_DIAMETER_DP, MAX_DIAMETER_DP)
    }

    fun sliderFromSize(sizeDp: Float): Float {
        val normalized = normalizedDiameter(sizeDp)
        return if (normalized <= DEFAULT_DIAMETER_DP) {
            (normalized - MIN_DIAMETER_DP) / LOWER_SPAN_DP
        } else {
            MIDDLE_SLIDER + (normalized - DEFAULT_DIAMETER_DP) / UPPER_SPAN_DP
        }
    }

    fun normalizedDiameter(sizeDp: Float): Float {
        val finite = if (sizeDp.isFinite()) sizeDp else DEFAULT_DIAMETER_DP.toFloat()
        return finite.roundToInt()
            .coerceIn(MIN_DIAMETER_DP, MAX_DIAMETER_DP)
            .toFloat()
    }

    fun marginForDiameter(diameterDp: Float): Float {
        val diameter = normalizedDiameter(diameterDp)
        return diameter / 2f * MARGIN_RADIUS_FACTOR
    }
}
