package vn.nhacnho.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import vn.nhacnho.ClassChange
import vn.nhacnho.ClassCourse
import vn.nhacnho.ManualChange
import vn.nhacnho.Repo
import vn.nhacnho.TimetableState
import vn.nhacnho.changeKey
import vn.nhacnho.dayShort
import vn.nhacnho.hhmm
import vn.nhacnho.tr
import java.time.LocalDate

/** Lưu / sửa một buổi học bù. [replaces]: thay đổi gốc (đọc từ TKB) đang được sửa → ẩn nó đi. */
fun saveMakeUp(repo: Repo, cur: TimetableState, m: ManualChange, replaces: Pair<ClassCourse, ClassChange>? = null) {
    val list = cur.manual.filter { it.id != m.id } + m
    val hidden = replaces?.takeIf { it.second.manualId == 0L }?.let { cur.hidden + changeKey(it.first.classCode, it.second) } ?: cur.hidden
    repo.saveTimetable(cur.copy(manual = list, hidden = hidden))
}

/** Xoá một thay đổi: tự thêm thì xoá hẳn, đọc từ TKB thì ẩn đi. */
fun deleteChange(repo: Repo, cur: TimetableState, c: ClassCourse, ch: ClassChange) {
    if (ch.manualId != 0L) repo.saveTimetable(cur.copy(manual = cur.manual.filter { it.id != ch.manualId }))
    else repo.saveTimetable(cur.copy(hidden = cur.hidden + changeKey(c.classCode, ch)))
}

/** Thẻ một thay đổi (học bù / đổi buổi / nghỉ) có nút Sửa, Xoá. */
@Composable
fun ChangeCard(c: ClassCourse, ch: ClassChange, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 12.dp, top = 12.dp, end = 4.dp, bottom = 4.dp)) {
            Text(c.title, style = MaterialTheme.typography.titleSmall)
            Text(ch.text, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.align(Alignment.End)) {
                TextButton(onClick = onEdit) { Text(tr("✏️ Sửa", "✏️ Edit")) }
                TextButton(onClick = onDelete) { Text(tr("🗑 Xoá", "🗑 Delete"), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

/**
 * Form thêm / sửa buổi học bù, đổi buổi, hoặc báo nghỉ.
 * [initial] null = thêm mới (mặc định là học bù vào [defaultDay]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MakeUpDialog(
    courses: List<ClassCourse>,
    initial: ManualChange?,
    defaultDay: String,
    onDismiss: () -> Unit,
    onSave: (ManualChange) -> Unit,
) {
    val ctx = LocalContext.current
    var kind by remember { mutableIntStateOf(initial?.kind ?: ManualChange.EXTRA) }
    var code by remember { mutableStateOf(initial?.classCode ?: courses.firstOrNull()?.classCode.orEmpty()) }
    val course = courses.firstOrNull { it.classCode == code }
    val slot = course?.slots?.firstOrNull()
    var fromDay by remember { mutableStateOf(initial?.fromDay?.ifEmpty { null } ?: defaultDay) }
    var toDay by remember { mutableStateOf(initial?.toDay ?: defaultDay) }
    var start by remember { mutableIntStateOf(initial?.startMin?.takeIf { it >= 0 } ?: slot?.startMin?.takeIf { it >= 0 } ?: 7 * 60) }
    var end by remember { mutableIntStateOf(initial?.endMin?.takeIf { it >= 0 } ?: slot?.endMin?.takeIf { it >= 0 } ?: 9 * 60) }
    var room by remember { mutableStateOf(initial?.room ?: slot?.room.orEmpty()) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }

    fun pickDay(cur: String, onPick: (String) -> Unit) {
        val d = runCatching { LocalDate.parse(cur) }.getOrDefault(LocalDate.now())
        DatePickerDialog(ctx, { _, y, m, dd -> onPick(LocalDate.of(y, m + 1, dd).toString()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
    }
    fun pickTime(cur: Int, onPick: (Int) -> Unit) {
        TimePickerDialog(ctx, { _, h, m -> onPick(h * 60 + m) }, cur / 60, cur % 60, true).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) tr("Thêm buổi học bù / thay đổi", "Add make-up class / change") else tr("Sửa buổi học bù / thay đổi", "Edit make-up class / change")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(tr("Học bù", "Make-up"), tr("Đổi buổi", "Move"), tr("Nghỉ", "Cancel")).forEachIndexed { i, l ->
                        SegmentedButton(selected = kind == i, onClick = { kind = i }, shape = SegmentedButtonDefaults.itemShape(i, 3)) { Text(l, maxLines = 1) }
                    }
                }
                Text(tr("Môn", "Course"), style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    courses.forEach { c ->
                        FilterChip(
                            selected = c.classCode == code,
                            onClick = {
                                code = c.classCode
                                c.slots.firstOrNull()?.let { s ->
                                    if (s.startMin >= 0) start = s.startMin
                                    if (s.endMin >= 0) end = s.endMin
                                    room = s.room
                                }
                            },
                            label = { Text(c.title, maxLines = 1) },
                        )
                    }
                }
                if (kind != ManualChange.EXTRA) {
                    OutlinedButton(onClick = { pickDay(fromDay) { fromDay = it } }, Modifier.fillMaxWidth()) {
                        Text(tr("Buổi gốc (ngày bị nghỉ): ", "Original class on: ") + dayShort(fromDay) + "/" + fromDay.take(4))
                    }
                }
                if (kind != ManualChange.CANCEL) {
                    OutlinedButton(onClick = { pickDay(toDay) { toDay = it } }, Modifier.fillMaxWidth()) {
                        Text(tr("Ngày học bù: ", "Make-up day: ") + dayShort(toDay) + "/" + toDay.take(4))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { pickTime(start) { start = it } }, Modifier.weight(1f)) { Text(tr("Từ ", "From ") + hhmm(start)) }
                        OutlinedButton(onClick = { pickTime(end) { end = it } }, Modifier.weight(1f)) { Text(tr("Đến ", "To ") + hhmm(end)) }
                    }
                    OutlinedTextField(room, { room = it }, label = { Text(tr("Phòng", "Room")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(note, { note = it }, label = { Text(tr("Ghi chú (vd: thầy báo trên nhóm)", "Note")) }, modifier = Modifier.fillMaxWidth())
                Text(
                    tr("Lịch nhắc học sẽ tự cập nhật theo buổi này.", "Class reminders update automatically."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = code.isNotEmpty() && (kind != ManualChange.CANCEL || fromDay.isNotEmpty()),
                onClick = {
                    onSave(
                        ManualChange(
                            id = initial?.id ?: System.currentTimeMillis(),
                            classCode = code,
                            fromDay = if (kind == ManualChange.EXTRA) "" else fromDay,
                            toDay = if (kind == ManualChange.CANCEL) null else toDay,
                            startMin = if (kind == ManualChange.CANCEL) -1 else start,
                            endMin = if (kind == ManualChange.CANCEL) -1 else maxOf(end, start),
                            room = if (kind == ManualChange.CANCEL) "" else room.trim(),
                            note = note.trim(),
                        ),
                    )
                },
            ) { Text(tr("Lưu", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Huỷ", "Cancel")) } },
    )
}

/** Thay đổi gốc (đọc từ TKB) → bản tự sửa được. */
fun ClassChange.toManual(classCode: String) = ManualChange(
    id = if (manualId != 0L) manualId else System.currentTimeMillis(),
    classCode = classCode,
    fromDay = fromDay,
    toDay = toDay,
    startMin = startMin,
    endMin = endMin,
    room = room,
)
