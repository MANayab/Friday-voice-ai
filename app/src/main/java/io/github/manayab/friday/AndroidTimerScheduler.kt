package io.github.manayab.friday

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import io.github.manayab.friday.core.tools.TimerScheduler

/** Sends timer requests to a system Clock app; Friday does not run its own countdown. */
class AndroidTimerScheduler(
    private val context: Context
) : TimerScheduler {
    override fun start(durationSeconds: Long): Boolean {
        if (durationSeconds !in 1L..MAX_TIMER_SECONDS) return false

        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, durationSeconds.toInt())
            putExtra(AlarmClock.EXTRA_MESSAGE, "Friday timer")
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        }

        if (intent.resolveActivity(context.packageManager) == null) return false

        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private companion object {
        const val MAX_TIMER_SECONDS = 86_400L
    }
}
