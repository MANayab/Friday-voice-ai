package io.github.manayab.friday

import android.os.CountDownTimer
import io.github.manayab.friday.core.tools.TimerScheduler

/** In-process timer for the test screen; it is cancelled when the activity is destroyed. */
class AndroidTimerScheduler(
    private val onTimerFinished: () -> Unit
) : TimerScheduler {
    private var activeTimer: CountDownTimer? = null

    override fun start(durationSeconds: Long, onFinished: () -> Unit) {
        activeTimer?.cancel()
        activeTimer = object : CountDownTimer(durationSeconds * 1_000L, 1_000L) {
            override fun onTick(millisUntilFinished: Long) = Unit

            override fun onFinish() {
                activeTimer = null
                onFinished()
                onTimerFinished()
            }
        }.start()
    }

    fun cancel() {
        activeTimer?.cancel()
        activeTimer = null
    }
}
