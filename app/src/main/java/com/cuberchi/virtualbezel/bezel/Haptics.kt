package com.cuberchi.virtualbezel.bezel

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Very short ticks for the bezel. A rotor (ERM) motor needs a short pulse — a long one spins the
 * mass up and down and feels/sounds like a rattle, which is exactly what we want to avoid here.
 */
class Haptics(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
            ?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var tickEffect: VibrationEffect? = null
    private var tickAmplitude = -1
    private var tickDuration = -1L

    /** One pulse; [amplitude] is 1..255, [durationMs] 10..60 ms. */
    fun tick(amplitude: Int, durationMs: Int) {
        val amp = if (supportsAmplitude) amplitude.coerceIn(1, 255) else 255
        val duration = durationMs.coerceIn(5, 100).toLong()
        if (amp != tickAmplitude || duration != tickDuration) {
            tickAmplitude = amp
            tickDuration = duration
            tickEffect = VibrationEffect.createOneShot(duration, amp)
        }
        vibrate(tickEffect)
    }

    private val supportsAmplitude: Boolean =
        runCatching { vibrator?.hasAmplitudeControl() == true }.getOrDefault(false)

    /** Slightly longer confirmation pulse (region failure, etc.). */
    fun bump() {
        vibrate(VibrationEffect.createOneShot(18L, 200))
    }

    private fun vibrate(effect: VibrationEffect?) {
        val v = vibrator ?: return
        if (effect == null) return
        if (!v.hasVibrator()) return
        runCatching { v.vibrate(effect) }
    }

    companion object {
        const val DEFAULT_DURATION_MS = 20
    }
}
