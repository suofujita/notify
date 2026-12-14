package vn.nhacnho.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import vn.nhacnho.ExamEntry
import vn.nhacnho.ExamParser
import vn.nhacnho.ExamState
import vn.nhacnho.Repo
import vn.nhacnho.SchedulePrefs
import vn.nhacnho.ScheduleNotifier
import vn.nhacnho.dayKey

/** Tab con "Lịch thi" trong mục Lịch học. */
const val CLASSES_TAB_EXAMS = 2

private val EXAM_RED = Color(0xFFC62828)

/** "còn 3 ngày" / "hôm nay" / "đã thi". */
fun examCountdown(e: ExamEntry, now: Long = System.currentTimeMillis()): String {
    val today = dayKey(now)
    val days = vn.nhacnho.daysBetween(today, e.day)
    return when {
        e.startMillis + 3 * 3600_000L < now -> "đã thi"
        days == 0 -> "hôm nay"
        days == 1 -> "ngày mai"
        else -> "còn $days ngày"
    }
}

@Composable
fun ExamsTab() {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val tkb by repo.timetable.collectAsState()
    val exams by repo.exams.collectAsState()
    var importing by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    val entries = remember(tkb, exams) { exams.entries(tkb.parsed) }
    val missing = remember(tkb, exams) { exams.missing(tkb.parsed) }
    val upcoming = entries.filter { it.startMillis + 3 * 3600_000L >= now }
    val done = entries - upcoming.toSet()

    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "head") {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Lịch thi cuối kỳ ${exams.term.ifEmpty { "?" }} · ${entries.size} môn", style = MaterialTheme.typography.titleMedium)
                    upcoming.firstOrNull()?.let {
                        Text(
                            "Môn thi tới: ${it.name} – ${ScheduleNotifier.weekdayDay(it.day)}, ${examCountdown(it, now)}",
                            color = EXAM_RED,
                        )
                    }
                    Text(
                        "Giờ thi: Kíp 1 07:00 · Kíp 2 09:30 · Kíp 3 12:30 · Kíp 4 15:00 · Kíp 5 17:30",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = { importing = true }) { Text("📋 Nhập lịch thi mới") }
                }
            }
        }
        item(key = "settings") { ExamReminderSettings() }
        if (entries.isEmpty()) {
            item(key = "none") {
                Text(
                    "Chưa có lịch thi của các lớp trong thời khoá biểu.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
        items(upcoming, key = { "x" + it.key }) { ExamCard(it, now) }
        if (missing.isNotEmpty()) {
            item(key = "missing") {
                Text(
                    "Không có trong lịch thi: " + missing.joinToString(", ") { "${it.name} (${it.courseCode})" } +
                        ". Hỏi giảng viên / xem thông báo của lớp.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        if (done.isNotEmpty()) {
            item(key = "doneTitle") { Text("Đã thi", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp)) }
            items(done.reversed(), key = { "d" + it.key }) { ExamCard(it, now) }
        }
    }
    if (importing) {
        ExamImportDialog(
            cur = exams,
            onDismiss = { importing = false },
            onSave = { repo.saveExams(it); importing = false },
        )
    }
}

@Composable
fun ExamCard(e: ExamEntry, now: Long = System.currentTimeMillis()) {
    val countdown = examCountdown(e, now)
    val past = countdown == "đã thi"
    val soon = !past && vn.nhacnho.daysBetween(dayKey(now), e.day) <= 3
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (soon) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        else CardDefaults.cardColors(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${ScheduleNotifier.weekdayDay(e.day)} · ${e.timeText}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (past) MaterialTheme.colorScheme.onSurfaceVariant else EXAM_RED,
                    modifier = Modifier.weight(1f),
                )
                Text(countdown, style = MaterialTheme.typography.labelLarge)
            }
            Text(
                "📝 ${e.name}",
                style = MaterialTheme.typography.titleMedium,
                color = if (past) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
            )
            Text("📍 ${e.rooms} · Tuần ${e.week} · ${e.classCode} – ${e.courseCode}", style = MaterialTheme.typography.bodySmall)
            if (e.detail.isNotEmpty()) {
                Text(e.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Hàng chip chọn số phút; -1 = tắt. */
@Composable
private fun MinuteChips(label: String, options: List<Int>, value: Int, unit: String = "phút", onChange: (Int) -> Unit) {
    Text(label, style = MaterialTheme.typography.bodyMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { m ->
            FilterChip(
                selected = value == m,
                onClick = { onChange(m) },
                label = {
                    Text(
                        when {
                            m < 0 || (m == 0 && unit != "phút") -> "Tắt"
                            m == 0 -> "Đúng giờ"
                            else -> "$m $unit"
                        },
                    )
                },
            )
        }
    }
}

@Composable
private fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ClassReminderSettings() {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val p by repo.schedPrefs.collectAsState()
    fun set(n: SchedulePrefs) = repo.saveSchedPrefs(n)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("🔔 Nhắc lịch học", style = MaterialTheme.typography.titleMedium)
            MinuteChips("Nhắc trước mỗi buổi học", listOf(-1, 0, 5, 10, 15, 30, 60), p.classBeforeMin) {
                set(p.copy(classBeforeMin = it))
            }
            CheckRow("21:00 tối hôm trước: mai học gì (cả buổi đổi / nghỉ)", p.dailyDigest) { set(p.copy(dailyDigest = it)) }
        }
    }
}

@Composable
private fun ExamReminderSettings() {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val p by repo.schedPrefs.collectAsState()
    fun set(n: SchedulePrefs) = repo.saveSchedPrefs(n)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("🔔 Nhắc lịch thi", style = MaterialTheme.typography.titleMedium)
            MinuteChips("Nhắc trước giờ thi", listOf(-1, 30, 60, 90, 120), p.examBeforeMin) { set(p.copy(examBeforeMin = it)) }
            MinuteChips("Nhắc sớm lúc 20:00, trước", listOf(0, 2, 3, 5, 7), p.examDaysBefore, unit = "ngày") {
                set(p.copy(examDaysBefore = it.coerceAtLeast(0)))
            }
            CheckRow("20:00 tối hôm trước ngày thi", p.examEvening) { set(p.copy(examEvening = it)) }
        }
    }
}

@Composable
private fun ExamImportDialog(cur: ExamState, onDismiss: () -> Unit, onSave: (ExamState) -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val tkb by repo.timetable.collectAsState()
    var text by remember { mutableStateOf("") }
    var fromFile by remember { mutableStateOf("") } // nội dung file đã lọc
    var fileInfo by remember { mutableStateOf("") }
    var term by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val raw = try {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            } catch (e: Exception) {
                ""
            }
            val all = ExamParser.parse(raw).size
            fromFile = ExamParser.filterFor(raw, tkb.parsed)
            fileInfo = if (all == 0) "Không đọc được dòng lịch thi nào trong file."
            else "File có $all dòng lịch thi, ${fromFile.lines().count { it.isNotBlank() }} dòng thuộc lớp của bạn."
        }
    }
    val source = if (fromFile.isNotBlank()) fromFile else ExamParser.filterFor(text, tkb.parsed)
    val preview = remember(source, tkb) { ExamState(term, source).entries(tkb.parsed) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nhập lịch thi") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Chọn file lịch thi toàn trường (.txt, chép từ PDF), hoặc dán các dòng lịch thi vào ô dưới. " +
                        "App chỉ giữ các dòng có mã lớp trong thời khoá biểu. Lịch thi cũ sẽ được thay.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(onClick = { picker.launch(arrayOf("text/*")) }) { Text("📂 Chọn file .txt") }
                if (fileInfo.isNotEmpty()) Text(fileInfo, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = text, onValueChange = { text = it; fromFile = ""; fileInfo = "" },
                    label = { Text("…hoặc dán các dòng lịch thi") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 220.dp),
                )
                OutlinedTextField(
                    value = term, onValueChange = { term = it.take(8) },
                    label = { Text("Kỳ (vd 20262)") }, singleLine = true,
                )
                if (text.isNotBlank() || fileInfo.isNotEmpty()) {
                    Text(
                        "Tìm thấy ${preview.size} môn thi của bạn",
                        color = if (preview.isEmpty()) MaterialTheme.colorScheme.error else Color(0xFF2E7D32),
                    )
                    preview.forEach {
                        Text(
                            "• ${it.name}: ${ScheduleNotifier.weekdayDay(it.day)} ${it.timeText} · ${it.rooms}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = preview.isNotEmpty(),
                onClick = { onSave(ExamState(term.ifBlank { cur.term }, source.trim())) },
            ) { Text("Lưu") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } },
    )
}
