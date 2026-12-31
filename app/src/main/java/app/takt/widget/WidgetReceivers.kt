package app.takt.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime

/** Refreshes countdowns or all widgets after the date rolls over. */
class WidgetTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WidgetScheduler.ACTION_TICK) return
        val clock = ZonedDateTime.now()
        if (WidgetPrefs.wasFullyUpdatedOn(context, clock.toLocalDate())) {
            WidgetUpdater.updateCountdowns(context, clock)
        } else {
            WidgetUpdater.updateAll(context, clock)
        }
        // Schedule from the rendered time so a slow render cannot skip a state transition.
        WidgetScheduler.scheduleNext(context, clock)
    }
}

/** Boot, clock/timezone changes and app updates keep widgets and alarms alive. */
class ScheduleEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                val clock = ZonedDateTime.now()
                WidgetUpdater.updateAll(context, clock)
                WidgetScheduler.scheduleNext(context, clock)
            }
        }
    }
}
