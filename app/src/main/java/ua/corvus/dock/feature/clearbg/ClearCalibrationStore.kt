package ua.corvus.dock.feature.clearbg

import android.content.Context

class ClearCalibrationStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ClearCalibration {
        return ClearCalibration(
            portrait = loadPoint(KEY_PORTRAIT_X, KEY_PORTRAIT_Y),
            landscape = loadPoint(KEY_LANDSCAPE_X, KEY_LANDSCAPE_Y),
        )
    }

    fun save(isLandscape: Boolean, point: CalPoint) {
        val safe = ClearBackgroundLogic.sanitizePoint(point.fx, point.fy) ?: return
        val editor = prefs.edit()
        if (isLandscape) {
            editor.putFloat(KEY_LANDSCAPE_X, safe.fx).putFloat(KEY_LANDSCAPE_Y, safe.fy)
        } else {
            editor.putFloat(KEY_PORTRAIT_X, safe.fx).putFloat(KEY_PORTRAIT_Y, safe.fy)
        }
        editor.apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun loadPoint(keyX: String, keyY: String): CalPoint? {
        if (!prefs.contains(keyX) || !prefs.contains(keyY)) return null
        return runCatching {
            ClearBackgroundLogic.sanitizePoint(
                prefs.getFloat(keyX, Float.NaN),
                prefs.getFloat(keyY, Float.NaN),
            )
        }.getOrNull()
    }

    companion object {
        const val PREFS_NAME = "corvus_clearbg"
        private const val KEY_PORTRAIT_X = "corvus.clearbg.calibration.portrait.x"
        private const val KEY_PORTRAIT_Y = "corvus.clearbg.calibration.portrait.y"
        private const val KEY_LANDSCAPE_X = "corvus.clearbg.calibration.landscape.x"
        private const val KEY_LANDSCAPE_Y = "corvus.clearbg.calibration.landscape.y"
    }
}
