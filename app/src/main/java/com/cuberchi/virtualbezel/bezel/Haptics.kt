package com.cuberchi.virtualbezel.bezel

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Thin wrapper around the vibrator so the overlay does not care about API levels. */
class Haptics(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
            ?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val tickEffect: VibrationEffect = VibrationEffect.createOneShot(8L, 80)
    private val bumpEffect: VibrationEffect = VibrationEffect.createOneShot(35L, 180)

    fun tick() = vibrate(tickEffect)

    fun bump() = vibrate(bumpEffect)

    private fun vibrate(effect: VibrationEffect) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        runCatching { v.vibrate(effect) }
    }
}
