package app.takt.widget

import android.content.Context
import app.takt.ScheduleFormat

enum class WidgetType { TODAY, NEXT, DAY, WEEK }

fun providerClass(type: WidgetType): Class<*> = when (type) {
    WidgetType.TODAY -> TodayWidget::class.java
    WidgetType.NEXT -> NextWidget::class.java
    WidgetType.DAY -> DayWidget::class.java
    WidgetType.WEEK -> WeekWidget::class.java
}

/** Per-widget configuration: chosen weekday for the day widget (AUTO_DAY = follow today). */
object WidgetPrefs {
    private const val PREFS = "widget_prefs"
    const val AUTO_DAY = 0

    // v2 key: widgets pinned by the old version (which always stored a fixed day) migrate to auto mode.
    private fun key(appWidgetId: Int) = "day_v2_$appWidgetId"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun setDay(context: Context, appWidgetId: Int, dayOfWeek: Int) {
        val value = if (dayOfWeek == AUTO_DAY) AUTO_DAY else dayOfWeek.coerceIn(1, 7)
        prefs(context).edit().putInt(key(appWidgetId), value).apply()
    }

    /** Returns 0 for automatic "today" mode or 1..7 for a pinned weekday. */
    fun getDay(context: Context, appWidgetId: Int): Int =
        prefs(context).getInt(key(appWidgetId), AUTO_DAY).coerceIn(0, 7)

    /** Resolves the day actually shown right now; auto mode follows the current weekday. */
    fun resolveDay(context: Context, appWidgetId: Int): Int {
        val day = getDay(context, appWidgetId)
        return if (day == AUTO_DAY) ScheduleFormat.todayDayOfWeek() else day
    }

    fun clear(context: Context, appWidgetId: Int) {
        prefs(context).edit().remove(key(appWidgetId)).remove("day_$appWidgetId").apply()
    }
}
