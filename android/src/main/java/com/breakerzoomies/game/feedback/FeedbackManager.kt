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
                vibrateOneShot(16L, 100)
                if (soundEnabled) playTone(ToneGenerator.TONE_PROP_ACK, 40)
            }
            SimEventType.SKILL_CAST -> {
                vibrateOneShot(20L, 130)
                if (soundEnabled) playTone(ToneGenerator.TONE_PROP_BEEP, 55)
            }
            SimEventType.LAYER_JUMP_UP, SimEventType.NINE_LIVES -> {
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
            SimEventType.BUSTED -> {
                vibrateWaveform(longArrayOf(0, 70, 50, 120), intArrayOf(0, 220, 0, 255))
                if (soundEnabled) playTone(ToneGenerator.TONE_CDMA_SOFT_ERROR_LITE, 240)
            }
            SimEventType.OWNER_LURED -> {
                vibrateOneShot(20L, 110)
                if (soundEnabled) playTone(ToneGenerator.TONE_SUP_PIP, 60)
            }
            SimEventType.TREAT_TIME_START -> {
                vibrateWaveform(longArrayOf(0, 35, 35, 65), intArrayOf(0, 150, 0, 210))
                if (soundEnabled) playTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 160)
            }
            SimEventType.TREAT_TIME_WON, SimEventType.HERO_KILL, SimEventType.TOWER_DOWN -> {
                vibrateWaveform(longArrayOf(0, 35, 35, 80), intArrayOf(0, 180, 0, 240))
                if (soundEnabled) playTone(ToneGenerator.TONE_PROP_BEEP2, 180)
            }
            SimEventType.MATCH_WON -> {
                vibrateWaveform(longArrayOf(0, 50, 40, 80, 40, 120), intArrayOf(0, 180, 0, 220, 0, 255))
                if (soundEnabled) playTone(ToneGenerator.TONE_CDMA_CONFIRM, 280)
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

    private fun vibrateWaveform(timings: LongArray, amplitudes: IntArray) {
        runCatching {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
    }
}
