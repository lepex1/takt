package app.takt.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.takt.BellSlot
import app.takt.ScheduleFormat

private val BellSlotsSaver = listSaver<List<BellSlot>, String>(
    save = { slots -> slots.flatMap { listOf(it.start, it.end) } },
    restore = { times -> times.chunked(2).map { BellSlot(it[0], it[1]) } }
)

@Composable
internal fun BellScheduleDialog(
    profileName: String,
    initialSlots: List<BellSlot>,
    onDismiss: () -> Unit,
    onSave: (List<BellSlot>) -> Unit
) {
    var slots by rememberSaveable(stateSaver = BellSlotsSaver) { mutableStateOf(initialSlots) }
    var editingIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var discardPrompt by rememberSaveable { mutableStateOf(false) }
    val listScroll = rememberScrollState()

    val index = editingIndex
    if (index != null) {
        val existing = slots.getOrNull(index)
        val suggestedStart = (slots.lastOrNull()?.endMin?.plus(10) ?: (8 * 60 + 30)).coerceAtMost(23 * 60 + 58)
        val initial = existing ?: BellSlot(
            start = ScheduleFormat.formatMinutes(suggestedStart),
            end = ScheduleFormat.formatMinutes((suggestedStart + 40).coerceAtMost(23 * 60 + 59))
        )
        key(index) {
            BellSlotDialog(
                initial = initial,
                otherSlots = slots.filterIndexed { slotIndex, _ -> slotIndex != index },
                isNew = existing == null,
                onDismiss = { editingIndex = null },
                onDelete = {
                    slots = slots.filterIndexed { slotIndex, _ -> slotIndex != index }
                    editingIndex = null
                },
                onSave = { updated ->
                    slots = (slots.filterIndexed { slotIndex, _ -> slotIndex != index } + updated)
                        .sortedBy { it.startMin }
                    editingIndex = null
                }
            )
        }
        return
    }

    if (discardPrompt) {
        AlertDialog(
            onDismissRequest = { discardPrompt = false },
            title = { Text("Не сохранять изменения?") },
            text = { Text("Изменения в шаблоне звонков будут потеряны.") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Не сохранять") } },
            dismissButton = { TextButton(onClick = { discardPrompt = false }) { Text("Продолжить") } }
        )
        return
    }

    val dismissTemplate = {
        if (slots == initialSlots) onDismiss() else discardPrompt = true
    }
    AlertDialog(
        onDismissRequest = dismissTemplate,
        title = { Text("Шаблон звонков") },
        text = {
            Column(Modifier.verticalScroll(listScroll)) {
                Text("Профиль: $profileName")
                if (slots.isEmpty()) Text("Добавьте интервалы, чтобы выбирать их в редакторе занятий.")
                slots.forEachIndexed { slotIndex, slot ->
                    TextButton(onClick = { editingIndex = slotIndex }) {
                        Text("${slotIndex + 1}. ${slot.time}")
                    }
                }
                TextButton(onClick = { editingIndex = slots.size }) { Text("Добавить интервал") }
            }
        },
        confirmButton = { Button(onClick = { onSave(slots) }) { Text("Сохранить шаблон") } },
        dismissButton = { TextButton(onClick = dismissTemplate) { Text("Отмена") } }
    )
}

@Composable
private fun BellSlotDialog(
    initial: BellSlot,
    otherSlots: List<BellSlot>,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (BellSlot) -> Unit
) {
    val context = LocalContext.current
    var start by rememberSaveable { mutableStateOf(initial.start) }
    var end by rememberSaveable { mutableStateOf(initial.end) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Новый интервал" else "Изменить интервал") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TimeField("Начало", start, Modifier.weight(1f)) {
                        pickScheduleTime(context, start) { start = it; error = null }
                    }
                    TimeField("Конец", end, Modifier.weight(1f)) {
                        pickScheduleTime(context, end) { end = it; error = null }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (!isNew) {
                    TextButton(onClick = onDelete) {
                        Text("Удалить интервал", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val slot = BellSlot(start, end)
                when {
                    slot.startMin < 0 || slot.endMin <= slot.startMin -> error = "Конец должен быть позже начала"
                    !ScheduleFormat.validBellSlots(otherSlots + slot) -> error = "Интервал пересекается с другим"
                    else -> onSave(slot)
                }
            }) { Text(if (isNew) "Добавить" else "Готово") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Назад") } }
    )
}
