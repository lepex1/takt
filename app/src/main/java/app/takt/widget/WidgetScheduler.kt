package app.takt.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build

/** Schedules one exact tick at the next minute boundary while any widget exists. */
object WidgetScheduler {
    const val ACTION_TICK = "app.takt.action.TICK"
    private const val REQUEST_TICK = 9001

    fun hasAnyWidget(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return WidgetType.entries.any { type ->
            manager.getAppWidgetIds(ComponentName(context, providerClass(type))).isNotEmpty()
        }
    }

    fun scheduleNext(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = tickPendingIntent(context)
        if (!hasAnyWidget(context)) {
            runCatching { alarm.cancel(pending) }
            return
        }
        val now = System.currentTimeMillis()
        val nextMinute = (now / 60_000L + 1) * 60_000L + 500L
        try {
            if (Build.VERSION.SDK_INT >= 31 && !alarm.canScheduleExactAlarms()) {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMinute, pending)
            } else {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMinute, pending)
            }
        } catch (_: SecurityException) {
            runCatching { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMinute, pending) }
        } catch (_: Exception) {
            // Best effort: the launcher updatePeriodMillis still refreshes the widget occasionally.
        }
    }

    private fun tickPendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_TICK,
            Intent(context, WidgetTickReceiver::class.java).setAction(ACTION_TICK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
