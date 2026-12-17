package vn.nhacnho.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import vn.nhacnho.tr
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

private val EXAM_RED = Color(0xFFC62828)
private val EXAM_PINK = Color(0xFFFFEBEE)

/** "còn 3 ngày" / "hôm nay" / "đã thi". */
fun examCountdown(e: ExamEntry, now: Long = System.currentTimeMillis()): String {
    val today = dayKey(now)
    val days = vn.nhacnho.daysBetween(today, e.day)
    return when {
        examPast(e, now) -> tr("đã thi", "done")
        days == 0 -> tr("hôm nay", "today")
        days == 1 -> tr("ngày mai", "tomorrow")
        else -> tr("còn $days ngày", "in $days days")
    }
}

fun examPast(e: ExamEntry, now: Long = System.currentTimeMillis()) = e.startMillis + 3 * 3600_000L < now

/** Mục 📝 Lịch thi: đếm ngược, lịch tháng đánh dấu ngày thi, danh sách môn, cài đặt nhắc. */
@Composable
fun ExamsScreen() {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val tkb by repo.timetable.collectAsState()
    val exams by repo.exams.collectAsState()
    var importing by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    val today = dayKey(now)
    val entries = remember(tkb, exams) { exams.entries(tkb.parsed) }
    val missing = remember(tkb, exams) { exams.missing(tkb.parsed) }
    val upcoming = entries.filter { !examPast(it, now) }
    val done = entries - upcoming.toSet()
    val byDay = remember(entries) { entries.groupBy { it.day } }
    // Mở ra ở tháng có môn thi gần nhất
    var day by rememberSaveable { mutableStateOf(upcoming.firstOrNull()?.day ?: today) }
    val month = day.take(7)
    val dayExams = byDay[day].orEmpty()
    val monthExams = entries.filter { it.day.startsWith(month) }

    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "head") { ExamHeader(exams.term, entries.size, upcoming.firstOrNull(), upcoming.size, now) }
        item(key = "month") {
            ExamMonthGrid(day = day, today = today, byDay = byDay, onDayChange = { day = it })
        }
        item(key = "dayTitle") {
            Text(
                if (dayExams.isNotEmpty()) "📌 " + ScheduleNotifier.weekdayDay(day)
                else tr("Môn thi trong tháng ${month.drop(5).trimStart('0')}", "Exams in ${monthName(month)}"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        val shown = dayExams.ifEmpty { monthExams }
        if (shown.isEmpty()) {
            item(key = "none") {
                Text(
                    if (entries.isEmpty()) tr("Chưa có lịch thi của các lớp trong thời khoá biểu.", "No exams for your timetable classes yet.")
                    else tr("Tháng này không có môn thi nào.", "No exams this month."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
        items(shown, key = { "s" + it.key }) { ExamCard(it, now) }
        if (upcoming.isNotEmpty()) {
            item(key = "allTitle") {
                Text(tr("Sắp thi (${upcoming.size})", "Upcoming (${upcoming.size})"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
            }
            items(upcoming, key = { "u" + it.key }) { ExamRow(it, now, selected = it.day == day) { day = it.day } }
        }
        if (missing.isNotEmpty()) {
            item(key = "missing") {
                Text(
                    tr("Không có trong lịch thi: ", "Not in the exam list: ") +
                        missing.joinToString(", ") { "${it.name} (${it.courseCode})" } +
                        tr(". Hỏi giảng viên / xem thông báo của lớp.", ". Ask your lecturer / check class announcements."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        if (done.isNotEmpty()) {
            item(key = "doneTitle") { Text(tr("Đã thi", "Done"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp)) }
            items(done.reversed(), key = { "d" + it.key }) { ExamRow(it, now, selected = it.day == day) { day = it.day } }
        }
        item(key = "settings") { ExamReminderSettings() }
        item(key = "import") {
            OutlinedButton(onClick = { importing = true }, modifier = Modifier.fillMaxWidth()) {
                Text(tr("📋 Nhập lịch thi mới", "📋 Import new exam schedule"))
            }
        }
        item(key = "kip") {
            Text(
                tr("Giờ thi: ", "Exam slots: ") + "Kíp 1 07:00 · Kíp 2 09:30 · Kíp 3 12:30 · Kíp 4 15:00 · Kíp 5 17:30",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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

private fun monthName(month: String): String {
    val (y, m) = month.split("-").map { it.toInt() }
    return java.time.Month.of(m).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + " $y"
}

/** Thẻ đầu trang: kỳ thi, môn tiếp theo và số ngày còn lại (chữ to). */
@Composable
private fun ExamHeader(term: String, total: Int, next: ExamEntry?, left: Int, now: Long) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = EXAM_PINK, contentColor = Color(0xFF3E2723)),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(vn.nhacnho.R.drawable.banner_exam_study), null,
                Modifier.size(92.dp).clip(RoundedCornerShape(16.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
            Column(Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    tr("Thi cuối kỳ ${term.ifEmpty { "?" }}", "Final exams ${term.ifEmpty { "?" }}"),
                    style = MaterialTheme.typography.labelLarge,
                    color = EXAM_RED,
                )
                if (next != null) {
                    Text(next.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("${ScheduleNotifier.weekdayDay(next.day)} · ${next.timeText} · ${next.rooms}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        tr("Còn $left/$total môn", "$left of $total exams left"),
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    Text(
                        if (total == 0) tr("Chưa có lịch thi", "No exams yet") else tr("Đã thi xong cả $total môn 🎉", "All $total exams done 🎉"),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (next != null) {
                val days = vn.nhacnho.daysBetween(dayKey(now), next.day)
                Column(
                    Modifier.size(76.dp).clip(RoundedCornerShape(18.dp)).background(EXAM_RED),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(if (days <= 0) "!" else "$days", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text(
                        when {
                            days <= 0 -> tr("hôm nay", "today")
                            days == 1 -> tr("ngày", "day")
                            else -> tr("ngày", "days")
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

/** Lịch tháng: ngày thi tô đỏ, ghi kíp thi. */
@Composable
private fun ExamMonthGrid(day: String, today: String, byDay: Map<String, List<ExamEntry>>, onDayChange: (String) -> Unit) {
    val sel = java.time.LocalDate.parse(day)
    val first = sel.withDayOfMonth(1)
    fun shiftMonth(n: Long) {
        val m = first.plusMonths(n)
        onDayChange(m.withDayOfMonth(sel.dayOfMonth.coerceAtMost(m.lengthOfMonth())).toString())
    }
    val cs = MaterialTheme.colorScheme
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { shiftMonth(-1) }) { Text("◀") }
                Text(
                    tr("Tháng ${first.monthValue}/${first.year}", monthName(first.toString().take(7))),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { shiftMonth(1) }) { Text("▶") }
            }
            if (day != today) {
                Text(
                    tr("Về hôm nay", "Back to today"),
                    color = cs.primary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.CenterHorizontally).clickable { onDayChange(today) }.padding(4.dp),
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                weekdayHeaders().forEachIndexed { i, w ->
                    Text(
                        w, Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (i == 6) cs.error else cs.onSurfaceVariant,
                    )
                }
            }
            val lead = first.dayOfWeek.value - 1 // T2 = 0
            val len = first.lengthOfMonth()
            val rows = (lead + len + 6) / 7
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val dom = r * 7 + c - lead + 1
                        Box(Modifier.weight(1f).aspectRatio(0.9f).padding(2.dp)) {
                            if (dom in 1..len) {
                                val key = first.withDayOfMonth(dom).toString()
                                val ex = byDay[key].orEmpty()
                                val isSel = key == day
                                var mod = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))
                                mod = when {
                                    ex.isNotEmpty() -> mod.background(if (isSel) EXAM_RED else EXAM_PINK)
                                    isSel -> mod.background(cs.primary)
                                    else -> mod
                                }
                                if (key == today) mod = mod.border(1.5.dp, cs.primary, RoundedCornerShape(10.dp))
                                Column(
                                    mod.clickable { onDayChange(key) }.padding(top = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        "$dom",
                                        fontSize = 15.sp,
                                        fontWeight = if (ex.isNotEmpty() || key == today) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            isSel -> Color.White
                                            ex.isNotEmpty() -> EXAM_RED
                                            c == 6 -> cs.error
                                            else -> cs.onSurface
                                        },
                                    )
                                    if (ex.isNotEmpty()) {
                                        Text(
                                            ex.joinToString(" ") { "K${it.kip}" },
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            color = if (isSel) Color.White else EXAM_RED,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** T2…CN / Mon…Sun. */
fun weekdayHeaders(): List<String> =
    if (vn.nhacnho.Lang.isEn) listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
    else listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

/** Dòng gọn trong danh sách: ngày · tên môn · đếm ngược. */
@Composable
private fun ExamRow(e: ExamEntry, now: Long, selected: Boolean, onClick: () -> Unit) {
    val past = examPast(e, now)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (selected) EXAM_PINK else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                .background(if (past) MaterialTheme.colorScheme.surfaceVariant else EXAM_RED),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(e.day.takeLast(2), color = if (past) MaterialTheme.colorScheme.onSurfaceVariant else Color.White, fontWeight = FontWeight.Bold)
            Text(tr("Th", "M") + e.day.substring(5, 7).trimStart('0'), fontSize = 9.sp, color = if (past) MaterialTheme.colorScheme.onSurfaceVariant else Color.White)
        }
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(e.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (past) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified)
            Text("${e.timeText} · ${e.rooms}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(examCountdown(e, now), style = MaterialTheme.typography.labelMedium, color = if (past) MaterialTheme.colorScheme.onSurfaceVariant else EXAM_RED)
    }
}

@Composable
fun ExamCard(e: ExamEntry, now: Long = System.currentTimeMillis()) {
    val countdown = examCountdown(e, now)
    val past = examPast(e, now)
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
            Text("📍 ${e.rooms} · " + tr("Tuần", "Week") + " ${e.week} · ${e.classCode} – ${e.courseCode}", style = MaterialTheme.typography.bodySmall)
            if (e.detail.isNotEmpty()) {
                Text(e.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Hàng chip chọn số phút; -1 = tắt. */
@Composable
private fun MinuteChips(label: String, options: List<Int>, value: Int, days: Boolean = false, onChange: (Int) -> Unit) {
    Text(label, style = MaterialTheme.typography.bodyMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { m ->
            FilterChip(
                selected = value == m,
                onClick = { onChange(m) },
                label = {
                    Text(
                        when {
                            m < 0 || (m == 0 && days) -> tr("Tắt", "Off")
                            m == 0 -> tr("Đúng giờ", "On time")
                            days -> tr("$m ngày", "$m days")
                            else -> tr("$m phút", "$m min")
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

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ClassReminderSettings() {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val p by repo.schedPrefs.collectAsState()
    fun set(n: SchedulePrefs) = repo.saveSchedPrefs(n)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tr("🔔 Nhắc lịch học", "🔔 Class reminders"), style = MaterialTheme.typography.titleMedium)
            Text(tr("Nhắc trước mỗi buổi học (chọn được nhiều mốc)", "Remind before each class (pick several)"), style = MaterialTheme.typography.bodyMedium)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 5, 10, 15, 30, 60, 90, 120).forEach { m ->
                    FilterChip(
                        selected = m in p.classBeforeMins,
                        onClick = { set(p.copy(classBeforeMins = if (m in p.classBeforeMins) p.classBeforeMins - m else p.classBeforeMins + m)) },
                        label = {
                            Text(
                                when {
                                    m == 0 -> tr("Đúng giờ", "On time")
                                    m >= 60 && m % 60 == 0 -> tr("${m / 60} tiếng", "${m / 60} h")
                                    else -> tr("$m phút", "$m min")
                                },
                            )
                        },
                    )
                }
            }
            Text(
                if (p.classBeforeMins.isEmpty()) tr("🔕 Đang tắt nhắc trước buổi học", "🔕 Class reminders are off")
                else tr("Sẽ nhắc trước: ", "Reminds before: ") + p.classBeforeMins.sorted().joinToString(", ") { if (it == 0) tr("đúng giờ", "on time") else tr("$it phút", "$it min") },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            CheckRow(tr("21:00 tối hôm trước: mai học gì (cả buổi đổi / nghỉ)", "21:00 the evening before: tomorrow's classes (incl. moved / cancelled)"), p.dailyDigest) { set(p.copy(dailyDigest = it)) }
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
            Text(tr("🔔 Nhắc lịch thi", "🔔 Exam reminders"), style = MaterialTheme.typography.titleMedium)
            MinuteChips(tr("Nhắc trước giờ thi", "Remind before the exam"), listOf(-1, 30, 60, 90, 120), p.examBeforeMin) { set(p.copy(examBeforeMin = it)) }
            MinuteChips(tr("Nhắc sớm lúc 20:00, trước", "Early reminder at 20:00,"), listOf(0, 2, 3, 5, 7), p.examDaysBefore, days = true) {
                set(p.copy(examDaysBefore = it.coerceAtLeast(0)))
            }
            CheckRow(tr("20:00 tối hôm trước ngày thi", "20:00 the evening before the exam"), p.examEvening) { set(p.copy(examEvening = it)) }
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
            fileInfo = if (all == 0) tr("Không đọc được dòng lịch thi nào trong file.", "No exam rows found in the file.")
            else fromFile.lines().count { it.isNotBlank() }.let { n -> tr("File có $all dòng lịch thi, $n dòng thuộc lớp của bạn.", "File has $all exam rows, $n belong to your classes.") }
        }
    }
    val source = if (fromFile.isNotBlank()) fromFile else ExamParser.filterFor(text, tkb.parsed)
    val preview = remember(source, tkb) { ExamState(term, source).entries(tkb.parsed) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Nhập lịch thi", "Import exam schedule")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    tr(
                        "Chọn file lịch thi toàn trường (.txt, chép từ PDF), hoặc dán các dòng lịch thi vào ô dưới. " +
                            "App chỉ giữ các dòng có mã lớp trong thời khoá biểu. Lịch thi cũ sẽ được thay.",
                        "Pick the school-wide exam file (.txt, copied from the PDF), or paste exam rows below. " +
                            "Only rows with class codes from your timetable are kept. The old schedule is replaced.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(onClick = { picker.launch(arrayOf("text/*")) }) { Text(tr("📂 Chọn file .txt", "📂 Pick .txt file")) }
                if (fileInfo.isNotEmpty()) Text(fileInfo, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = text, onValueChange = { text = it; fromFile = ""; fileInfo = "" },
                    label = { Text(tr("…hoặc dán các dòng lịch thi", "…or paste exam rows")) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 220.dp),
                )
                OutlinedTextField(
                    value = term, onValueChange = { term = it.take(8) },
                    label = { Text(tr("Kỳ (vd 20262)", "Term (e.g. 20262)")) }, singleLine = true,
                )
                if (text.isNotBlank() || fileInfo.isNotEmpty()) {
                    Text(
                        tr("Tìm thấy ${preview.size} môn thi của bạn", "Found ${preview.size} of your exams"),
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
            ) { Text(tr("Lưu", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Huỷ", "Cancel")) } },
    )
}
