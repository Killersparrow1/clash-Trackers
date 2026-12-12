package com.killersparrow1.clashtrackers.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings

/**
 * A short "magnetic snap" for a card carousel: two vibration primitives back to back, a light tick and a firm click, whose
 * order follows the swipe so it feels like the card travels into its slot. Needs primitive support (Android 11+ and a
 * vibration motor that has them); [snap] returns false otherwise and the caller keeps its ordinary haptic.
 */
object PagerHaptics {
    /** [forward] = the next card (a swipe to the left): click then tick. Previous card (swipe right): tick then click. */
    fun snap(context: Context, forward: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        // Follows the system "touch feedback" switch.
        if (Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return true
        val vibrator = vibrator(context) ?: return false
        val tick = VibrationEffect.Composition.PRIMITIVE_TICK
        val click = VibrationEffect.Composition.PRIMITIVE_CLICK
        if (!vibrator.areAllPrimitivesSupported(tick, click)) return false
        val effect = VibrationEffect.startComposition().apply {
            if (forward) {
                addPrimitive(click, 1.0f)
                addPrimitive(tick, 0.5f, 4)
            } else {
                addPrimitive(tick, 0.5f)
                addPrimitive(click, 1.0f, 4)
            }
        }.compose()
        vibrator.vibrate(effect)
        return true
    }

    private fun vibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
}
