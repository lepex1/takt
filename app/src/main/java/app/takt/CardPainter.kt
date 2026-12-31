package app.takt

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

data class CardPalette(
    val container: Int,
    val panel: Int,
    val capsule: Int,
    val onContainer: Int,
    val onContainerVariant: Int,
    val accent: Int,
    val accentContainer: Int,
    val onAccentContainer: Int,
    val tertiary: Int,
    val onTertiary: Int = onAccentContainer,
    val activeChipBg: Int,
    val onActiveChip: Int,
    val chipBg: Int,
    val chipText: Int,
    val track: Int,
    val tutorChipBg: Int = chipBg,
    val onTutorChip: Int = chipText
)

object CardPainter {
    private const val PAD_X = 0.044f
    private const val PAD_Y = 0.028f
    private const val PANEL_FRAC = 0.365f
    private const val PANEL_MARGIN = 0.018f
    private const val PANEL_PAD_X = 0.022f
    private const val PANEL_PAD_Y = 0.022f
    private const val OUTER_RADIUS = 0.070f
    private const val PANEL_RADIUS = 0.052f

    private const val DAY_SIZE = 0.026f
    private const val DAY_PAD_X = 0.020f
    private const val DAY_PAD_Y = 0.007f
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
    private const val CHIP_GAP = 4f / 400f
    private const val LIST_STEP_CAP = 0.056f

    private val tfRegular = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    private val tfMedium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val tfBold = if (Build.VERSION.SDK_INT >= 28) {
        Typeface.create(Typeface.SANS_SERIF, 700, false)
    } else {
        Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    fun naturalHeight(w: Float, rows: Int): Float {
        val n = rows.coerceAtLeast(1)
        val byList = (n * 0.053f + 0.092f) * w
        return maxOf(0.50f * w, byList)
    }

    fun draw(
        c: Canvas,
        w: Float,
        h: Float,
        dayIndex: Int,
        now: Int,
        lessons: List<Lesson>,
        isToday: Boolean,
        palette: CardPalette
    ) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.color = palette.container
        c.drawRoundRect(RectF(0f, 0f, w, h), OUTER_RADIUS * w, OUTER_RADIUS * w, p)

        val panelMargin = PANEL_MARGIN * w
        val panelW = PANEL_FRAC * w
        val panelRect = RectF(w - panelW + panelMargin, panelMargin, w - panelMargin, h - panelMargin)
        p.color = palette.panel
        c.drawRoundRect(panelRect, PANEL_RADIUS * w, PANEL_RADIUS * w, p)

        val moment = if (isToday) {
            ScheduleFormat.dayMoment(lessons, now)
        } else {
            DayMoment(-1, if (lessons.isNotEmpty()) 0 else -1)
        }
        val current = moment.currentIndex
        val next = moment.nextIndex
        val nextRowIndex = if (moment.isBreak) next else -1
        val shown = when {
            current >= 0 -> current
            next >= 0 -> next
            lessons.isNotEmpty() -> lessons.size - 1
            else -> -1
        }
        val lesson = if (shown >= 0) lessons[shown] else null

        val leftX = PAD_X * w
        val leftInnerW = (w - panelW - 1.6f * PAD_X * w).coerceAtLeast(0.28f * w)

        val dayTextSize = DAY_SIZE * w
        val dayPadX = DAY_PAD_X * w
        val dayPadY = DAY_PAD_Y * w
        p.typeface = tfBold
        p.textSize = dayTextSize
        val dayName = ScheduleFormat.dayName(dayIndex + 1)
        val dayM = p.fontMetrics
        val dayPillW = p.measureText(dayName) + 2f * dayPadX
        val dayPillH = (dayM.descent - dayM.ascent) + 2f * dayPadY
        val breakName = "ПЕРЕМЕНА"
        val breakPillW = p.measureText(breakName) + 2f * dayPadX
        val pillGap = 0.014f * w
        val showBreakPill = moment.isBreak && dayPillW + pillGap + breakPillW <= leftInnerW

        val line2Size = LINE2_SIZE * w
        val line2M = fontMetrics(line2Size, tfRegular)
        val line2H = maxOf(line2M.descent - line2M.ascent, CLOCK_SIZE * w)

        var subjSize = SUBJ_SIZE * w
        val iconSize = SUBJ_ICON * w
        val iconGap = SUBJ_ICON_GAP * w
        val subjMaxW = (leftInnerW - iconSize - iconGap).coerceAtLeast(0.22f * w)
        if (lesson != null) {
            p.typeface = tfBold
            while (subjSize > 0.028f * w) {
                p.textSize = subjSize
                if (p.measureText(lesson.subject) <= subjMaxW) break
                subjSize -= 0.002f * w
            }
        } else {
            subjSize = 0.044f * w
        }
        val subjM = fontMetrics(subjSize, tfBold)
        val subjH = subjM.descent - subjM.ascent

        val ringSize = (2f * RING_R + RING_SW) * w
        val capPadX = CAPSULE_PAD_X * w
        val capPadRight = CAPSULE_PAD_RIGHT * w
        val capPadY = CAPSULE_PAD_Y * w
        val nextGap = NEXT_GAP * w
        val nextLesson = lessons.getOrNull(shown + 1)
        val (nextLabel, nextText) = when {
            nextLesson != null -> "Далее" to labelWithRoom(nextLesson)
            isToday && lesson != null && lesson.startMin > now -> "Начало" to lesson.start
            else -> "Далее" to "—"
        }
        val nextLabelSize = NEXT_LABEL_SIZE * w
        var nextValueSize = NEXT_VALUE_SIZE * w
        val nextMaxW = (leftInnerW - capPadX - capPadRight - ringSize - nextGap - 0.010f * w)
            .coerceAtLeast(0.10f * w)
        p.typeface = tfMedium
        while (nextValueSize > 0.021f * w) {
            p.textSize = nextValueSize
            if (p.measureText(nextText) <= nextMaxW) break
            nextValueSize -= 0.001f * w
        }
        p.typeface = tfMedium
        p.textSize = nextValueSize
        val nextValueW = min(p.measureText(nextText), nextMaxW)
        p.typeface = tfRegular
        p.textSize = nextLabelSize
        val nextBlockW = max(p.measureText(nextLabel), nextValueW)
        val capsuleW = max(
            CAPSULE_MIN_W * w,
            capPadX + ringSize + nextGap + nextBlockW + capPadRight
        ).coerceAtMost(leftInnerW)
        val capsuleH = ringSize + 2f * capPadY

        val gap1 = GAP_PILL_LINE2 * w
        val gap2 = GAP_LINE2_SUBJ * w
        val gap3 = GAP_SUBJ_CAPSULE * w
        val totalH = dayPillH + gap1 + line2H + gap2 + subjH + gap3 + capsuleH
        var y = ((h - totalH) / 2f).coerceAtLeast(PAD_Y * w * 0.5f)

        // Day pill.
        p.color = palette.accentContainer
        c.drawRoundRect(RectF(leftX, y, leftX + dayPillW, y + dayPillH), dayPillH / 2f, dayPillH / 2f, p)
        p.typeface = tfBold
        p.textSize = dayTextSize
        p.color = palette.onAccentContainer
        p.letterSpacing = 0.04f
        c.drawText(dayName, leftX + dayPadX, y + dayPillH / 2f - (dayM.ascent + dayM.descent) / 2f, p)
        if (showBreakPill) {
            val bx = leftX + dayPillW + pillGap
            p.color = palette.tutorChipBg
            c.drawRoundRect(RectF(bx, y, bx + breakPillW, y + dayPillH), dayPillH / 2f, dayPillH / 2f, p)
            p.color = palette.onTutorChip
            c.drawText(breakName, bx + dayPadX, y + dayPillH / 2f - (dayM.ascent + dayM.descent) / 2f, p)
        }
        p.letterSpacing = 0f
        y += dayPillH + gap1

        // Room + clock + time.
        if (lesson != null) {
            val left = when {
                lesson.tutor -> "репетитор"
                lesson.room.isNotBlank() -> "каб. ${lesson.room}"
                else -> ""
            }
            p.typeface = tfRegular
            p.textSize = line2Size
            p.color = palette.onContainerVariant
            val line2Baseline = y + line2H / 2f - (line2M.ascent + line2M.descent) / 2f
            var x = leftX
            if (left.isNotEmpty()) {
                c.drawText(left, x, line2Baseline, p)
                x += p.measureText(left) + 5f / 400f * w
            }
            val clockSize = CLOCK_SIZE * w
            drawClock(c, x, y + (line2H - clockSize) / 2f, clockSize, palette.onContainerVariant)
            x += clockSize + 3f / 400f * w
            c.drawText(lesson.time, x, line2Baseline, p)
        }
        y += line2H + gap2

        // Subject + icon.
        p.typeface = tfBold
        p.textSize = subjSize
        p.color = if (lesson != null) palette.onContainer else palette.onContainerVariant
        val subjectText = lesson?.subject ?: "Нет занятий"
        c.drawText(subjectText, leftX, y + subjH / 2f - (subjM.ascent + subjM.descent) / 2f, p)
        if (lesson != null) {
            val ix = leftX + p.measureText(subjectText) + iconGap
            val iy = y + (subjH - iconSize) / 2f
            if (ix + iconSize <= leftX + leftInnerW + iconGap) {
                drawSubjectIcon(
                    c, lesson.subject, ix, iy, iconSize,
                    if (moment.isBreak) palette.tertiary else palette.accent
                )
            }
        }
        y += subjH + gap3

        // Bottom capsule with ring.
        p.color = palette.capsule
        c.drawRoundRect(RectF(leftX, y, leftX + capsuleW, y + capsuleH), capsuleH / 2f, capsuleH / 2f, p)

        val cx = leftX + capPadX + ringSize / 2f
        val cy = y + capPadY + ringSize / 2f
        val r = ringSize / 2f - RING_SW * w / 2f
        p.style = Paint.Style.STROKE
        p.strokeWidth = RING_SW * w
        p.strokeCap = Paint.Cap.ROUND
        p.color = palette.track
        c.drawCircle(cx, cy, r, p)

        var minutesText = "—"
        var unitText = "мин"
        val breakActive = moment.isBreak
        var active = current >= 0 || breakActive
        if (current >= 0) {
            val l = lessons[current]
            val progress = ((now - l.startMin).toFloat() / l.span.toFloat()).coerceIn(0f, 1f)
            if (progress > 0f) {
                p.color = palette.accent
                c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -90f, progress * 360f, false, p)
            }
            minutesText = ceil((l.endMin - now).toFloat()).toInt().coerceAtLeast(0).toString()
        } else if (breakActive) {
            val progress = moment.breakProgress(now)
            if (progress > 0f) {
                p.color = palette.tertiary
                c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -90f, progress * 360f, false, p)
            }
            minutesText = moment.breakLeft(now).toString()
        } else if (isToday && next >= 0) {
            val until = (lessons[next].startMin - now).coerceAtLeast(0)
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
        p.style = Paint.Style.FILL
        if (active) {
            p.typeface = tfBold
            p.textSize = RING_TEXT * w
            p.color = palette.onContainer
            val numM = p.fontMetrics
            p.typeface = tfRegular
            p.textSize = RING_UNIT_TEXT * w
            val unitM = p.fontMetrics
            val stackH = (numM.descent - numM.ascent) + (unitM.descent - unitM.ascent)
            val top = cy - stackH / 2f
            p.typeface = tfBold
            p.textSize = RING_TEXT * w
            p.color = palette.onContainer
            c.drawText(minutesText, cx - p.measureText(minutesText) / 2f, top - numM.ascent, p)
            p.typeface = tfRegular
            p.textSize = RING_UNIT_TEXT * w
            p.color = palette.onContainerVariant
            c.drawText(unitText, cx - p.measureText(unitText) / 2f, top + (numM.descent - numM.ascent) - unitM.ascent, p)
        } else {
            p.typeface = tfBold
            p.textSize = RING_TEXT * w
            p.color = palette.onContainer
            val ringM = p.fontMetrics
            c.drawText(minutesText, cx - p.measureText(minutesText) / 2f, cy - (ringM.ascent + ringM.descent) / 2f, p)
        }

        val nx = leftX + capPadX + ringSize + nextGap
        p.typeface = tfRegular
        p.textSize = nextLabelSize
        val labelM = p.fontMetrics
        p.typeface = tfMedium
        p.textSize = nextValueSize
        val valueM = p.fontMetrics
        val labelH = labelM.descent - labelM.ascent
        val valueH = valueM.descent - valueM.ascent
        val blockTop = cy - (labelH + valueH) / 2f
        p.typeface = tfRegular
        p.textSize = nextLabelSize
        p.color = palette.onContainerVariant
        c.drawText(nextLabel, nx, blockTop - labelM.ascent, p)
        p.typeface = tfMedium
        p.textSize = nextValueSize
        p.color = palette.onContainer
        c.drawText(nextText, nx, blockTop + labelH - valueM.ascent, p)

        // Right panel list (chips aligned cleanly to right inner edge).
        val panelX = panelRect.left + PANEL_PAD_X * w
        val panelRight = panelRect.right - PANEL_PAD_X * w
        val panelInnerW = (panelRect.width() - 2f * PANEL_PAD_X * w).coerceAtLeast(0.18f * w)
        val panelY = panelRect.top + PANEL_PAD_Y * w
        val panelInnerH = (panelRect.height() - 2f * PANEL_PAD_Y * w).coerceAtLeast(0.20f * w)

        if (lessons.isEmpty()) {
            p.typeface = tfRegular
            p.textSize = 0.028f * w
            p.color = palette.onContainerVariant
            val m = p.fontMetrics
            val text = "Свободный день"
            c.drawText(text, panelRect.centerX() - p.measureText(text) / 2f, panelRect.centerY() - (m.ascent + m.descent) / 2f, p)
            return
        }

        val chipPadX = CHIP_PAD_X * w
        val chipPadY = CHIP_PAD_Y * w
        val chipGap = CHIP_GAP * w
        var rowSize = LIST_SIZE * w
        while (true) {
            var maxW = 0f
            for (i in lessons.indices) {
                val l = lessons[i]
                val emphasized = i == current || i == nextRowIndex
                val name = "${i + 1}. ${l.displayShort}"
                p.typeface = if (emphasized) tfBold else tfMedium
                p.textSize = if (emphasized) rowSize * LIST_ACTIVE_SCALE else rowSize
                var rw = p.measureText(name)
                val chip = chipLabel(l)
                if (chip != null) {
                    p.typeface = tfMedium
                    p.textSize = rowSize * CHIP_TEXT_SCALE
                    rw += chipGap + 2f * chipPadX + p.measureText(chip)
                }
                if (rw > maxW) maxW = rw
            }
            if (maxW <= panelInnerW || rowSize <= 0.020f * w) break
            rowSize -= 0.0008f * w
        }

        var chipSize = rowSize * CHIP_TEXT_SCALE
        var rowM = fontMetrics(rowSize, tfMedium)
        var chipM = fontMetrics(chipSize, tfMedium)
        var chipFontH = chipM.descent - chipM.ascent
        var rowH = maxOf(rowM.descent - rowM.ascent, chipFontH + 2f * chipPadY)
        val n = lessons.size
        val rowStep = if (n > 1) min(panelInnerH / n, LIST_STEP_CAP * w) else rowH
        if (n > 1 && rowH > rowStep) {
            val scale = (rowStep / rowH).coerceIn(0.66f, 1f)
            rowSize *= scale
            chipSize = rowSize * CHIP_TEXT_SCALE
            rowM = fontMetrics(rowSize, tfMedium)
            chipM = fontMetrics(chipSize, tfMedium)
            chipFontH = chipM.descent - chipM.ascent
            rowH = maxOf(rowM.descent - rowM.ascent, chipFontH + 2f * chipPadY)
        }
        val rowGap = if (n > 1) (rowStep - rowH).coerceAtLeast(0f) else 0f
        val listTop = panelY + (panelInnerH - (n * rowH + (n - 1) * rowGap)) / 2f

        for (i in lessons.indices) {
            val l = lessons[i]
            val isNow = i == current
            val isNextBreak = i == nextRowIndex
            val emphasized = isNow || isNextBreak
            val isPast = isToday && now >= l.endMin && !isNow
            val centerY = listTop + i * (rowH + rowGap) + rowH / 2f
            val name = "${i + 1}. ${l.displayShort}"

            val nameSize = if (emphasized) rowSize * LIST_ACTIVE_SCALE else rowSize
            val nameM = fontMetrics(nameSize, if (emphasized) tfBold else tfMedium)
            p.typeface = if (emphasized) tfBold else tfMedium
            p.textSize = nameSize
            p.color = when {
                isNow -> palette.accent
                isNextBreak -> palette.tertiary
                isPast -> palette.onContainerVariant
                else -> palette.onContainer
            }
            c.drawText(name, panelX, centerY - (nameM.ascent + nameM.descent) / 2f, p)

            val chip = chipLabel(l)
            if (chip != null) {
                p.typeface = tfMedium
                p.textSize = chipSize
                val chipW = p.measureText(chip) + 2f * chipPadX
                val chipH = chipFontH + 2f * chipPadY
                val chipLeft = panelRight - chipW
                val chipTop = centerY - chipH / 2f
                p.color = when {
                    isNow -> palette.activeChipBg
                    isNextBreak || (l.tutor && !isPast) -> palette.tutorChipBg
                    else -> palette.chipBg
                }
                c.drawRoundRect(RectF(chipLeft, chipTop, panelRight, chipTop + chipH), chipH / 2f, chipH / 2f, p)
                p.color = when {
                    isNow -> palette.onActiveChip
                    isNextBreak || (l.tutor && !isPast) -> palette.onTutorChip
                    isPast -> palette.onContainerVariant
                    else -> palette.chipText
                }
                c.drawText(chip, chipLeft + chipPadX, centerY - (chipM.ascent + chipM.descent) / 2f, p)
            }
        }
    }

    private fun chipLabel(l: Lesson): String? = when {
        l.tutor -> l.time.substringBefore("–").trim()
        l.room.isNotBlank() -> l.room.trim()
        else -> null
    }

    private fun labelWithRoom(l: Lesson): String = when {
        l.tutor -> "${l.displayShort} · ${l.time.substringBefore("–").trim()}"
        l.room.isNotEmpty() -> "${l.displayShort} · ${l.room}"
        else -> l.displayShort
    }

    private fun fontMetrics(sizePx: Float, typeface: Typeface): Paint.FontMetrics =
        Paint().apply {
            this.typeface = typeface
            textSize = sizePx
        }.fontMetrics

    private fun drawClock(c: Canvas, left: Float, top: Float, size: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = size * 0.09f
            strokeCap = Paint.Cap.ROUND
        }
        val cx = left + size / 2f
        val cy = top + size / 2f
        val r = size * 0.42f
        c.drawCircle(cx, cy, r, p)
        c.drawLine(cx, cy, cx, cy - r * 0.55f, p)
        c.drawLine(cx, cy, cx + r * 0.45f, cy + r * 0.15f, p)
    }

    private fun drawSubjectIcon(c: Canvas, subject: String, left: Float, top: Float, size: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = size * 0.085f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val s = subject.lowercase()
        val cx = left + size / 2f
        val cy = top + size / 2f
        when {
            listOf("матем", "алгеб", "геометр", "арифм", "статист", "вероятн", "вис").any { it in s } -> {
                c.drawRoundRect(
                    RectF(left + size * 0.16f, top + size * 0.06f, left + size * 0.84f, top + size * 0.94f),
                    size * 0.15f, size * 0.15f, p
                )
                val y1 = top + size * 0.34f
                c.drawLine(left + size * 0.30f, y1, left + size * 0.48f, y1, p)
                c.drawLine(left + size * 0.39f, y1 - size * 0.09f, left + size * 0.39f, y1 + size * 0.09f, p)
                c.drawLine(left + size * 0.58f, y1, left + size * 0.72f, y1, p)
                val y2 = top + size * 0.68f
                c.drawLine(left + size * 0.30f, y2, left + size * 0.46f, y2, p)
                p.style = Paint.Style.FILL
                c.drawCircle(left + size * 0.64f, y2, size * 0.05f, p)
                c.drawCircle(left + size * 0.74f, y2, size * 0.05f, p)
            }
            listOf("информ", "програм", "робот", "технолог", "икт").any { it in s } -> {
                c.drawRoundRect(
                    RectF(left + size * 0.08f, top + size * 0.14f, left + size * 0.92f, top + size * 0.70f),
                    size * 0.08f, size * 0.08f, p
                )
                c.drawLine(cx, top + size * 0.70f, cx, top + size * 0.88f, p)
                c.drawLine(left + size * 0.30f, top + size * 0.88f, left + size * 0.70f, top + size * 0.88f, p)
            }
            listOf("физик", "хими", "биолог", "естеств", "астроном", "окруж").any { it in s } -> {
                val path = Path().apply {
                    moveTo(left + size * 0.36f, top + size * 0.10f)
                    lineTo(left + size * 0.50f, top + size * 0.42f)
                    lineTo(left + size * 0.64f, top + size * 0.10f)
                    moveTo(left + size * 0.50f, top + size * 0.42f)
                    lineTo(left + size * 0.18f, top + size * 0.86f)
                    lineTo(left + size * 0.82f, top + size * 0.86f)
                    close()
                }
                c.drawPath(path, p)
            }
            listOf("истор", "обществ", "право", "экономик").any { it in s } -> {
                c.drawCircle(cx, cy, size * 0.40f, p)
                c.drawLine(cx, cy, cx, cy - size * 0.22f, p)
                c.drawLine(cx, cy, cx + size * 0.18f, cy + size * 0.06f, p)
            }
            listOf("географ", "страновед").any { it in s } -> {
                c.drawCircle(cx, cy, size * 0.40f, p)
                c.drawLine(left + size * 0.12f, cy, left + size * 0.88f, cy, p)
                c.drawOval(RectF(cx - size * 0.18f, top + size * 0.10f, cx + size * 0.18f, top + size * 0.90f), p)
            }
            listOf("музык", "пение", "сольф").any { it in s } -> {
                p.style = Paint.Style.FILL
                c.drawCircle(left + size * 0.28f, top + size * 0.76f, size * 0.13f, p)
                c.drawCircle(left + size * 0.68f, top + size * 0.68f, size * 0.13f, p)
                p.style = Paint.Style.STROKE
                c.drawLine(left + size * 0.40f, top + size * 0.74f, left + size * 0.40f, top + size * 0.22f, p)
                c.drawLine(left + size * 0.80f, top + size * 0.66f, left + size * 0.80f, top + size * 0.14f, p)
                c.drawLine(left + size * 0.40f, top + size * 0.22f, left + size * 0.80f, top + size * 0.14f, p)
            }
            listOf("изо", "мхк", "искусств", "рисован", "черчен").any { it in s } -> {
                c.drawCircle(cx, cy, size * 0.40f, p)
                p.style = Paint.Style.FILL
                c.drawCircle(cx - size * 0.18f, cy - size * 0.10f, size * 0.05f, p)
                c.drawCircle(cx + size * 0.02f, cy - size * 0.20f, size * 0.05f, p)
                c.drawCircle(cx + size * 0.20f, cy - size * 0.02f, size * 0.05f, p)
            }
            else -> {
                c.drawRoundRect(
                    RectF(left + size * 0.18f, top + size * 0.08f, left + size * 0.82f, top + size * 0.92f),
                    size * 0.10f, size * 0.10f, p
                )
                c.drawLine(left + size * 0.42f, top + size * 0.08f, left + size * 0.42f, top + size * 0.92f, p)
            }
        }
    }
}
