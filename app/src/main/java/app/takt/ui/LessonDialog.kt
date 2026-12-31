package app.takt.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.takt.Lesson
import app.takt.ScheduleFormat

@Composable
fun LessonDialog(
    initial: Lesson?,
    dayLessons: List<Lesson>,
    onDismiss: () -> Unit,
    onSave: (Lesson) -> Unit
) {
    val context = LocalContext.current

    val defaultStart = remember(initial) {
        initial?.start ?: run {
            val lastEnd = dayLessons.maxOfOrNull { it.endMin } ?: -1
            if (lastEnd >= 0) {
                val next = ((lastEnd + 10 + 4) / 5) * 5
                ScheduleFormat.formatMinutes(next.coerceAtMost(23 * 60 + 55))
            } else {
                "08:30"
            }
        }
    }
    val defaultEnd = remember(initial) {
        initial?.end ?: run {
            val startMin = ScheduleFormat.toMinutes(defaultStart).let { if (it >= 0) it else 8 * 60 + 30 }
            ScheduleFormat.formatMinutes((startMin + 40).coerceAtMost(23 * 60 + 55))
        }
    }

    var subject by remember(initial) { mutableStateOf(initial?.subject ?: "") }
    var short by remember(initial) { mutableStateOf(initial?.short ?: "") }
    var room by remember(initial) { mutableStateOf(initial?.room ?: "") }
    var start by remember(initial) { mutableStateOf(defaultStart) }
    var end by remember(initial) { mutableStateOf(defaultEnd) }
    var tutor by remember(initial) { mutableStateOf(initial?.tutor ?: false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun pickTime(current: String, onPicked: (String) -> Unit) {
        val cur = ScheduleFormat.toMinutes(current).let { if (it >= 0) it else 8 * 60 }
        TimePickerDialog(
            context,
            { _, h, m -> onPicked(ScheduleFormat.formatMinutes(h * 60 + m)) },
            cur / 60,
            cur % 60,
            true
        ).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(if (initial == null) "Новое занятие" else "Редактировать") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it; error = null },
                    label = { Text("Предмет") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = short,
                    onValueChange = { short = it },
                    label = { Text("Короткое имя в виджете") },
                    placeholder = { Text(subject.ifBlank { "необязательно" }) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TimeField("Начало", start, Modifier.weight(1f)) {
                        pickTime(start) { start = it; error = null }
                    }
                    TimeField("Конец", end, Modifier.weight(1f)) {
                        pickTime(end) { end = it; error = null }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Репетитор / доп. занятие", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Выделяется в отдельную группу, в виджете показывается время",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = tutor, onCheckedChange = { tutor = it })
                }
                if (!tutor) {
                    OutlinedTextField(
                        value = room,
                        onValueChange = { room = it },
                        label = { Text("Кабинет") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                error?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val startMin = ScheduleFormat.toMinutes(start)
                val endMin = ScheduleFormat.toMinutes(end)
                val conflict = ScheduleFormat.overlappingLesson(dayLessons, initial?.id, startMin, endMin)
                when {
                    subject.isBlank() -> error = "Укажите предмет"
                    startMin < 0 || endMin < 0 -> error = "Формат времени: ЧЧ:ММ"
                    endMin <= startMin -> error = "Конец должен быть позже начала"
                    conflict != null -> error = "Пересекается с «${conflict.subject}» (${conflict.time})"
                    else -> onSave(
                        Lesson(
                            id = initial?.id ?: "",
                            subject = subject.trim(),
                            short = short.trim().ifBlank { subject.trim() },
                            room = if (tutor) "" else room.trim(),
                            start = ScheduleFormat.formatMinutes(startMin),
                            end = ScheduleFormat.formatMinutes(endMin),
                            tutor = tutor
                        )
                    )
                }
            }) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
private fun TimeField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            label = { Text(label) },
            trailingIcon = {
                Icon(Icons.Rounded.Schedule, contentDescription = "Выбрать время")
            },
            modifier = Modifier.fillMaxWidth()
        )
        // Overlay captures clicks reliably across the whole read-only text field.
        Spacer(
            modifier = Modifier
                .matchParentSize()
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onClick)
        )
    }
}
