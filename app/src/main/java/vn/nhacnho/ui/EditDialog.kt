package vn.nhacnho.ui

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import vn.nhacnho.tr
import vn.nhacnho.Media
import vn.nhacnho.mmss
import java.io.File
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import vn.nhacnho.AlarmScheduler
import vn.nhacnho.Item
import vn.nhacnho.ItemType
import vn.nhacnho.WEEK_DAYS
import vn.nhacnho.dayLabel
import java.util.Calendar

private val BEFORE_OPTIONS = listOf(0, 5, 15, 30, 60, 120, 1440)

fun beforeLabel(min: Int): String = when {
    min == 0 -> tr("đúng giờ", "on time")
    min < 60 -> tr("$min phút", "$min min before")
    min < 1440 -> tr("${min / 60} giờ", "${min / 60} h before")
    else -> tr("${min / 1440} ngày", "${min / 1440} d before")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditDialog(
    initial: Item,
    onDismiss: () -> Unit,
    onSave: (Item) -> Unit,
    onDelete: (Item) -> Unit,
) {
    val ctx = LocalContext.current
    val type = initial.type
    val isNew = initial.id == 0

    var title by remember { mutableStateOf(initial.title) }
    var time by remember { mutableLongStateOf(initial.timeMillis) }
    var hour by remember { mutableIntStateOf(initial.hour) }
    var minute by remember { mutableIntStateOf(initial.minute) }
    var days by remember { mutableStateOf(initial.repeatDays) }
    var location by remember { mutableStateOf(initial.location) }
    var note by remember { mutableStateOf(initial.note) }
    var before by remember { mutableIntStateOf(initial.remindBeforeMin) }
    var error by remember { mutableStateOf<String?>(null) }

    // ---- Đính kèm: ảnh + ghi âm ----
    var audioPath by remember { mutableStateOf(initial.audioPath) }
    var images by remember { mutableStateOf(initial.images) }
    var docs by remember { mutableStateOf(initial.docs) }
    var newFiles by remember { mutableStateOf(setOf<String>()) } // file tạo trong lần sửa này
    var viewingImage by remember { mutableStateOf<String?>(null) }

    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recFile by remember { mutableStateOf<File?>(null) }
    var recStart by remember { mutableLongStateOf(0L) }
    var recElapsed by remember { mutableLongStateOf(0L) }

    LaunchedEffect(recorder) {
        while (recorder != null) {
            recElapsed = System.currentTimeMillis() - recStart
            delay(250)
        }
    }

    fun startRec() {
        val f = Media.newAudioFile(ctx)
        val r = Media.newRecorder(ctx)
        try {
            Media.startRecording(r, f)
            recorder = r
            recFile = f
            recStart = System.currentTimeMillis()
            recElapsed = 0
        } catch (e: Exception) {
            r.release()
            f.delete()
            error = tr("Không ghi âm được", "Couldn't record")
        }
    }

    fun stopRec() {
        val r = recorder ?: return
        val f = recFile
        recorder = null
        recFile = null
        try {
            r.stop()
            if (f != null) {
                newFiles = newFiles + f.absolutePath
                audioPath = f.absolutePath // thay bản ghi cũ (nếu có)
            }
        } catch (e: RuntimeException) {
            f?.delete() // ghi quá ngắn
        } finally {
            r.release()
        }
    }

    // Đóng hộp thoại khi đang ghi → dừng và bỏ file dở
    DisposableEffect(Unit) {
        onDispose {
            recorder?.let {
                try { it.stop() } catch (e: RuntimeException) { }
                it.release()
                recFile?.delete()
            }
        }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startRec() else error = tr("Cần quyền micro để ghi âm", "Microphone permission needed")
    }

    /** Huỷ: xoá file vừa tạo. Lưu: xoá file cũ không còn dùng. */
    val cancel = {
        Media.delete(newFiles)
        onDismiss()
    }
    fun commit(item: Item) {
        Media.delete((initial.allPaths + newFiles) - item.allPaths)
        onSave(item)
    }

    PaperDialog(
        style = PaperStyle.STICKY,
        emoji = when (type) {
            ItemType.REMINDER -> "🔔"
            ItemType.EVENT -> "📅"
            ItemType.ALARM -> "⏰"
        },
        title = (if (isNew) tr("Thêm ", "Add ") else tr("Sửa ", "Edit ")) + type.label.lowercase(),
        subtitle = if (type == ItemType.ALARM) null else fmtDate(time),
        onDismissRequest = { if (recorder == null) cancel() },
        content = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    colors = paperFieldColors(PaperStyle.STICKY),
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = {
                        Text(
                            when (type) {
                                ItemType.REMINDER -> tr("Nhắc việc gì?", "Remind me to…")
                                ItemType.EVENT -> tr("Tên sự kiện", "Event name")
                                ItemType.ALARM -> tr("Nhãn", "Label")
                            },
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (type == ItemType.ALARM) {
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(ctx, { _, h, m -> hour = h; minute = m }, hour, minute, true).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("%02d:%02d".format(hour, minute), style = MaterialTheme.typography.headlineMedium)
                    }
                    Text(tr("Lặp lại: ", "Repeat: ") + vn.nhacnho.repeatText(days), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WEEK_DAYS.forEach { d ->
                            FilterChip(
                                selected = d in days,
                                onClick = { days = if (d in days) days - d else days + d },
                                label = { Text(dayLabel(d)) },
                            )
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { pickDate(ctx, time) { time = it; error = null } },
                            modifier = Modifier.weight(1f),
                        ) { Text(fmtDate(time)) }
                        OutlinedButton(onClick = { pickTime(ctx, time) { time = it; error = null } }) {
                            Text(fmtTime(time))
                        }
                    }
                }

                if (type == ItemType.EVENT) {
                    OutlinedTextField(
                        colors = paperFieldColors(PaperStyle.STICKY),
                        value = location,
                        onValueChange = { location = it },
                        label = { Text(tr("Địa điểm (tuỳ chọn)", "Location (optional)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(tr("Báo trước", "Remind"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BEFORE_OPTIONS.forEach { m ->
                            FilterChip(
                                selected = before == m,
                                onClick = { before = m; error = null },
                                label = { Text(beforeLabel(m)) },
                            )
                        }
                    }
                }

                if (type != ItemType.ALARM) {
                    OutlinedTextField(
                        colors = paperFieldColors(PaperStyle.STICKY),
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(tr("Ghi chú (tuỳ chọn)", "Note (optional)")) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (type != ItemType.ALARM) {
                    Text(tr("Đính kèm", "Attachments"), style = MaterialTheme.typography.labelLarge)

                    // Ảnh + file
                    AttachmentsEditor(
                        images = images,
                        onImagesChange = { images = it },
                        docs = docs,
                        onDocsChange = { docs = it },
                        onNewFiles = { newFiles = newFiles + it },
                        onError = { error = it },
                    )

                    // Ghi âm
                    when {
                        recorder != null -> FilledTonalButton(
                            onClick = { stopRec() },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(tr("● Đang ghi ${mmss(recElapsed)} – bấm để dừng", "● Recording ${mmss(recElapsed)} – tap to stop")) }

                        audioPath.isNotEmpty() -> {
                            AudioPlayerRow(audioPath, onDelete = { audioPath = "" })
                            TextButton(onClick = {
                                if (hasMic(ctx)) startRec() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }) { Text(tr("🎙 Ghi lại bản khác", "🎙 Record again")) }
                        }

                        else -> FilledTonalButton(
                            onClick = {
                                if (hasMic(ctx)) startRec() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(tr("🎙 Ghi âm lời nhắc", "🎙 Record a voice note")) }
                    }
                }

                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = recorder == null, onClick = {
                val cleanTitle = title.trim().ifEmpty { if (type == ItemType.ALARM) tr("Báo thức", "Alarm") else "" }
                if (cleanTitle.isEmpty()) {
                    error = tr("Nhập tiêu đề đã nhé", "Please enter a title")
                    return@TextButton
                }
                val item = initial.copy(
                    title = cleanTitle,
                    timeMillis = time,
                    hour = hour,
                    minute = minute,
                    repeatDays = days,
                    location = location.trim(),
                    note = note.trim(),
                    remindBeforeMin = before,
                    enabled = true,
                    audioPath = if (type == ItemType.ALARM) "" else audioPath,
                    images = if (type == ItemType.ALARM) emptyList() else images,
                    docs = if (type == ItemType.ALARM) emptyList() else docs,
                )
                val now = System.currentTimeMillis()
                when {
                    type == ItemType.REMINDER && time <= now -> {
                        error = tr("Giờ nhắc phải ở tương lai", "Reminder time must be in the future")
                        return@TextButton
                    }
                    type == ItemType.EVENT && isNew && time <= now -> {
                        error = tr("Sự kiện phải ở tương lai", "Event must be in the future")
                        return@TextButton
                    }
                    type == ItemType.EVENT && time > now && AlarmScheduler.nextTrigger(item, now) == null -> {
                        error = tr("Mốc báo trước đã qua – chọn mốc ngắn hơn", "That reminder time has passed – pick a shorter one")
                        return@TextButton
                    }
                }
                commit(item)
            }) { Text(tr("Lưu", "Save")) }
        },
        dismissButton = {
            Row {
                if (!isNew) {
                    TextButton(
                        onClick = { onDelete(initial) },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text(tr("Xoá", "Delete")) }
                }
                TextButton(onClick = { if (recorder != null) stopRec(); cancel() }) { Text(tr("Huỷ", "Cancel")) }
            }
        },
    )
}

private fun hasMic(ctx: Context) =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

internal fun pickDate(ctx: Context, current: Long, onPicked: (Long) -> Unit) {
    val c = Calendar.getInstance().apply { timeInMillis = current }
    DatePickerDialog(
        ctx,
        { _, y, m, d ->
            c.set(y, m, d)
            onPicked(c.timeInMillis)
        },
        c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH),
    ).apply { datePicker.minDate = System.currentTimeMillis() - 1000 }.show()
}

private fun pickTime(ctx: Context, current: Long, onPicked: (Long) -> Unit) {
    val c = Calendar.getInstance().apply { timeInMillis = current }
    TimePickerDialog(
        ctx,
        { _, h, m ->
            c.set(Calendar.HOUR_OF_DAY, h)
            c.set(Calendar.MINUTE, m)
            c.set(Calendar.SECOND, 0)
            c.set(Calendar.MILLISECOND, 0)
            onPicked(c.timeInMillis)
        },
        c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true,
    ).show()
}
