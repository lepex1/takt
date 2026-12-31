package app.takt.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import java.time.LocalDate

enum class WidgetType { TODAY, NEXT, DAY, WEEK }

fun providerClass(type: WidgetType): Class<*> = when (type) {
    WidgetType.TODAY -> TodayWidget::class.java
    WidgetType.NEXT -> NextWidget::class.java
    WidgetType.DAY -> DayWidget::class.java
    WidgetType.WEEK -> WeekWidget::class.java
}

internal fun AppWidgetManager.widgetIds(context: Context, type: WidgetType): IntArray =
    getAppWidgetIds(ComponentName(context, providerClass(type)))

/** Per-widget configuration: chosen weekday for the day widget (AUTO_DAY = follow today). */
object WidgetPrefs {
    private const val PREFS = "widget_prefs"
    private const val FULL_UPDATE_DAY = "full_update_day"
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
    fun resolveDay(context: Context, appWidgetId: Int, today: Int): Int {
        val day = getDay(context, appWidgetId)
        return if (day == AUTO_DAY) today else day
    }

    fun clear(context: Context, appWidgetId: Int) {
        prefs(context).edit().remove(key(appWidgetId)).remove("day_$appWidgetId").apply()
    }

    fun wasFullyUpdatedOn(context: Context, date: LocalDate): Boolean =
        prefs(context).getLong(FULL_UPDATE_DAY, Long.MIN_VALUE) == date.toEpochDay()

    fun recordFullUpdate(context: Context, date: LocalDate) {
        prefs(context).edit().putLong(FULL_UPDATE_DAY, date.toEpochDay()).apply()
    }
}
