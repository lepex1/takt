package app.takt.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import app.takt.Lesson
import app.takt.ScheduleFormat
import app.takt.ScheduleRepository
import app.takt.WIDGET_COUNTDOWN_MINUTES
import java.time.Instant
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Schedules midnight changes and ticks for visible countdowns. */
object WidgetScheduler {
    const val ACTION_TICK = "app.takt.action.TICK"
    private const val REQUEST_TICK = 9001

    fun scheduleNext(context: Context, clock: ZonedDateTime = ZonedDateTime.now()) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val date = clock.toLocalDate()
        val today = clock.dayOfWeek.value
        val pending = tickPendingIntent(context)
        val manager = AppWidgetManager.getInstance(context)
        val dayIds = manager.widgetIds(context, WidgetType.DAY)
        val hasCountdownWidget = manager.widgetIds(context, WidgetType.TODAY).isNotEmpty() ||
            manager.widgetIds(context, WidgetType.NEXT).isNotEmpty() ||
            dayIds.any { WidgetPrefs.resolveDay(context, it, today) == today }
        if (!hasCountdownWidget && dayIds.isEmpty() && manager.widgetIds(context, WidgetType.WEEK).isEmpty()) {
            runCatching { alarm.cancel(pending) }
            return
        }

        val fullUpdateDue = !WidgetPrefs.wasFullyUpdatedOn(context, date)
        val lessons = if (hasCountdownWidget && !fullUpdateDue) {
            ScheduleRepository.get(context).get().activeProfile().lessonsFor(today)
        } else null
        val triggerAt = nextAlarmTime(clock, fullUpdateDue, lessons).toEpochMilli() + 500L
        try {
            if (Build.VERSION.SDK_INT >= 31 && !alarm.canScheduleExactAlarms()) {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        } catch (_: SecurityException) {
            runCatching { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending) }
        } catch (_: Exception) {
            // Best effort: the launcher updatePeriodMillis still refreshes the widget occasionally.
        }
    }

    internal fun nextAlarmTime(
        clock: ZonedDateTime,
        fullUpdateDue: Boolean,
        countdownLessons: List<Lesson>?
    ): Instant {
        if (fullUpdateDue) return clock.toInstant()
        val midnight = clock.toLocalDate().plusDays(1).atStartOfDay(clock.zone).toInstant()
        if (countdownLessons == null) return midnight

        val nowMinutes = clock.hour * 60 + clock.minute
        val nextUpdate = nextUpdateMinute(countdownLessons, nowMinutes)?.let { minute ->
            clock.truncatedTo(ChronoUnit.MINUTES).plusMinutes((minute - nowMinutes).toLong()).toInstant()
        }
        // Recompute if the local clock jumps before a countdown starts.
        val clockChange = clock.zone.rules.nextTransition(clock.toInstant())?.instant
        return minOf(midnight, nextUpdate ?: midnight, clockChange ?: midnight)
    }

    internal fun nextUpdateMinute(lessons: List<Lesson>, nowMinutes: Int): Int? {
        val moment = ScheduleFormat.dayMoment(lessons, nowMinutes)
        if (moment.currentIndex >= 0) return nowMinutes + 1
        val next = lessons.getOrNull(moment.nextIndex) ?: return null
        return maxOf(nowMinutes + 1, next.startMin - WIDGET_COUNTDOWN_MINUTES)
    }

    private fun tickPendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_TICK,
            Intent(context, WidgetTickReceiver::class.java).setAction(ACTION_TICK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
