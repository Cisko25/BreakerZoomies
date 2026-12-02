package com.breakerzoomies.game.feedback

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.breakerzoomies.shared.sim.SimEventType

class FeedbackManager(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val toneGenerator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, 60)
    }.getOrNull()

    fun trigger(event: SimEventType, soundEnabled: Boolean = true) {
        when (event) {
            SimEventType.HIT -> {
                vibrateOneShot(18L, 110)
                if (soundEnabled) playTone(ToneGenerator.TONE_PROP_ACK, 45)
            }
            SimEventType.LAYER_JUMP_UP -> {
                vibrateOneShot(24L, 140)
                if (soundEnabled) playTone(ToneGenerator.TONE_PROP_BEEP2, 70)
            }
            SimEventType.LAYER_JUMP_DOWN -> {
                vibrateOneShot(14L, 80)
                if (soundEnabled) playTone(ToneGenerator.TONE_PROP_BEEP, 40)
            }
            SimEventType.LAYER_BLOCKED, SimEventType.OUT_OF_RANGE_LAYER -> {
                vibrateOneShot(32L, 180)
                if (soundEnabled) playTone(ToneGenerator.TONE_PROP_NACK, 90)
            }
        }
    }

    private fun playTone(toneType: Int, durationMs: Int) {
        runCatching { toneGenerator?.startTone(toneType, durationMs) }
    }

    private fun vibrateOneShot(durationMs: Long, amplitude: Int) {
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
        }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
    }
}
