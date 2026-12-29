package com.acf.standalone.studio.core

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.acf.standalone.v9.engine.NexoraV9AppSettings

/**
 * Global Touch / Haptic Feedback controller with live ON/OFF toggle persisted in App Settings.
 * Wire every Studio button, slider snap, split, delete, and export finish through this singleton.
 */
object StudioHaptics {
    var enabled by mutableStateOf(true)
        private set

    fun init(context: Context) {
        enabled = NexoraV9AppSettings.load(context).hapticsEnabled
    }

    fun setEnabled(context: Context, on: Boolean) {
        enabled = on
        val cur = NexoraV9AppSettings.load(context)
        NexoraV9AppSettings.save(context, cur.copy(hapticsEnabled = on))
    }

    fun tap(context: Context, view: View? = null) {
        if (!enabled) return
        if (view != null && view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)) return
        vibrateMs(context, 12L, 70)
    }

    fun tick(context: Context, view: View? = null) {
        if (!enabled) return
        if (view != null && view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)) return
        vibrateMs(context, 6L, 50)
    }

    fun heavy(context: Context, view: View? = null) {
        if (!enabled) return
        if (view != null && view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)) return
        vibrateMs(context, 28L, 140)
    }

    private fun vibrateMs(context: Context, durationMs: Long, amplitude: Int) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255))
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        }
    }
}

@Composable
fun rememberHapticTap(context: Context, view: View? = null): (() -> Unit) = {
    StudioHaptics.tap(context, view)
}
