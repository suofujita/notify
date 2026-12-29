package vn.nhacnho.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.nhacnho.tr
import vn.nhacnho.DrlEvent
import vn.nhacnho.Item
import vn.nhacnho.ItemType
import vn.nhacnho.Repo
import vn.nhacnho.dayKey
import vn.nhacnho.dayToMillis
import vn.nhacnho.vnd
import java.util.Calendar

/** Loại mục hiện trên lịch, kèm màu chấm. */
private enum class CalKind(val color: Color) {
    EXAM(Color(0xFFC62828)),
    CLASS(Color(0xFF00897B)),
    REMINDER(Color(0xFF1E88E5)),
    EVENT(Color(0xFF8E24AA)),
    DRL(Color(0xFFF4511E)),
    ALARM(Color(0xFF757575)),
    NOTE(Color(0xFF43A047)),
    EXPENSE(Color(0xFFFFB300)),
}

/** Một dòng trong danh sách của ngày đang chọn. */
private class CalEntry(
    val kind: CalKind,
    val minuteOfDay: Int?, // null = cả ngày (ghi chú, chi tiêu)
    val icon: String,
    val title: String,
    val sub: String,
    val done: Boolean,
    val onClick: () -> Unit,
)

/**
 * Lịch tháng: chấm màu cho ngày có nhắc nhở / sự kiện / sự kiện ĐRL / ghi chú / chi tiêu.
 * Chạm một ngày để xem mọi thứ trong ngày đó; chạm một dòng để mở mục tương ứng.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    day: String,
    onDayChange: (String) -> Unit,
    onOpenItem: (Item) -> Unit,
    onOpen: (Section) -> Unit,
) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val allItems by repo.items.collectAsState()
    val allDrlEvents by repo.drlEvents.collectAsState()
    val allNotes by repo.notes.collectAsState()
    val allExpenses by repo.expenses.collectAsState()
    val tkb by repo.timetable.collectAsState()
    val att by repo.attendance.collectAsState()
    var openSession by remember { mutableStateOf<vn.nhacnho.ClassSession?>(null) }
    val classDays = remember(tkb) { tkb.parsed.allSessions(tkb.week1).map { it.day }.toSet() }
    val examState by repo.exams.collectAsState()
    val exams = remember(tkb, examState) { examState.entries(tkb.parsed) }
    val now = System.currentTimeMillis()
    val today = dayKey(now)

    // Mục Sự kiện tạo kèm sự kiện ĐRL thì chỉ hiện một lần (dưới dạng sự kiện ĐRL).
    val drlEvents = allDrlEvents.filter { !it.inTrash }
    val linkedIds = drlEvents.map { it.itemId }.filter { it > 0 }.toSet()
    val items = allItems.filter { !it.inTrash && it.id !in linkedIds }
    val notes = allNotes.filter { !it.inTrash }
    val expenses = allExpenses.filter { !it.inTrash }

    // Đánh dấu chấm theo ngày (báo thức lặp lại không chấm để lịch khỏi rối).
    val marks: Map<String, Set<CalKind>> = remember(items, drlEvents, notes, expenses, classDays, exams, now / 60_000L) {
        val m = HashMap<String, MutableSet<CalKind>>()
        fun mark(d: String, k: CalKind) { m.getOrPut(d) { mutableSetOf() }.add(k) }
        for (x in items) {
            when (x.type) {
                ItemType.REMINDER -> mark(dayKey(x.timeMillis), CalKind.REMINDER)
                ItemType.EVENT -> mark(dayKey(x.timeMillis), CalKind.EVENT)
                ItemType.ALARM -> oneShotAlarmTime(x, now)?.let { t -> mark(dayKey(t), CalKind.ALARM) }
            }
        }
        drlEvents.forEach { mark(dayKey(it.timeMillis), CalKind.DRL) }
        classDays.forEach { mark(it, CalKind.CLASS) }
        exams.forEach { mark(it.day, CalKind.EXAM) }
        notes.forEach { mark(it.day, CalKind.NOTE) }
        expenses.forEach { mark(it.day, CalKind.EXPENSE) }
        m
    }

    val dayMs = dayToMillis(day)
    val dayCal = Calendar.getInstance().apply { timeInMillis = dayMs }
    val weekday = dayCal.get(Calendar.DAY_OF_WEEK)

    // Danh sách của ngày đang chọn
    val entries = buildList {
        for (item in items) {
            when (item.type) {
                ItemType.REMINDER -> if (dayKey(item.timeMillis) == day) add(
                    CalEntry(
                        CalKind.REMINDER, minuteOf(item.timeMillis), "🔔", item.title.ifBlank { tr("Nhắc nhở", "Reminder") },
                        listOfNotNull(fmtTime(item.timeMillis), item.note.takeIf { it.isNotBlank() }).joinToString(" · "),
                        done = !item.enabled || item.timeMillis <= now,
                    ) { onOpenItem(item) },
                )
                ItemType.EVENT -> if (dayKey(item.timeMillis) == day) add(
                    CalEntry(
                        CalKind.EVENT, minuteOf(item.timeMillis), "📅", item.title.ifBlank { tr("Sự kiện", "Event") },
                        listOfNotNull(fmtTime(item.timeMillis), item.location.takeIf { it.isNotBlank() }?.let { "📍 $it" })
                            .joinToString(" · "),
                        done = item.timeMillis < now,
                    ) { onOpenItem(item) },
                )
                ItemType.ALARM -> {
                    val show = if (item.repeatDays.isEmpty()) {
                        oneShotAlarmTime(item, now)?.let { dayKey(it) == day } ?: false
                    } else {
                        weekday in item.repeatDays && day >= today
                    }
                    if (show) add(
                        CalEntry(
                            CalKind.ALARM, item.hour * 60 + item.minute, "⏰", item.title.ifBlank { tr("Báo thức", "Alarm") },
                            "%02d:%02d · %s".format(item.hour, item.minute, vn.nhacnho.repeatText(item.repeatDays)),
                            done = !item.enabled,
                        ) { onOpenItem(item) },
                    )
                }
            }
        }
        drlEvents.filter { dayKey(it.timeMillis) == day }.forEach { e ->
            add(
                CalEntry(
                    CalKind.DRL, minuteOf(e.timeMillis), "🏅", e.title.ifBlank { tr("Sự kiện ĐRL", "Conduct event") },
                    drlSub(e), done = e.attended || e.timeMillis < now,
                ) { onOpen(Section.DRL) },
            )
        }
        tkb.parsed.sessionsOn(day, tkb.week1).forEach { cs ->
            add(
                CalEntry(
                    CalKind.CLASS, cs.startMin.coerceAtLeast(0), "📚", cs.course.title,
                    listOf(
                        cs.timeText,
                        cs.room.takeIf { it.isNotEmpty() }?.let { "📍 $it" },
                        tr("Tuần ${cs.week}", "Week ${cs.week}"),
                        cs.changeNote.takeIf { it.isNotEmpty() }?.let { "🔁 $it" },
                        attendText(att[cs.key]).takeIf { it.isNotEmpty() },
                    ).filterNotNull().joinToString(" · "),
                    done = day < today || (day == today && cs.endMin in 0..minuteOf(now)),
                ) { openSession = cs },
            )
        }
        exams.filter { it.day == day }.forEach { e ->
            add(
                CalEntry(
                    CalKind.EXAM, e.startMin.coerceAtLeast(0), "📝", "Thi: ${e.name}",
                    listOf(e.timeText, "📍 ${e.rooms}", examCountdown(e, now)).joinToString(" · "),
                    done = e.startMillis + 3 * 3600_000L < now,
                ) { onOpen(Section.CLASSES) },
            )
        }
        tkb.parsed.movedAwayOn(day).forEach { (c, ch) ->
            add(
                CalEntry(
                    CalKind.CLASS, null, "🚫", c.title,
                    ch.toDay?.let { tr("Buổi này chuyển sang ${vn.nhacnho.dayShort(it)}", "Moved to ${vn.nhacnho.dayShort(it)}") } ?: tr("Buổi này nghỉ", "Cancelled"),
                    done = true,
                ) { },
            )
        }
        val dayNotes = notes.filter { it.day == day }
        if (dayNotes.isNotEmpty()) add(
            CalEntry(
                CalKind.NOTE, null, "📒",
                if (dayNotes.size == 1) tr("1 ghi chú", "1 note") else tr("${dayNotes.size} ghi chú", "${dayNotes.size} notes"),
                dayNotes.first().let { n -> n.text.lineSequence().firstOrNull().orEmpty().ifEmpty { if (n.ink.isNotEmpty()) tr("✍️ Viết tay", "✍️ Handwritten") else "" } }, done = false,
            ) { onOpen(Section.NOTES) },
        )
        val dayExp = expenses.filter { it.day == day }
        if (dayExp.isNotEmpty()) add(
            CalEntry(
                CalKind.EXPENSE, null, "💸", tr("Chi tiêu: ", "Spent: ") + vnd(dayExp.sumOf { it.amount }),
                dayExp.map { vn.nhacnho.categoryLabel(it.category) }.distinct().joinToString(", "), done = false,
            ) { onOpen(Section.EXPENSES) },
        )
    }.sortedWith(compareBy<CalEntry> { it.minuteOfDay ?: Int.MAX_VALUE }.thenBy { it.kind.ordinal })

    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "month") {
            MonthGrid(day = day, today = today, marks = marks, onDayChange = onDayChange)
        }
        item(key = "legend") { Legend() }
        item(key = "dayTitle") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Text(
                    "${weekdayVi(dayMs)}, ${"%02d/%02d/%d".format(
                        dayCal.get(Calendar.DAY_OF_MONTH), dayCal.get(Calendar.MONTH) + 1, dayCal.get(Calendar.YEAR),
                    )}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (day == today) {
                    Text(tr("Hôm nay", "Today"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (entries.isEmpty()) {
            item(key = "empty") {
                Text(
                    tr("Ngày này chưa có gì. Bấm + để thêm sự kiện.", "Nothing on this day. Tap + to add an event."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        } else {
            items(entries) { EntryCard(it) }
        }
    }
    openSession?.let { SessionDialog(it, onDismiss = { openSession = null }) }
}

@Composable
private fun MonthGrid(day: String, today: String, marks: Map<String, Set<CalKind>>, onDayChange: (String) -> Unit) {
    val sel = Calendar.getInstance().apply { timeInMillis = dayToMillis(day) }
    val year = sel.get(Calendar.YEAR)
    val month = sel.get(Calendar.MONTH)

    /** Sang tháng khác, giữ ngày trong tháng nếu được (31/1 → 28/2). */
    fun shiftMonth(n: Int) {
        val c = Calendar.getInstance().apply {
            clear()
            set(year, month, 1)
            add(Calendar.MONTH, n)
        }
        val d = sel.get(Calendar.DAY_OF_MONTH).coerceAtMost(c.getActualMaximum(Calendar.DAY_OF_MONTH))
        c.set(Calendar.DAY_OF_MONTH, d)
        onDayChange(dayKey(c.timeInMillis))
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { shiftMonth(-1) }) { Text("◀") }
                Text(
                    tr("Tháng ${month + 1}/$year", java.time.Month.of(month + 1).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + " $year"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                TextButton(onClick = { shiftMonth(1) }) { Text("▶") }
            }
            if (day != today) {
                Text(
                    tr("Về hôm nay", "Back to today"),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.CenterHorizontally).clickable { onDayChange(today) }.padding(4.dp),
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                weekdayHeaders().forEachIndexed { i, it ->
                    Text(
                        it,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (i == 6) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            // Bắt đầu từ thứ 2 của tuần chứa ngày 1
            val first = Calendar.getInstance().apply { clear(); set(year, month, 1) }
            val lead = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7 // T2 = 0 … CN = 6
            val daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH)
            val rows = (lead + daysInMonth + 6) / 7
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val dom = r * 7 + c - lead + 1
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp)) {
                            if (dom in 1..daysInMonth) {
                                val key = "%04d-%02d-%02d".format(year, month + 1, dom)
                                DayCell(
                                    dom = dom,
                                    selected = key == day,
                                    isToday = key == today,
                                    sunday = c == 6,
                                    kinds = marks[key].orEmpty(),
                                    onClick = { onDayChange(key) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(dom: Int, selected: Boolean, isToday: Boolean, sunday: Boolean, kinds: Set<CalKind>, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var mod = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))
    mod = when {
        selected -> mod.background(cs.primary)
        isToday -> mod.border(1.5.dp, cs.primary, RoundedCornerShape(10.dp))
        else -> mod
    }
    Column(
        mod.clickable(onClick = onClick).padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "$dom",
            fontSize = 15.sp,
            fontWeight = if (isToday || selected) FontWeight.Bold else FontWeight.Normal,
            color = when {
                selected -> cs.onPrimary
                sunday -> cs.error
                else -> cs.onSurface
            },
        )
        Spacer(Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            CalKind.entries.filter { it in kinds }.take(4).forEach { k ->
                Box(
                    Modifier.size(5.dp).clip(CircleShape)
                        .background(if (selected) cs.onPrimary else k.color),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    val labels = listOf(
        CalKind.EXAM to tr("Thi", "Exam"), CalKind.CLASS to tr("Học", "Class"), CalKind.REMINDER to tr("Nhắc nhở", "Reminder"),
        CalKind.EVENT to tr("Sự kiện", "Event"), CalKind.DRL to tr("ĐRL", "Conduct"),
        CalKind.NOTE to tr("Ghi chú", "Note"), CalKind.EXPENSE to tr("Chi tiêu", "Expense"),
    )
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        labels.forEach { (k, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(k.color))
                Spacer(Modifier.width(3.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryCard(e: CalEntry) {
    Card(onClick = e.onClick, modifier = Modifier.fillMaxWidth().alpha(if (e.done) 0.55f else 1f)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(36.dp).clip(RoundedCornerShape(2.dp)).background(e.kind.color))
            Spacer(Modifier.width(10.dp))
            Text(e.icon, fontSize = 22.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(e.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (e.sub.isNotBlank()) {
                    Text(
                        e.sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                e.minuteOfDay?.let { "%02d:%02d".format(it / 60, it % 60) } ?: tr("Cả ngày", "All day"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private fun minuteOf(ms: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
}

/** Báo thức một lần (không lặp) đang bật → lần kêu sắp tới; còn lại null. */
private fun oneShotAlarmTime(item: Item, now: Long): Long? =
    if (item.type == ItemType.ALARM && item.repeatDays.isEmpty() && item.enabled)
        vn.nhacnho.AlarmScheduler.nextAlarmTime(item.hour, item.minute, item.repeatDays, now)
    else null

private fun drlSub(e: DrlEvent): String = listOfNotNull(
    fmtTime(e.timeMillis),
    e.location.takeIf { it.isNotBlank() }?.let { "📍 $it" },
    tr("+${e.points} điểm", "+${e.points} pts") + (if (e.criterion.isNotBlank()) tr(" (mục ${e.criterion})", " (item ${e.criterion})") else ""),
    if (e.attended) tr("✓ Đã tham gia", "✓ Attended") else null,
).joinToString(" · ")
