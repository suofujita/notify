package vn.nhacnho.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import vn.nhacnho.tr
import vn.nhacnho.Attend
import vn.nhacnho.ClassCourse
import vn.nhacnho.ClassSession
import vn.nhacnho.Repo
import vn.nhacnho.TimetableParser
import vn.nhacnho.TimetableState
import vn.nhacnho.dayKey
import vn.nhacnho.dayShort
import vn.nhacnho.dayToMillis
import vn.nhacnho.week1FromCurrent
import vn.nhacnho.weekOf
import java.util.Calendar

private val GREEN = Color(0xFF2E7D32)

/** "✓ Đi học" / "✗ Vắng" / "" kèm số lần lên bảng. */
fun attendText(a: Attend?): String = buildList {
    when (a?.status) {
        Attend.PRESENT -> add("✓ Đi học")
        Attend.ABSENT -> add(if (a.madeUp) "✗ Vắng (đã làm bù)" else "✗ Vắng")
    }
    if ((a?.boards ?: 0) > 0) add("✋ Lên bảng ${a!!.boards}")
}.joinToString(" · ")

/** Mục 📚 Lịch học: Theo ngày · Theo môn · Thời khoá biểu. (Lịch thi là mục riêng: [ExamsScreen].) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassesScreen(sub: Int, onSub: (Int) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            listOf(tr("📅 Ngày", "📅 Day"), tr("📊 Môn", "📊 Course"), tr("🗂 TKB", "🗂 Timetable")).forEachIndexed { i, label ->
                SegmentedButton(
                    selected = sub == i,
                    onClick = { onSub(i) },
                    shape = SegmentedButtonDefaults.itemShape(i, 3),
                ) { Text(label, maxLines = 1) }
            }
        }
        when (sub) {
            0 -> ByDayTab()
            1 -> ByCourseTab()
            else -> TimetableTab()
        }
    }
}

// ---------------- Theo ngày ----------------

@Composable
private fun ByDayTab() {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val tkb by repo.timetable.collectAsState()
    val att by repo.attendance.collectAsState()
    var day by rememberSaveable { mutableStateOf(dayKey(System.currentTimeMillis())) }
    var open by remember { mutableStateOf<ClassSession?>(null) }
    val today = dayKey(System.currentTimeMillis())

    val sessions = remember(tkb, day) { tkb.parsed.sessionsOn(day, tkb.week1) }
    val exams by repo.exams.collectAsState()
    val dayExams = remember(tkb, exams, day) { exams.entries(tkb.parsed).filter { it.day == day } }
    val moved = remember(tkb, day) { tkb.parsed.movedAwayOn(day) }
    // Buổi trong 14 ngày qua mà chưa đánh dấu (để điểm danh bù; buổi cũ hơn xem ở tab Theo môn)
    val unmarked = remember(tkb, att, today) {
        val from = java.time.LocalDate.parse(today).minusDays(14).toString()
        tkb.parsed.allSessions(tkb.week1).filter { it.day < today && it.day >= from && (att[it.key]?.status ?: 0) == 0 }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "nav") {
            DayNavigator(day) { day = it }
            Text(
                "Tuần ${weekOf(day, tkb.week1)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        items(dayExams, key = { "x" + it.key }) { ExamCard(it) }
        if (sessions.isEmpty() && dayExams.isEmpty()) {
            item(key = "none") {
                Text(
                    if (day == today) "Hôm nay không có buổi học nào 🎉" else "Ngày này không có buổi học.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
        items(sessions, key = { "s" + it.key + it.startMin }) { s ->
            SessionCard(s, att[s.key], onOpen = { open = s })
        }
        moved.forEach { (c, ch) ->
            item(key = "m" + c.classCode + ch.fromDay) {
                Text(
                    "🚫 ${c.title}: " + (ch.toDay?.let { "chuyển sang ${dayShort(it)}" } ?: "nghỉ"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (unmarked.isNotEmpty()) {
            item(key = "unmarkedTitle") {
                Text(
                    "Chưa điểm danh (${unmarked.size} buổi trong 2 tuần qua)",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            items(unmarked.reversed(), key = { "u" + it.key + it.startMin }) { s ->
                SessionCard(s, att[s.key], showDay = true, onOpen = { open = s })
            }
        }
    }
    open?.let { s -> SessionDialog(s, onDismiss = { open = null }) }
}

/** Thẻ một buổi học, có nút tích Đi học / Vắng ngay trên thẻ. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionCard(s: ClassSession, a: Attend?, showDay: Boolean = false, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val cur = a ?: Attend(s.key)
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (showDay) "${weekdayShort(s.day)} ${dayShort(s.day)} · " else "") + s.timeText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (s.room.isNotEmpty()) Text("📍 ${s.room}", style = MaterialTheme.typography.labelLarge)
            }
            Text(s.course.title, style = MaterialTheme.typography.titleMedium)
            if (s.changeNote.isNotEmpty()) {
                Text("🔁 ${s.changeNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = cur.present,
                    onClick = { repo.saveAttend(cur.copy(status = if (cur.present) 0 else Attend.PRESENT)) },
                    label = { Text("✓ Đi học") },
                )
                FilterChip(
                    selected = cur.absent,
                    onClick = { repo.saveAttend(cur.copy(status = if (cur.absent) 0 else Attend.ABSENT)) },
                    label = { Text("✗ Vắng") },
                )
                if (cur.boards > 0) Text("✋ ${cur.boards}", style = MaterialTheme.typography.labelLarge)
                if (s.course.isLab && cur.absent) {
                    Text(
                        if (cur.madeUp) "đã bù" else "chưa bù",
                        color = if (cur.madeUp) GREEN else MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

/** Chi tiết một buổi: đi học / vắng, lên bảng, làm bù (thí nghiệm), ghi chú. */
@Composable
fun SessionDialog(s: ClassSession, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val att by repo.attendance.collectAsState()
    val cur = att[s.key] ?: Attend(s.key)
    var note by remember(s.key) { mutableStateOf(cur.note) }
    fun save(a: Attend) = repo.saveAttend(a.copy(note = note))

    AlertDialog(
        onDismissRequest = { save(cur); onDismiss() },
        title = { Text(s.course.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${s.course.classCode} – ${s.course.courseCode}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${weekdayVi(dayToMillis(s.day))}, ${dayShort(s.day)} · Tuần ${s.week}")
                Text("🕒 ${s.timeText}" + (if (s.periods.isNotEmpty()) " (${s.periods})" else "") +
                    (if (s.room.isNotEmpty()) " · 📍 ${s.room}" else ""))
                if (s.changeNote.isNotEmpty()) Text("🔁 ${s.changeNote}", color = MaterialTheme.colorScheme.tertiary)
                HorizontalDivider()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = cur.present,
                        onClick = { save(cur.copy(status = if (cur.present) 0 else Attend.PRESENT)) },
                        label = { Text("✓ Đi học") },
                    )
                    FilterChip(
                        selected = cur.absent,
                        onClick = { save(cur.copy(status = if (cur.absent) 0 else Attend.ABSENT)) },
                        label = { Text("✗ Vắng") },
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("✋ Lên bảng", modifier = Modifier.weight(1f))
                    TextButton(onClick = { save(cur.copy(boards = (cur.boards - 1).coerceAtLeast(0))) }) { Text("−") }
                    Text("${cur.boards}", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { save(cur.copy(boards = cur.boards + 1, status = Attend.PRESENT)) }) { Text("+") }
                }
                if (s.course.isLab && cur.absent) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = cur.madeUp, onCheckedChange = { save(cur.copy(madeUp = it)) })
                        Text("Đã đi làm bù", modifier = Modifier.weight(1f))
                    }
                    if (cur.madeUp) {
                        OutlinedButton(onClick = {
                            val c = Calendar.getInstance()
                            if (cur.madeUpDay.isNotEmpty()) c.timeInMillis = dayToMillis(cur.madeUpDay)
                            DatePickerDialog(ctx, { _, y, m, d ->
                                save(cur.copy(madeUpDay = "%04d-%02d-%02d".format(y, m + 1, d)))
                            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                        }) {
                            Text(if (cur.madeUpDay.isEmpty()) "Chọn ngày làm bù" else "Ngày làm bù: ${dayShort(cur.madeUpDay)}")
                        }
                    }
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text(tr("Ghi chú", "Note")) }, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { save(cur); onDismiss() }) { Text(tr("Xong", "Done")) } },
    )
}

private fun weekdayShort(day: String): String {
    val d = Calendar.getInstance().apply { timeInMillis = dayToMillis(day) }.get(Calendar.DAY_OF_WEEK)
    return if (d == Calendar.SUNDAY) "CN" else "T$d"
}

// ---------------- Theo môn ----------------

@Composable
private fun ByCourseTab() {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val tkb by repo.timetable.collectAsState()
    val att by repo.attendance.collectAsState()
    val today = dayKey(System.currentTimeMillis())
    val all = remember(tkb) { tkb.parsed.allSessions(tkb.week1) }
    var open by remember { mutableStateOf<ClassSession?>(null) }
    var expanded by rememberSaveable { mutableStateOf("") }

    // Thí nghiệm lên đầu, rồi theo tên
    val courses = tkb.parsed.courses.sortedWith(compareBy<ClassCourse>({ !it.isLab }, { it.name.lowercase() }))
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (courses.isEmpty()) {
            item { Text("Chưa có thời khoá biểu. Vào tab 🗂 TKB để dán.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(courses, key = { it.classCode }) { c ->
            val ss = all.filter { it.course.classCode == c.classCode }
            CourseCard(
                c, ss, att, today,
                expanded = expanded == c.classCode,
                onToggle = { expanded = if (expanded == c.classCode) "" else c.classCode },
                onOpen = { open = it },
            )
        }
    }
    open?.let { s -> SessionDialog(s, onDismiss = { open = null }) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseCard(
    c: ClassCourse,
    sessions: List<ClassSession>,
    att: Map<String, Attend>,
    today: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpen: (ClassSession) -> Unit,
) {
    val past = sessions.filter { it.day <= today }
    val absent = past.filter { att[it.key]?.absent == true }
    val present = past.filter { att[it.key]?.present == true }
    val unmarked = past.filter { (att[it.key]?.status ?: 0) == 0 && it.day < today }
    val boards = sessions.filter { (att[it.key]?.boards ?: 0) > 0 }
    val warn = c.isLab && absent.any { att[it.key]?.madeUp != true }
    Card(
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth(),
        colors = if (warn) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        else CardDefaults.cardColors(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(c.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(if (expanded) "▲" else "▼", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("${c.classCode} – ${c.courseCode}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (sessions.isEmpty()) {
                Text("Không có lịch học", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (c.isLab) {
                // Thí nghiệm: từng buổi + đủ 3 buổi chưa
                val done = sessions.count { att[it.key]?.present == true || (att[it.key]?.absent == true && att[it.key]?.madeUp == true) }
                sessions.forEachIndexed { i, s ->
                    val a = att[s.key]
                    val (label, color) = when {
                        a?.present == true -> "✓ Đã làm" to GREEN
                        a?.absent == true && a.madeUp ->
                            ("✓ Vắng, đã làm bù" + (if (a.madeUpDay.isNotEmpty()) " ${dayShort(a.madeUpDay)}" else "")) to GREEN
                        a?.absent == true -> "✗ Vắng, CHƯA làm bù" to MaterialTheme.colorScheme.error
                        s.day > today -> "Chưa tới" to MaterialTheme.colorScheme.onSurfaceVariant
                        else -> "Chưa đánh dấu" to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpen(s) }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Buổi ${i + 1} · ${weekdayShort(s.day)} ${dayShort(s.day)}", modifier = Modifier.weight(1f))
                        Text(label, color = color, style = MaterialTheme.typography.labelLarge)
                    }
                }
                Text(
                    if (done >= sessions.size) "✅ Đủ ${sessions.size}/${sessions.size} buổi"
                    else "Đã làm $done/${sessions.size} buổi",
                    fontWeight = FontWeight.SemiBold,
                    color = if (done >= sessions.size) GREEN else MaterialTheme.colorScheme.onSurface,
                )
            } else {
                Text("Đã qua ${past.size}/${sessions.size} buổi · Đi học ${present.size} · Vắng ${absent.size}" +
                    if (unmarked.isNotEmpty()) " · Chưa đánh dấu ${unmarked.size}" else "")
                if (absent.isNotEmpty()) {
                    Text("Ngày vắng: " + absent.joinToString(", ") { dayShort(it.day) }, color = MaterialTheme.colorScheme.error)
                }
            }
            if (boards.isNotEmpty()) {
                Text(
                    "✋ Lên bảng ${boards.sumOf { att[it.key]!!.boards }} lần: " +
                        boards.joinToString(", ") { s ->
                            val n = att[s.key]!!.boards
                            dayShort(s.day) + if (n > 1) " (×$n)" else ""
                        },
                )
            }
            if (expanded) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                sessions.forEach { s ->
                    val a = att[s.key]
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpen(s) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${weekdayShort(s.day)} ${dayShort(s.day)} · T${s.week}" + (if (s.changeNote.isNotEmpty()) " 🔁" else ""),
                            modifier = Modifier.weight(1f),
                            color = if (s.day > today) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(attendText(a).ifEmpty { if (s.day > today) "" else "—" }, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

// ---------------- Thời khoá biểu ----------------

@Composable
private fun TimetableTab() {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val tkb by repo.timetable.collectAsState()
    val today = dayKey(System.currentTimeMillis())
    var importing by remember { mutableStateOf(false) }
    val week = weekOf(today, tkb.week1)

    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "head") {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Kỳ ${tkb.term.ifEmpty { "?" }} · ${tkb.parsed.courses.size} lớp", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Tuần này là tuần", modifier = Modifier.weight(1f))
                        TextButton(onClick = { repo.saveTimetable(tkb.copy(week1 = week1FromCurrent(today, week - 1))) }) { Text("−") }
                        Text("$week", style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = { repo.saveTimetable(tkb.copy(week1 = week1FromCurrent(today, week + 1))) }) { Text("+") }
                    }
                    Text(
                        "Tuần 1 bắt đầu thứ 2, ${dayShort(tkb.week1)}/${tkb.week1.take(4)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = { importing = true }) { Text("📋 Dán thời khoá biểu kỳ mới") }
                }
            }
        }
        item(key = "remind") { ClassReminderSettings() }
        val byDay = listOf(
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY,
            Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY,
        )
        byDay.forEach { wd ->
            val rows = tkb.parsed.courses.flatMap { c -> c.slots.filter { it.weekday == wd }.map { c to it } }
                .sortedBy { it.second.startMin }
            if (rows.isNotEmpty()) {
                item(key = "d$wd") {
                    Text(
                        if (wd == Calendar.SUNDAY) "Chủ nhật" else "Thứ $wd",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(rows, key = { "r$wd" + it.first.classCode + it.second.startMin }) { (c, s) ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(c.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${s.part} ${vn.nhacnho.hhmm(s.startMin)}–${vn.nhacnho.hhmm(s.endMin)}" +
                                    (if (s.periods.isNotEmpty()) " (${s.periods})" else "") + " · 📍 ${s.room}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                "Tuần: ${weeksText(s.weeks)} · ${c.classCode} – ${c.courseCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        val changes = tkb.parsed.courses.flatMap { c -> c.changes.map { c to it } }
        if (changes.isNotEmpty()) {
            item(key = "chTitle") { Text("Thay đổi", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp)) }
            items(changes, key = { "c" + it.first.classCode + it.second.fromDay }) { (c, ch) ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(c.title, style = MaterialTheme.typography.titleSmall)
                        Text(ch.text, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        val noSlot = tkb.parsed.courses.filter { it.slots.isEmpty() }
        if (noSlot.isNotEmpty()) {
            item(key = "noslot") {
                Text(
                    "Không có lịch: " + noSlot.joinToString(", ") { it.title },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
    if (importing) ImportDialog(tkb, onDismiss = { importing = false }, onSave = { repo.saveTimetable(it); importing = false })
}

/** "2-9, 11-18" từ tập tuần. */
fun weeksText(weeks: Set<Int>): String {
    val sorted = weeks.sorted()
    val parts = ArrayList<String>()
    var i = 0
    while (i < sorted.size) {
        var j = i
        while (j + 1 < sorted.size && sorted[j + 1] == sorted[j] + 1) j++
        parts += if (j - i >= 2) "${sorted[i]}-${sorted[j]}" else (i..j).joinToString(",") { "${sorted[it]}" }
        i = j + 1
    }
    return parts.joinToString(",")
}

@Composable
private fun ImportDialog(cur: TimetableState, onDismiss: () -> Unit, onSave: (TimetableState) -> Unit) {
    var text by remember { mutableStateOf("") }
    var term by remember { mutableStateOf("") }
    var week by remember { mutableStateOf("") }
    val parsed = remember(text) { TimetableParser.parse(text) }
    val today = dayKey(System.currentTimeMillis())
    val weekNum = week.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dán thời khoá biểu") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Trên trang Thời khoá biểu, bôi đen cả bảng (từ \"Học phần\" tới môn cuối), copy rồi dán vào đây. " +
                        "Thời khoá biểu cũ sẽ được thay; điểm danh đã ghi vẫn giữ.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    label = { Text("Nội dung bảng") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 260.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = term, onValueChange = { term = it.take(8) },
                        label = { Text("Kỳ (vd 20262)") }, singleLine = true, modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = week, onValueChange = { week = it.filter(Char::isDigit).take(2) },
                        label = { Text("Tuần này là tuần") }, singleLine = true, modifier = Modifier.weight(1f),
                    )
                }
                if (text.isNotBlank()) {
                    val slots = parsed.courses.sumOf { it.slots.size }
                    Text(
                        "Đọc được ${parsed.courses.size} lớp, $slots lịch học, ${parsed.courses.sumOf { it.changes.size }} thay đổi",
                        color = if (parsed.isEmpty) MaterialTheme.colorScheme.error else GREEN,
                    )
                    parsed.courses.forEach { c ->
                        Text(
                            "• ${c.title}: " + c.slots.joinToString("; ") {
                                "${if (it.weekday == Calendar.SUNDAY) "CN" else "T${it.weekday}"} ${vn.nhacnho.hhmm(it.startMin)} ${it.room}"
                            }.ifEmpty { "không có lịch" },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !parsed.isEmpty && weekNum != null && weekNum >= 1,
                onClick = {
                    onSave(TimetableState(term.ifBlank { cur.term }, week1FromCurrent(today, weekNum!!), text.trim()))
                },
            ) { Text(tr("Lưu", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Huỷ", "Cancel")) } },
    )
}
