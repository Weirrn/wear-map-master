package com.stillecho.wearmap.core.haptics

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.stillecho.wearmap.domain.repository.HapticFeedbackManager

class AndroidHapticFeedbackManager(context: Context) : HapticFeedbackManager {
    private val vibrator: Vibrator =
        context.getSystemService(VibratorManager::class.java).defaultVibrator

    override fun earlyTurn() = vibrate(longArrayOf(0, 45), intArrayOf(0, 120))

    override fun imminentTurn() = vibrate(longArrayOf(0, 55, 65, 55), intArrayOf(0, 180, 0, 180))

    override fun offRoute() = vibrate(longArrayOf(0, 260), intArrayOf(0, 190))

    override fun arrival() = vibrate(
        longArrayOf(0, 65, 80, 65, 80, 65),
        intArrayOf(0, 140, 0, 140, 0, 140),
    )

    override fun gpsWarning() = vibrate(longArrayOf(0, 180), intArrayOf(0, 90))

    override fun uiTick() = vibrate(longArrayOf(0, 22), intArrayOf(0, 55))

    override fun recordingToggle() = vibrate(longArrayOf(0, 70), intArrayOf(0, 150))

    private fun vibrate(timings: LongArray, amplitudes: IntArray) {
        if (!vibrator.hasVibrator()) return
        vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }
}
