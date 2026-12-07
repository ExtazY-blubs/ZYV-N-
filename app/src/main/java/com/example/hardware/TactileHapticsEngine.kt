package com.example.hardware

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Nothing-inspired mechanical tactile haptics engine using Android 11+ VibrationEffect primitives
 * with safe fallbacks on older APIs and zero crashes on devices without vibration hardware.
 */
class TactileHapticsEngine(context: Context) {

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun tickWatchCrown() {
        performPrimitiveOrFallback(
            primitiveId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) VibrationEffect.Composition.PRIMITIVE_TICK else -1,
            scale = 0.55f,
            fallbackMs = 8L,
            fallbackAmp = 70
        )
    }

    fun lowTickDetent() {
        performPrimitiveOrFallback(
            primitiveId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) VibrationEffect.Composition.PRIMITIVE_LOW_TICK else -1,
            scale = 0.85f,
            fallbackMs = 16L,
            fallbackAmp = 140
        )
    }

    fun machinedClick() {
        performPrimitiveOrFallback(
            primitiveId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) VibrationEffect.Composition.PRIMITIVE_CLICK else -1,
            scale = 0.9f,
            fallbackMs = 12L,
            fallbackAmp = 120
        )
    }

    private fun performPrimitiveOrFallback(
        primitiveId: Int,
        scale: Float,
        fallbackMs: Long,
        fallbackAmp: Int
    ) {
        val vib = vibrator ?: return
        runCatching {
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && primitiveId >= 0) {
                val supported = vib.areAllPrimitivesSupported(primitiveId)
                if (supported) {
                    val comp = VibrationEffect.startComposition()
                        .addPrimitive(primitiveId, scale)
                        .compose()
                    vib.vibrate(comp)
                    return
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(fallbackMs, fallbackAmp))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(fallbackMs)
            }
        }
    }
}
