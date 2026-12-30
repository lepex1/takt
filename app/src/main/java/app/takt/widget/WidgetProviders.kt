package app.takt.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import app.takt.MainActivity

/** Four widget entries share the same provider logic and differ only by [type]. */
abstract class BaseScheduleWidget : AppWidgetProvider() {
    abstract val type: WidgetType

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.updateWidgets(context, type, appWidgetIds)
        WidgetScheduler.scheduleNext(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        WidgetUpdater.updateWidgets(context, type, intArrayOf(appWidgetId))
    }

    override fun onEnabled(context: Context) {
        WidgetScheduler.scheduleNext(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        if (type == WidgetType.DAY) {
            appWidgetIds.forEach { WidgetPrefs.clear(context, it) }
        }
        WidgetScheduler.scheduleNext(context)
    }
}

class TodayWidget : BaseScheduleWidget() {
    override val type = WidgetType.TODAY
}

class NextWidget : BaseScheduleWidget() {
    override val type = WidgetType.NEXT
}

class DayWidget : BaseScheduleWidget() {
    override val type = WidgetType.DAY
}

class WeekWidget : BaseScheduleWidget() {
    override val type = WidgetType.WEEK
}
