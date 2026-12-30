package app.takt.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure, immutable scalloped badge using only 16 quadratic Bezier segments
 * instead of 80+ line segments. Intended for 1:1 square backgrounds (no clip()).
 */
@Immutable
class CloverBadgeShape(
    private val lobes: Int = 8,
    private val amplitude: Float = 0.048f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = min(cx, cy)
        val norm = 1f / (1f + amplitude)
        val n = lobes * 2
        val step = (2.0 * PI / n).toFloat()
        val rPeak = (1f + amplitude) * norm
        val rValley = (1f - amplitude) * norm

        val startAngle = -step / 2f
        path.moveTo(cx + r * norm * cos(startAngle), cy + r * norm * sin(startAngle))
        for (i in 0 until n) {
            val ctrlAngle = i * step
            val endAngle = ctrlAngle + step / 2f
            val ctrlR = if (i % 2 == 0) rPeak else rValley
            path.quadraticBezierTo(
                cx + r * ctrlR * cos(ctrlAngle),
                cy + r * ctrlR * sin(ctrlAngle),
                cx + r * norm * cos(endAngle),
                cy + r * norm * sin(endAngle)
            )
        }
        path.close()
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is CloverBadgeShape && lobes == other.lobes && amplitude == other.amplitude)

    override fun hashCode(): Int = 31 * lobes + amplitude.hashCode()
}

private val SingleCardShape = RoundedCornerShape(24.dp)
private val TopCardShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
private val MiddleCardShape = RoundedCornerShape(6.dp)
private val BottomCardShape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)

/** Zero-allocation connected Material 3 Expressive list corner shapes. */
fun groupedCardShape(index: Int, count: Int): RoundedCornerShape = when {
    count <= 1 -> SingleCardShape
    index == 0 -> TopCardShape
    index == count - 1 -> BottomCardShape
    else -> MiddleCardShape
}

@Immutable
data class LessonCardColors(
    val container: Color,
    val badge: Color,
    val onBadge: Color,
    val title: Color,
    val muted: Color,
    val chip: Color,
    val onChip: Color
)

@Composable
fun lessonCardColors(
    isCurrent: Boolean,
    isPast: Boolean,
    isTutor: Boolean
): LessonCardColors {
    val s = MaterialTheme.colorScheme
    return when {
        // Calmer highlight in list so the blue Hero card above stays the primary focal point.
        isCurrent -> LessonCardColors(
            container = s.secondaryContainer,
            badge = s.primary,
            onBadge = s.onPrimary,
            title = s.onSecondaryContainer,
            muted = s.onSecondaryContainer.copy(alpha = 0.78f),
            chip = s.primary.copy(alpha = 0.16f),
            onChip = s.onSecondaryContainer
        )
        isTutor && !isPast -> LessonCardColors(
            container = s.tertiaryContainer,
            badge = s.tertiary,
            onBadge = s.onTertiary,
            title = s.onTertiaryContainer,
            muted = s.onTertiaryContainer.copy(alpha = 0.78f),
            chip = s.tertiary.copy(alpha = 0.14f),
            onChip = s.onTertiaryContainer
        )
        isPast -> LessonCardColors(
            container = s.surfaceContainerLow,
            badge = s.surfaceContainerHighest,
            onBadge = s.onSurfaceVariant,
            title = s.onSurfaceVariant,
            muted = s.onSurfaceVariant.copy(alpha = 0.72f),
            chip = s.surfaceContainerHigh,
            onChip = s.onSurfaceVariant
        )
        else -> LessonCardColors(
            container = s.surfaceContainer,
            badge = s.secondaryContainer,
            onBadge = s.onSecondaryContainer,
            title = s.onSurface,
            muted = s.onSurfaceVariant,
            chip = s.surfaceContainerHighest,
            onChip = s.onSurfaceVariant
        )
    }
}

private val MathKeywords = arrayOf("матем", "алгеб", "геометр", "арифм", "статист", "вероятн", "вис")
private val ItKeywords = arrayOf("информ", "програм", "робот", "технолог", "икт")
private val ScienceKeywords = arrayOf("физик", "хими", "биолог", "естеств", "астроном", "окруж")
private val HistoryKeywords = arrayOf("истор", "обществ", "право", "экономик")
private val GeoKeywords = arrayOf("географ", "страновед")
private val LangKeywords = arrayOf("англ", "немец", "франц", "испан", "китай")
private val PeKeywords = arrayOf("физкульт", "физ-ра", "спорт")
private val SafetyKeywords = arrayOf("обзр", "обж")
private val MusicKeywords = arrayOf("музык", "пение", "сольф")
private val ArtKeywords = arrayOf("изо", "мхк", "искусств", "рисован", "черчен")
private val SchoolKeywords = arrayOf("класс", "кл. час")

private fun matchesAny(text: String, keywords: Array<String>): Boolean {
    for (kw in keywords) {
        if (text.contains(kw)) return true
    }
    return false
}

/** Zero-allocation subject-to-icon mapper. */
fun subjectIcon(subject: String): ImageVector {
    val s = subject.lowercase()
    return when {
        matchesAny(s, MathKeywords) -> Icons.Rounded.Calculate
        matchesAny(s, ItKeywords) -> Icons.Rounded.Computer
        matchesAny(s, ScienceKeywords) -> Icons.Rounded.Science
        matchesAny(s, HistoryKeywords) -> Icons.Rounded.HistoryEdu
        matchesAny(s, GeoKeywords) -> Icons.Rounded.Public
        matchesAny(s, LangKeywords) -> Icons.Rounded.Language
        matchesAny(s, PeKeywords) -> Icons.Rounded.FitnessCenter
        matchesAny(s, SafetyKeywords) -> Icons.Rounded.Security
        matchesAny(s, MusicKeywords) -> Icons.Rounded.MusicNote
        matchesAny(s, ArtKeywords) -> Icons.Rounded.Palette
        matchesAny(s, SchoolKeywords) -> Icons.Rounded.School
        else -> Icons.Rounded.MenuBook
    }
}
