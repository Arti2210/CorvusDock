package ua.corvus.dock.core

import android.content.Context
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RequiresApi

object VibratorCompat {
    fun systemVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            systemVibratorApi31(context)
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun systemVibratorApi31(context: Context): Vibrator? {
        return context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    }
}
