package app.takt.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.takt.Lesson
import app.takt.ScheduleFormat

@Composable
internal fun LessonTransferDialog(
    lesson: Lesson,
    fromDay: Int,
    move: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> String?
) {
    var targetDay by remember { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val action = if (move) "Перенести" else "Копировать"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$action занятие") },
        text = {
            Column(
                Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState())
            ) {
                Text("${lesson.subject} · ${lesson.time}")
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Column(Modifier.selectableGroup()) {
                    for (day in 1..7) {
                        if (day == fromDay) continue
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = targetDay == day,
                                    role = Role.RadioButton,
                                    onClick = {
                                        targetDay = day
                                        error = null
                                    }
                                )
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = targetDay == day, onClick = null)
                            Text(ScheduleFormat.fullDay(day), Modifier.padding(start = 12.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = targetDay != null, onClick = {
                targetDay?.let { error = onConfirm(it) }
            }) { Text(action) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
