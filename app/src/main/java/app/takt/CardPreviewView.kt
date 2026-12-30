package app.takt

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.View
import kotlin.math.roundToInt

/** In-app preview that reuses the shared Canvas card painter. */
class CardPreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var dayIndex = 0
    private var lessons: List<Lesson> = emptyList()
    private var isToday = true
    private var now = ScheduleFormat.nowMinutes()
    private var palette: CardPalette? = null

    fun setData(
        dayOfWeek: Int,
        lessons: List<Lesson>,
        isToday: Boolean,
        palette: CardPalette,
        nowMinutes: Int = ScheduleFormat.nowMinutes()
    ) {
        val nextDay = (dayOfWeek - 1).coerceIn(0, 6)
        val countChanged = this.lessons.size != lessons.size
        if (this.dayIndex == nextDay &&
            this.lessons == lessons &&
            this.isToday == isToday &&
            this.now == nowMinutes &&
            this.palette == palette
        ) {
            return
        }
        this.dayIndex = nextDay
        this.lessons = lessons
        this.isToday = isToday
        this.now = nowMinutes
        this.palette = palette
        if (countChanged) requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast(1)
        val h = CardPainter.naturalHeight(w.toFloat(), lessons.size).roundToInt().coerceAtLeast(1)
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val colors = palette ?: return
        CardPainter.draw(canvas, width.toFloat(), height.toFloat(), dayIndex, now, lessons, isToday, colors)
    }
}
