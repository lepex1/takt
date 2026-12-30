package app.takt.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Minute tick: refresh every widget instance and schedule the next tick. */
class WidgetTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WidgetScheduler.ACTION_TICK) return
        WidgetUpdater.updateAll(context)
        WidgetScheduler.scheduleNext(context)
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
                WidgetUpdater.updateAll(context)
                WidgetScheduler.scheduleNext(context)
            }
        }
    }
}
