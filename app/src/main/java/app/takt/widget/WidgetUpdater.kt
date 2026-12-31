package app.takt.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import app.takt.DayMoment
import app.takt.Lesson
import app.takt.MainActivity
import app.takt.Profile
import app.takt.R
import app.takt.ScheduleFormat
import app.takt.ScheduleRepository
import app.takt.WIDGET_COUNTDOWN_MINUTES
import java.time.ZonedDateTime
import kotlin.math.roundToInt

private data class WidgetPalette(
    val onSurface: Int,
    val onSurfaceVariant: Int,
    val primary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val tertiary: Int,
    val onTertiaryContainer: Int,
    val onTutorChip: Int,
    val onActiveChip: Int,
    val chipText: Int,
    val track: Int
)

private fun withAlpha(color: Int, alpha: Float): Int {
    val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
    return (color and 0x00FFFFFF) or (a shl 24)
}

private fun widgetPalette(context: Context): WidgetPalette {
    val onSurface = context.getColor(R.color.widget_on_surface)
    return WidgetPalette(
        onSurface = onSurface,
        onSurfaceVariant = context.getColor(R.color.widget_on_surface_variant),
        primary = context.getColor(R.color.widget_primary),
        primaryContainer = context.getColor(R.color.widget_primary_container),
        onPrimaryContainer = context.getColor(R.color.widget_on_primary_container),
        tertiary = context.getColor(R.color.widget_tertiary),
        onTertiaryContainer = context.getColor(R.color.widget_on_tertiary_container),
        onTutorChip = context.getColor(R.color.widget_on_tutor_chip),
        onActiveChip = context.getColor(R.color.widget_on_active_chip),
        chipText = context.getColor(R.color.widget_chip_text),
        // Alpha-derived from onSurface so the ring track is always crisp on every OEM theme.
        track = withAlpha(onSurface, 0.18f)
    )
}

/** Renders all four Material You widgets from the active profile. */
object WidgetUpdater {
    private const val PAD_X = 0.044f
    private const val PAD_Y = 0.028f
    private const val PANEL_FRAC = 0.365f
    private const val PANEL_MARGIN = 0.018f
    private const val PANEL_PAD_X = 0.022f
    private const val PANEL_PAD_Y = 0.022f

    private const val DAY_SIZE = 0.026f
    private const val DAY_PAD_X = 0.020f
    private const val DAY_PAD_Y = 0.007f
    private const val PILL_GAP = 0.014f
    private const val GAP_PILL_LINE2 = 0.018f

    private const val LINE2_SIZE = 0.027f
    private const val CLOCK_SIZE = 0.025f
    private const val GAP_LINE2_SUBJ = 0.006f

    private const val SUBJ_SIZE = 0.050f
    private const val SUBJ_ICON = 0.040f
    private const val SUBJ_ICON_GAP = 6f / 400f
    private const val GAP_SUBJ_CAPSULE = 0.020f

    private const val CAPSULE_PAD_X = 0.014f
    private const val CAPSULE_PAD_RIGHT = 0.028f
    private const val CAPSULE_PAD_Y = 0.010f
    private const val CAPSULE_MIN_W = 0.37f
    private const val RING_R = 0.048f
    private const val RING_SW = 0.015f
    private const val RING_TEXT = 0.031f
    private const val RING_UNIT_TEXT = 0.016f
    private const val NEXT_GAP = 0.016f
    private const val NEXT_LABEL_SIZE = 0.024f
    private const val NEXT_VALUE_SIZE = 0.030f

    private const val LIST_SIZE = 0.030f
    private const val LIST_ACTIVE_SCALE = 1.04f
    private const val CHIP_TEXT_SCALE = 0.88f
    private const val CHIP_PAD_X = 0.011f
    private const val CHIP_PAD_Y = 0.003f
    private const val LIST_STEP_CAP = 0.056f

    private const val FALLBACK_W_DP = 320f
    private const val FALLBACK_H_RATIO = 0.545f

    fun updateAll(context: Context, clock: ZonedDateTime) {
        WidgetType.entries.forEach { updateWidgets(context, it, null, clock) }
        WidgetPrefs.recordFullUpdate(context, clock.toLocalDate())
    }

    fun updateCountdowns(context: Context, clock: ZonedDateTime) {
        updateWidgets(context, WidgetType.TODAY, null, clock)
        updateWidgets(context, WidgetType.NEXT, null, clock)
        val today = clock.dayOfWeek.value
        val dayIds = AppWidgetManager.getInstance(context).widgetIds(context, WidgetType.DAY)
            .filter { WidgetPrefs.resolveDay(context, it, today) == today }
            .toIntArray()
        updateWidgets(context, WidgetType.DAY, dayIds, clock)
    }

    fun updateWidgets(
        context: Context,
        type: WidgetType,
        ids: IntArray?,
        clock: ZonedDateTime = ZonedDateTime.now()
    ) {
        val manager = AppWidgetManager.getInstance(context)
        val targetIds = ids ?: manager.widgetIds(context, type)
        if (targetIds.isEmpty()) return

        val profile = ScheduleRepository.get(context).get().activeProfile()
        val today = clock.dayOfWeek.value
        val now = clock.hour * 60 + clock.minute
        val colors = widgetPalette(context)

        for (id in targetIds) {
            when (type) {
                WidgetType.TODAY -> renderCard(context, manager, id, profile, today, true, now, colors)
                WidgetType.DAY -> {
                    val day = WidgetPrefs.resolveDay(context, id, today)
                    renderCard(context, manager, id, profile, day, day == today, now, colors)
                }
                WidgetType.NEXT -> renderNext(context, manager, id, profile, today, now, colors)
                WidgetType.WEEK -> renderWeek(context, manager, id, profile, today, colors)
            }
        }
    }

    private fun renderCard(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        profile: Profile,
        day: Int,
        isToday: Boolean,
        now: Int,
        colors: WidgetPalette
    ) {
        val res = context.resources
        val dm = res.displayMetrics
        val density = dm.density
        val isLand = res.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val options = manager.getAppWidgetOptions(id)
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        val optW = if (isLand) maxW.takeIf { it > 0 } ?: minW else minW.takeIf { it > 0 } ?: maxW
        val optH = if (isLand) minH.takeIf { it > 0 } ?: maxH else maxH.takeIf { it > 0 } ?: minH
        val wDp = if (optW > 0) optW.toFloat() else FALLBACK_W_DP
        val w = (wDp * density).coerceAtLeast(120f)
        val hDp = if (optH > 0) optH.toFloat() else wDp * FALLBACK_H_RATIO
        val h = (hDp * density).coerceAtLeast(w * 0.42f)
        fun f(v: Float) = v * w

        val list = profile.lessonsFor(day)

        val moment = if (isToday) {
            ScheduleFormat.dayMoment(list, now)
        } else {
            DayMoment(-1, if (list.isNotEmpty()) 0 else -1)
        }
        val current = moment.currentIndex
        val next = moment.nextIndex
        val nextRowIndex = if (moment.isBreak) next else -1

        val shown = when {
            current >= 0 -> current
            next >= 0 -> next
            list.isNotEmpty() -> list.size - 1
            else -> -1
        }
        val lesson = if (shown >= 0) list[shown] else null

        val views = RemoteViews(context.packageName, R.layout.widget_schedule)

        val panelMargin = f(PANEL_MARGIN)
        val panelW = w * PANEL_FRAC
        val panelPadX = f(PANEL_PAD_X)
        val panelPadY = f(PANEL_PAD_Y)
        val panelInnerW = (panelW - 2f * panelMargin - 2f * panelPadX).coerceAtLeast(f(0.18f))
        val panelInnerH = (h - 2f * panelMargin - 2f * panelPadY).coerceAtLeast(f(0.20f))
        val leftW = w - panelW
        val leftPadX = f(PAD_X)
        val leftPadY = f(PAD_Y)
        val leftInnerW = (leftW - 2f * leftPadX).coerceAtLeast(f(0.28f))

        views.setViewPadding(
            R.id.w_left_col,
            leftPadX.roundToInt(), leftPadY.roundToInt(), (leftPadX * 0.6f).roundToInt(), leftPadY.roundToInt()
        )
        views.setViewPadding(
            R.id.w_panel,
            panelPadX.roundToInt(), panelPadY.roundToInt(), panelPadX.roundToInt(), panelPadY.roundToInt()
        )

        val tfMedium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val tfBold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val pMedium = Paint().apply { typeface = tfMedium }
        val pBold = Paint().apply { typeface = tfBold }

        val chipPadX = f(CHIP_PAD_X)
        val chipPadY = f(CHIP_PAD_Y)
        val chipGap = 4f * density
        var rowSize = f(LIST_SIZE)
        if (list.isNotEmpty()) {
            while (true) {
                var maxRowW = 0f
                for (i in list.indices) {
                    val rowW = measureRow(
                        i, list[i], rowSize, i == current || i == nextRowIndex,
                        chipPadX, chipGap, pMedium, pBold
                    )
                    if (rowW > maxRowW) maxRowW = rowW
                }
                if (maxRowW <= panelInnerW || rowSize <= f(0.020f)) break
                rowSize -= f(0.0008f)
            }
        }

        var chipSize = rowSize * CHIP_TEXT_SCALE
        var rowMetrics = fontMetrics(rowSize, tfMedium)
        var chipMetrics = fontMetrics(chipSize, tfMedium)
        var rowH = maxOf(
            rowMetrics.descent - rowMetrics.ascent,
            chipMetrics.descent - chipMetrics.ascent + 2f * chipPadY
        )
        val n = list.size
        val rowStep = if (n > 1) minOf(panelInnerH / n, f(LIST_STEP_CAP)) else rowH
        if (n > 1 && rowH > rowStep) {
            val scale = (rowStep / rowH).coerceIn(0.66f, 1f)
            rowSize *= scale
            chipSize = rowSize * CHIP_TEXT_SCALE
            rowMetrics = fontMetrics(rowSize, tfMedium)
            chipMetrics = fontMetrics(chipSize, tfMedium)
            rowH = maxOf(
                rowMetrics.descent - rowMetrics.ascent,
                chipMetrics.descent - chipMetrics.ascent + 2f * chipPadY
            )
        }
        val rowGap = if (n > 1) (rowStep - rowH).coerceAtLeast(0f).roundToInt() else 0

        // Day pill + optional break pill side-by-side.
        val daySize = f(DAY_SIZE)
        val dayPadX = f(DAY_PAD_X)
        val dayPadY = f(DAY_PAD_Y)
        val dayName = ScheduleFormat.dayName(day)
        val breakName = "ПЕРЕМЕНА"
        pBold.textSize = daySize
        pBold.letterSpacing = 0.04f
        val bothFit = pBold.measureText(dayName) + pBold.measureText(breakName) +
            4f * dayPadX + f(PILL_GAP) <= leftInnerW
        pBold.letterSpacing = 0f

        views.setTextViewTextSize(R.id.w_day, TypedValue.COMPLEX_UNIT_PX, daySize)
        views.setViewPadding(
            R.id.w_day,
            dayPadX.roundToInt(), dayPadY.roundToInt(),
            dayPadX.roundToInt(), dayPadY.roundToInt()
        )
        views.setTextColor(R.id.w_day, colors.onPrimaryContainer)
        views.setTextViewText(R.id.w_day, dayName)

        views.setTextViewTextSize(R.id.w_break_pill, TypedValue.COMPLEX_UNIT_PX, daySize)
        views.setViewPadding(
            R.id.w_break_pill,
            dayPadX.roundToInt(), dayPadY.roundToInt(),
            dayPadX.roundToInt(), dayPadY.roundToInt()
        )
        views.setTextColor(R.id.w_break_pill, colors.onTertiaryContainer)
        views.setTextViewText(R.id.w_break_pill, breakName)

        if (moment.isBreak) {
            if (bothFit) {
                views.setViewVisibility(R.id.w_day, View.VISIBLE)
                views.setViewVisibility(R.id.w_break_pill, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.w_day, View.GONE)
                views.setViewVisibility(R.id.w_break_pill, View.VISIBLE)
            }
        } else {
            views.setViewVisibility(R.id.w_day, View.VISIBLE)
            views.setViewVisibility(R.id.w_break_pill, View.GONE)
        }

        // Line 2: room/tutor + clock + time.
        val clockSize = f(CLOCK_SIZE)
        views.setViewPadding(R.id.w_line2, 0, f(GAP_PILL_LINE2).roundToInt(), 0, 0)
        views.setTextViewTextSize(R.id.w_room, TypedValue.COMPLEX_UNIT_PX, f(LINE2_SIZE))
        views.setTextViewTextSize(R.id.w_lesson, TypedValue.COMPLEX_UNIT_PX, f(LINE2_SIZE))
        views.setTextColor(R.id.w_room, colors.onSurfaceVariant)
        views.setTextColor(R.id.w_lesson, colors.onSurfaceVariant)
        views.setInt(R.id.w_clock, "setColorFilter", colors.onSurfaceVariant)
        if (Build.VERSION.SDK_INT >= 31) {
            views.setViewLayoutWidth(R.id.w_clock, clockSize, TypedValue.COMPLEX_UNIT_PX)
            views.setViewLayoutHeight(R.id.w_clock, clockSize, TypedValue.COMPLEX_UNIT_PX)
        }

        // Subject + icon.
        val iconSize = f(SUBJ_ICON)
        val iconGap = f(SUBJ_ICON_GAP)
        val subjMaxW = (leftInnerW - iconSize - iconGap).coerceAtLeast(f(0.22f))
        var subjSize = f(SUBJ_SIZE)
        if (lesson != null) {
            while (subjSize > f(0.028f)) {
                pBold.textSize = subjSize
                if (pBold.measureText(lesson.subject) <= subjMaxW) break
                subjSize -= f(0.002f)
            }
        }
        views.setViewPadding(
            R.id.w_subject_row,
            0, f(GAP_LINE2_SUBJ).roundToInt(), 0, f(GAP_SUBJ_CAPSULE).roundToInt()
        )
        views.setTextViewTextSize(R.id.w_subject, TypedValue.COMPLEX_UNIT_PX, subjSize)
        views.setInt(
            R.id.w_subject_icon,
            "setColorFilter",
            if (moment.isBreak) colors.tertiary else colors.primary
        )
        if (Build.VERSION.SDK_INT >= 31) {
            views.setViewLayoutWidth(R.id.w_subject_icon, iconSize, TypedValue.COMPLEX_UNIT_PX)
            views.setViewLayoutHeight(R.id.w_subject_icon, iconSize, TypedValue.COMPLEX_UNIT_PX)
        }

        if (lesson != null) {
            val left = when {
                lesson.tutor -> "репетитор"
                lesson.room.isNotBlank() -> "каб. ${lesson.room}"
                else -> ""
            }
            views.setTextViewText(R.id.w_room, left)
            views.setTextViewText(R.id.w_lesson, lesson.time)
            views.setViewVisibility(R.id.w_clock, View.VISIBLE)
            views.setTextViewText(R.id.w_subject, lesson.subject)
            views.setTextColor(R.id.w_subject, colors.onSurface)
            views.setImageViewResource(R.id.w_subject_icon, subjectIcon(lesson.subject))
            views.setViewVisibility(R.id.w_subject_icon, View.VISIBLE)
        } else {
            views.setTextViewText(R.id.w_room, "")
            views.setTextViewText(R.id.w_lesson, "")
            views.setViewVisibility(R.id.w_clock, View.GONE)
            views.setTextViewText(R.id.w_subject, "Нет занятий")
            views.setTextColor(R.id.w_subject, colors.onSurfaceVariant)
            views.setViewVisibility(R.id.w_subject_icon, View.GONE)
        }

        // Bottom capsule with crisp progress ring and "Далее".
        val ringSize = f(2f * RING_R + RING_SW)
        val capPadX = f(CAPSULE_PAD_X)
        val capPadRight = f(CAPSULE_PAD_RIGHT)
        val capPadY = f(CAPSULE_PAD_Y)
        val nextGap = f(NEXT_GAP)
        val nextLesson = list.getOrNull(shown + 1)
        val (nextLabel, nextText) = when {
            nextLesson != null -> "Далее" to (nextLesson.displayShort + rowTail(nextLesson))
            isToday && lesson != null && lesson.startMin > now -> "Начало" to lesson.start
            else -> "Далее" to "—"
        }
        val nextMaxW = (leftInnerW - capPadX - capPadRight - ringSize - nextGap - f(0.010f))
            .coerceAtLeast(f(0.10f))
        var nextValSize = f(NEXT_VALUE_SIZE)
        while (nextValSize > f(0.021f)) {
            pMedium.textSize = nextValSize
            if (pMedium.measureText(nextText) <= nextMaxW) break
            nextValSize -= f(0.001f)
        }

        views.setViewPadding(
            R.id.w_bottom,
            capPadX.roundToInt(), capPadY.roundToInt(), capPadRight.roundToInt(), capPadY.roundToInt()
        )
        views.setInt(R.id.w_bottom, "setMinimumWidth", f(CAPSULE_MIN_W).roundToInt())
        views.setViewPadding(R.id.w_next_box, nextGap.roundToInt(), 0, 0, 0)
        views.setTextViewTextSize(R.id.w_next_label, TypedValue.COMPLEX_UNIT_PX, f(NEXT_LABEL_SIZE))
        views.setTextViewTextSize(R.id.w_next_value, TypedValue.COMPLEX_UNIT_PX, nextValSize)
        views.setTextColor(R.id.w_next_label, colors.onSurfaceVariant)
        views.setTextColor(R.id.w_next_value, colors.onSurface)
        views.setTextViewText(R.id.w_next_label, nextLabel)
        views.setTextViewText(R.id.w_next_value, nextText)
        views.setInt(R.id.w_next_value, "setMaxWidth", nextMaxW.roundToInt())

        var minutesText = "—"
        var progress = 0f
        var active = false
        var unitText = "мин"
        if (current >= 0) {
            val l = list[current]
            progress = ((now - l.startMin).toFloat() / l.span.toFloat()).coerceIn(0f, 1f)
            minutesText = (l.endMin - now).coerceAtLeast(0).toString()
            active = true
        } else if (moment.isBreak) {
            progress = moment.breakProgress(now)
            minutesText = moment.breakLeft(now).toString()
            active = true
        } else if (isToday && next >= 0) {
            val until = (list[next].startMin - now).coerceAtLeast(0)
            if (until in 1..WIDGET_COUNTDOWN_MINUTES) {
                if (until >= 60) {
                    minutesText = "${until / 60}ч"
                    unitText = "${until % 60}м"
                } else {
                    minutesText = until.toString()
                }
                active = true
            }
        }

        views.setTextViewTextSize(R.id.w_minutes, TypedValue.COMPLEX_UNIT_PX, f(RING_TEXT))
        views.setTextColor(R.id.w_minutes, colors.onSurface)
        views.setTextViewText(R.id.w_minutes, minutesText)
        views.setTextViewTextSize(R.id.w_minutes_unit, TypedValue.COMPLEX_UNIT_PX, f(RING_UNIT_TEXT))
        views.setTextColor(R.id.w_minutes_unit, colors.onSurfaceVariant)
        views.setTextViewText(R.id.w_minutes_unit, unitText)
        views.setViewVisibility(R.id.w_minutes_unit, if (active) View.VISIBLE else View.GONE)

        if (Build.VERSION.SDK_INT >= 31) {
            views.setViewLayoutWidth(R.id.w_ring_box, ringSize, TypedValue.COMPLEX_UNIT_PX)
            views.setViewLayoutHeight(R.id.w_ring_box, ringSize, TypedValue.COMPLEX_UNIT_PX)
        }
        views.setImageViewBitmap(
            R.id.w_ring,
            ringBitmap(
                ringSize,
                progress,
                active,
                colors.track,
                if (moment.isBreak) colors.tertiary else colors.primary
            )
        )

        // Right panel list with space after dot & right-aligned paren-free chips.
        views.removeAllViews(R.id.w_list)
        if (list.isEmpty()) {
            views.setViewVisibility(R.id.w_list, View.GONE)
            views.setViewVisibility(R.id.w_list_empty, View.VISIBLE)
            views.setTextColor(R.id.w_list_empty, colors.onSurfaceVariant)
            views.setTextViewTextSize(R.id.w_list_empty, TypedValue.COMPLEX_UNIT_PX, f(0.028f))
        } else {
            views.setViewVisibility(R.id.w_list, View.VISIBLE)
            views.setViewVisibility(R.id.w_list_empty, View.GONE)
            for (i in list.indices) {
                val l = list[i]
                val isNow = i == current
                val isNextBreak = i == nextRowIndex
                val isPast = isToday && now >= l.endMin && !isNow
                val row = RemoteViews(context.packageName, R.layout.widget_row)

                val name = "${i + 1}. ${l.displayShort}"
                val emphasized = isNow || isNextBreak
                val nameSize = if (emphasized) rowSize * LIST_ACTIVE_SCALE else rowSize
                val nameText = if (emphasized) {
                    SpannableString(name).apply {
                        setSpan(StyleSpan(Typeface.BOLD), 0, name.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                } else {
                    name
                }
                row.setTextViewText(R.id.w_row_name, nameText)
                row.setTextViewTextSize(R.id.w_row_name, TypedValue.COMPLEX_UNIT_PX, nameSize)
                row.setTextColor(
                    R.id.w_row_name,
                    when {
                        isNow -> colors.primary
                        isNextBreak -> colors.tertiary
                        isPast -> withAlpha(colors.onSurfaceVariant, 0.72f)
                        else -> colors.onSurface
                    }
                )

                val chip = chipLabel(l)
                if (chip != null) {
                    row.setViewVisibility(R.id.w_row_chip, View.VISIBLE)
                    row.setTextViewText(R.id.w_row_chip, chip)
                    row.setTextViewTextSize(R.id.w_row_chip, TypedValue.COMPLEX_UNIT_PX, chipSize)
                    row.setViewPadding(
                        R.id.w_row_chip,
                        chipPadX.roundToInt(), chipPadY.roundToInt(),
                        chipPadX.roundToInt(), chipPadY.roundToInt()
                    )
                    when {
                        isNow -> {
                            row.setInt(R.id.w_row_chip, "setBackgroundResource", R.drawable.widget_chip_active)
                            row.setTextColor(R.id.w_row_chip, colors.onActiveChip)
                        }
                        isNextBreak || (l.tutor && !isPast) -> {
                            row.setInt(R.id.w_row_chip, "setBackgroundResource", R.drawable.widget_chip_tutor)
                            row.setTextColor(R.id.w_row_chip, colors.onTutorChip)
                        }
                        else -> {
                            row.setInt(R.id.w_row_chip, "setBackgroundResource", R.drawable.widget_chip)
                            row.setTextColor(
                                R.id.w_row_chip,
                                if (isPast) withAlpha(colors.onSurfaceVariant, 0.65f) else colors.chipText
                            )
                        }
                    }
                } else {
                    row.setViewVisibility(R.id.w_row_chip, View.GONE)
                }

                row.setViewPadding(R.id.w_row, 0, if (i == 0) 0 else rowGap, 0, 0)
                views.addView(R.id.w_list, row)
            }
        }

        views.setOnClickPendingIntent(R.id.w_root, openApp(context, id))
        manager.updateAppWidget(id, views)
    }

    private fun renderNext(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        profile: Profile,
        today: Int,
        now: Int,
        colors: WidgetPalette
    ) {
        val todayLessons = profile.lessonsFor(today)

        val moment = ScheduleFormat.dayMoment(todayLessons, now)
        val currentLesson = todayLessons.getOrNull(moment.currentIndex)
        val breakNext = if (moment.isBreak) todayLessons.getOrNull(moment.nextIndex) else null
        val nextSlot = if (currentLesson == null && breakNext == null) {
            ScheduleFormat.nextLesson(profile, today, now)
        } else null

        val views = RemoteViews(context.packageName, R.layout.widget_next)
        val label: String
        val subject: String
        val details: String
        val status: String
        val iconRes: Int
        val statusColor: Int

        when {
            currentLesson != null -> {
                label = "СЕЙЧАС ИДЁТ"
                subject = currentLesson.subject
                details = detailsFor(currentLesson)
                status = ScheduleFormat.humanDuration(currentLesson.endMin - now)
                iconRes = subjectIcon(currentLesson.subject)
                statusColor = colors.primary
            }
            breakNext != null -> {
                label = "ПЕРЕМЕНА · ДО ${breakNext.start}"
                subject = breakNext.subject
                details = detailsFor(breakNext)
                status = ScheduleFormat.humanDuration(moment.breakLeft(now))
                iconRes = subjectIcon(breakNext.subject)
                statusColor = colors.tertiary
            }
            nextSlot != null -> {
                val l = nextSlot.lesson
                val day = (today - 1 + nextSlot.daysAhead) % 7 + 1
                val weekday = ScheduleFormat.shortDay(day)
                label = when (nextSlot.daysAhead) {
                    0 -> "ДАЛЕЕ"
                    7 -> "ЧЕРЕЗ НЕДЕЛЮ"
                    else -> "ДАЛЕЕ · ${weekday.uppercase()}"
                }
                subject = l.subject
                details = detailsFor(l)
                status = if (nextSlot.daysAhead == 0) {
                    val until = l.startMin - now
                    if (until <= WIDGET_COUNTDOWN_MINUTES) ScheduleFormat.humanDuration(until) else l.start
                } else {
                    weekday.replaceFirstChar { it.uppercase() }
                }
                iconRes = subjectIcon(l.subject)
                statusColor = colors.primary
            }
            else -> {
                label = "СВОБОДНО"
                subject = "Занятий нет"
                details = "Добавьте в приложении"
                status = ""
                iconRes = R.drawable.ic_subject_book
                statusColor = colors.primary
            }
        }

        views.setTextViewText(R.id.wn_label, label)
        views.setTextViewText(R.id.wn_subject, subject)
        views.setTextViewText(R.id.wn_details, details)
        views.setTextColor(R.id.wn_label, if (breakNext != null) colors.tertiary else colors.onSurfaceVariant)
        views.setTextColor(R.id.wn_subject, colors.onSurface)
        views.setTextColor(R.id.wn_details, colors.onSurfaceVariant)
        views.setImageViewResource(R.id.wn_icon, iconRes)
        views.setInt(R.id.wn_icon, "setColorFilter", colors.onPrimaryContainer)
        if (status.isNotEmpty()) {
            views.setViewVisibility(R.id.wn_status, View.VISIBLE)
            views.setTextViewText(R.id.wn_status, status)
            views.setTextColor(R.id.wn_status, statusColor)
        } else {
            views.setViewVisibility(R.id.wn_status, View.GONE)
        }
        views.setOnClickPendingIntent(R.id.wn_root, openApp(context, id))
        manager.updateAppWidget(id, views)
    }

    private fun detailsFor(l: Lesson): String {
        val room = if (l.tutor) "репетитор" else if (l.room.isNotEmpty()) "каб. ${l.room}" else ""
        return listOf(room, l.time).filter { it.isNotEmpty() }.joinToString(" · ")
    }

    private fun renderWeek(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        profile: Profile,
        today: Int,
        colors: WidgetPalette
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_week)
        views.setTextViewText(R.id.ww_title, "НЕДЕЛЯ · ${profile.name.uppercase()}")
        views.setTextColor(R.id.ww_title, colors.onSurfaceVariant)
        views.removeAllViews(R.id.ww_list)

        for (day in 1..7) {
            val row = RemoteViews(context.packageName, R.layout.widget_week_row)
            val dayLabel = ScheduleFormat.shortDay(day).replaceFirstChar { it.uppercase() }
            val lessons = profile.lessonsFor(day)
            val text = if (lessons.isEmpty()) "—" else lessons.joinToString(", ") { it.displayShort }
            val isToday = day == today

            row.setTextViewText(R.id.ww_day, dayLabel)
            row.setTextColor(
                R.id.ww_day,
                when {
                    isToday -> colors.onPrimaryContainer
                    lessons.isEmpty() -> withAlpha(colors.onSurfaceVariant, 0.7f)
                    else -> colors.primary
                }
            )
            row.setTextViewText(R.id.ww_lessons, text)
            row.setTextColor(
                R.id.ww_lessons,
                when {
                    isToday -> colors.onPrimaryContainer
                    lessons.isEmpty() -> withAlpha(colors.onSurfaceVariant, 0.7f)
                    else -> colors.onSurface
                }
            )
            if (isToday) {
                row.setInt(R.id.ww_row, "setBackgroundResource", R.drawable.widget_day_pill)
            }
            views.addView(R.id.ww_list, row)
        }

        views.setOnClickPendingIntent(R.id.ww_root, openApp(context, id))
        manager.updateAppWidget(id, views)
    }

    private fun openApp(context: Context, appWidgetId: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            appWidgetId,
            Intent(context, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun rowTail(l: Lesson): String = when {
        l.tutor -> " · ${l.time.substringBefore("–").trim()}"
        l.room.isNotEmpty() -> " · ${l.room}"
        else -> ""
    }

    private fun chipLabel(l: Lesson): String? = when {
        l.tutor -> l.time.substringBefore("–").trim()
        l.room.isNotBlank() -> l.room.trim()
        else -> null
    }

    private fun measureRow(
        index: Int,
        l: Lesson,
        baseSize: Float,
        isNow: Boolean,
        chipPadX: Float,
        chipGap: Float,
        pMedium: Paint,
        pBold: Paint
    ): Float {
        val name = "${index + 1}. ${l.displayShort}"
        val namePaint = if (isNow) pBold else pMedium
        namePaint.textSize = if (isNow) baseSize * LIST_ACTIVE_SCALE else baseSize
        var width = namePaint.measureText(name)
        val chip = chipLabel(l)
        if (chip != null) {
            pMedium.textSize = baseSize * CHIP_TEXT_SCALE
            width += chipGap + 2f * chipPadX + pMedium.measureText(chip)
        }
        return width
    }

    private fun fontMetrics(sizePx: Float, typeface: Typeface): Paint.FontMetrics {
        val p = Paint()
        p.typeface = typeface
        p.textSize = sizePx
        return p.fontMetrics
    }

    private fun subjectIcon(subject: String): Int {
        val s = subject.lowercase()
        return when {
            listOf("матем", "алгеб", "геометр", "арифм", "статист", "вероятн", "вис").any { it in s } ->
                R.drawable.ic_subject_math
            listOf("физик", "хими", "биолог", "естеств", "астроном", "окруж").any { it in s } ->
                R.drawable.ic_subject_science
            listOf("информ", "програм", "робот", "технолог", "икт").any { it in s } ->
                R.drawable.ic_subject_it
            listOf("истор", "обществ", "право", "экономик").any { it in s } ->
                R.drawable.ic_subject_history
            listOf("географ", "страновед").any { it in s } ->
                R.drawable.ic_subject_geo
            listOf("музык", "пение", "сольф").any { it in s } ->
                R.drawable.ic_subject_music
            listOf("изо", "мхк", "искусств", "рисован", "черчен").any { it in s } ->
                R.drawable.ic_subject_art
            else -> R.drawable.ic_subject_book
        }
    }

    private fun ringBitmap(
        size: Float,
        progress: Float,
        active: Boolean,
        trackColor: Int,
        primaryColor: Int
    ): Bitmap {
        val px = size.roundToInt().coerceAtLeast(32)
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val sw = px * (RING_SW / (2f * RING_R + RING_SW))
        val half = sw / 2f
        p.style = Paint.Style.STROKE
        p.strokeWidth = sw
        p.strokeCap = Paint.Cap.ROUND
        p.color = trackColor
        c.drawCircle(px / 2f, px / 2f, (px - sw) / 2f, p)
        if (active && progress > 0f) {
            p.color = primaryColor
            c.drawArc(RectF(half, half, px - half, px - half), -90f, progress * 360f, false, p)
        }
        return bmp
    }
}
