package vn.nhacnho.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import vn.nhacnho.tr
import vn.nhacnho.DRL_TEMPLATE
import vn.nhacnho.DrlEvent
import vn.nhacnho.DrlTerm
import vn.nhacnho.ItemManager
import vn.nhacnho.Repo
import vn.nhacnho.drlItemByCode
import java.util.Calendar

/** Tab "Sự kiện ĐRL": hoạt động sắp tham gia, nhắc nhở, tích đã tham gia để cộng điểm. */
@Composable
fun DrlEventsTab(onDelete: (DrlEvent) -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val allTerms by repo.drlTerms.collectAsState()
    val allEvents by repo.drlEvents.collectAsState()
    val terms = allTerms.filter { !it.inTrash }.sortedBy { it.name.padStart(10, '0') }
    var selectedId by rememberSaveable { mutableIntStateOf(-1) }
    val term = terms.firstOrNull { it.id == selectedId } ?: terms.lastOrNull()
    var editing by remember { mutableStateOf<DrlEvent?>(null) }

    val now = System.currentTimeMillis()
    val events = allEvents.filter { !it.inTrash && it.termId == term?.id }
    // Sắp hết hạn nộp minh chứng (trong 3 ngày) – đưa lên đầu, không lặp lại ở nhóm khác
    val urgent = events.filter { it.needsProof(now) && it.endMillis - now <= 3 * 24 * 3600_000L }.sortedBy { it.endMillis }
    val rest = events.filter { e -> urgent.none { it.id == e.id } }
    fun stillOpen(e: DrlEvent) = if (e.hasEnd) e.endMillis >= now else e.timeMillis >= now - 3 * 3600_000L
    val upcoming = rest.filter { !it.attended && stillOpen(it) }.sortedBy { it.timeMillis }
    val attended = rest.filter { it.attended }.sortedByDescending { it.timeMillis }
    val missed = rest.filter { !it.attended && !stillOpen(it) }.sortedByDescending { it.timeMillis }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                terms.forEach { t ->
                    FilterChip(selected = t.id == term?.id, onClick = { selectedId = t.id }, label = { Text(tr("Kỳ ${t.name}", "Term ${t.name}")) })
                }
            }
            if (term == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(tr("Hãy tạo học kỳ ở tab Bảng điểm trước.", "Create a term in the Scorecard tab first."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                val open = (urgent + upcoming).filter { !it.attended }
                val expected = open.sumOf { it.points }
                Text(
                    tr("Kỳ ${term.name}: ${term.total}/100 · sắp tới có thể +$expected điểm từ ${open.size} sự kiện", "Term ${term.name}: ${term.total}/100 · up to +$expected pts from ${open.size} upcoming events"),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                )
                if (urgent.isNotEmpty()) {
                    Text(
                        tr("⚠️ ${urgent.size} sự kiện sắp kết thúc, cần bổ sung minh chứng trước khi hết hạn", "⚠️ ${urgent.size} events ending soon – submit proof before the deadline"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = urgentColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (events.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            tr(
                                "Chưa có sự kiện nào.\nBấm \"＋ Sự kiện\" để thêm hoạt động sắp tham gia,\napp sẽ nhắc trước giờ và tự cộng điểm khi bạn tích đã tham gia.",
                                "No events yet.\nTap \"＋ Event\" to add an activity,\nthe app reminds you and adds points when you tick attended.",
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (urgent.isNotEmpty()) item { GroupTitle(tr("⏳ Sắp hết hạn nộp minh chứng – nộp ngay!", "⏳ Proof deadline soon – submit now!"), urgentColor) }
                        items(urgent, key = { it.id }) { e -> EventCard(e, term, now, onClick = { editing = e }) }
                        if (upcoming.isNotEmpty()) item { GroupTitle(tr("📅 Sắp tới", "📅 Upcoming")) }
                        items(upcoming, key = { it.id }) { e -> EventCard(e, term, now, onClick = { editing = e }) }
                        if (missed.isNotEmpty()) item { GroupTitle(tr("⌛ Đã qua – chưa tích tham gia", "⌛ Past – not ticked attended")) }
                        items(missed, key = { it.id }) { e -> EventCard(e, term, now, onClick = { editing = e }) }
                        if (attended.isNotEmpty()) item { GroupTitle(tr("✅ Đã tham gia", "✅ Attended")) }
                        items(attended, key = { it.id }) { e -> EventCard(e, term, now, onClick = { editing = e }) }
                    }
                }
            }
        }
        if (term != null) {
            ExtendedFloatingActionButton(
                onClick = {
                    val c = Calendar.getInstance().apply {
                        add(Calendar.DAY_OF_YEAR, 1)
                        set(Calendar.HOUR_OF_DAY, 8); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    }
                    editing = DrlEvent(0, term.id, "", "", 0, c.timeInMillis, endMillis = endOfDay(c.timeInMillis))
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(tr("Sự kiện", "Event")) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }

    val t = term
    editing?.let { e ->
        if (t != null) {
            DrlEventDialog(
                initial = e,
                term = t,
                onDismiss = { editing = null },
                onSave = { saved ->
                    ItemManager.saveDrlEvent(ctx, saved)
                    editing = null
                },
                onDelete = { editing = null; onDelete(it) },
            )
        }
    }
}

private val urgentColor = Color(0xFFD32F2F)

/** 23:59 cùng ngày với [ms] – mặc định cho thời gian kết thúc. */
private fun endOfDay(ms: Long): Long = Calendar.getInstance().apply {
    timeInMillis = ms
    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

@Composable
private fun GroupTitle(text: String, color: Color = Color.Unspecified) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = color, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
}

@Composable
private fun EventCard(e: DrlEvent, term: DrlTerm, now: Long, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val crit = drlItemByCode(e.criterion)
    val cur = crit?.let { term.itemScore(it) } ?: 0
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(start = 4.dp, end = 14.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = e.attended, onCheckedChange = { ItemManager.setAttended(ctx, e, it) })
            Column(Modifier.weight(1f)) {
                Text(
                    e.title,
                    style = MaterialTheme.typography.titleSmall,
                    textDecoration = if (e.attended) TextDecoration.LineThrough else null,
                )
                Text("🕒 ${weekdayVi(e.timeMillis)}, ${fmtTime(e.timeMillis)} · ${fmtDate(e.timeMillis).substringAfter(", ")}")
                if (e.location.isNotBlank()) Text("📍 ${e.location}", style = MaterialTheme.typography.bodySmall)
                crit?.let {
                    Text(
                        tr("🏅 Mục ", "🏅 Item ") + "${it.code}: ${it.title} (" + tr("hiện", "now") + " $cur/${it.max})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
                if (!e.attended && e.timeMillis > now) {
                    Text(relative(e.timeMillis, now), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                if (e.hasEnd) {
                    Text(tr("⏳ Kết thúc: ", "⏳ Ends: ") + "${weekdayVi(e.endMillis)}, ${fmtTime(e.endMillis)} · ${fmtDate(e.endMillis).substringAfter(", ")}")
                    val (status, color) = when {
                        e.proofSubmitted -> tr("📎 Đã nộp minh chứng", "📎 Proof submitted") to Color(0xFF2E7D32)
                        e.endMillis <= now -> tr("Đã hết hạn nộp minh chứng", "Proof deadline passed") to MaterialTheme.colorScheme.onSurfaceVariant
                        e.endMillis - now <= 24 * 3600_000L -> tr("Nộp minh chứng gấp · ", "Submit proof now · ") + relative(e.endMillis, now) to urgentColor
                        else -> tr("Nộp minh chứng trước giờ kết thúc · ", "Submit proof before it ends · ") + relative(e.endMillis, now) to MaterialTheme.colorScheme.primary
                    }
                    Text(status, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
                    if (e.proofSubmitted || e.endMillis > now) {
                        FilterChip(
                            selected = e.proofSubmitted,
                            onClick = { ItemManager.setProofSubmitted(ctx, e, !e.proofSubmitted) },
                            label = { Text(tr("Đã nộp minh chứng", "Proof submitted")) },
                        )
                    }
                }
            }
            Text(
                "+${e.points}" + tr("đ", " pts"),
                fontWeight = FontWeight.Bold,
                color = if (e.attended) Color(0xFF2E7D32) else MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrlEventDialog(
    initial: DrlEvent,
    term: DrlTerm,
    onDismiss: () -> Unit,
    onSave: (DrlEvent) -> Unit,
    onDelete: (DrlEvent) -> Unit,
) {
    var title by remember { mutableStateOf(initial.title) }
    var criterion by remember { mutableStateOf(initial.criterion) }
    var points by remember { mutableStateOf(if (initial.points > 0) initial.points.toString() else "") }
    var time by remember { mutableLongStateOf(initial.timeMillis) }
    var location by remember { mutableStateOf(initial.location) }
    var note by remember { mutableStateOf(initial.note) }
    var before by remember { mutableIntStateOf(initial.remindBeforeMin) }
    var end by remember { mutableLongStateOf(initial.endMillis) }
    var proofBefore by remember { mutableIntStateOf(initial.proofRemindBeforeMin) }
    var proofDone by remember { mutableStateOf(initial.proofSubmitted) }
    var picking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val isNew = initial.id == 0
    val crit = drlItemByCode(criterion)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) tr("Thêm sự kiện ĐRL", "Add conduct event") else tr("Sửa sự kiện ĐRL", "Edit conduct event")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it; error = null },
                    label = { Text(tr("Tên hoạt động", "Activity name")) }, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(crit?.let { "🏅 ${it.code} · ${it.title}" } ?: tr("🏅 Chọn tiêu chí sẽ đạt được", "🏅 Pick the criterion it counts for"), maxLines = 3)
                }
                crit?.let {
                    Text(
                        tr("Tối đa ${it.max}đ · hiện đã có ${term.itemScore(it)}đ", "Max ${it.max} pts · currently ${term.itemScore(it)}"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = points,
                    onValueChange = { s -> points = s.filter { it.isDigit() }.take(2); error = null },
                    label = { Text(tr("Số điểm sẽ đạt được", "Points to earn")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(tr("Bắt đầu", "Start"), style = MaterialTheme.typography.labelLarge)
                DateTimeRow(time) { time = it; error = null }
                Text(tr("Kết thúc (hạn nộp minh chứng)", "End (proof deadline)"), style = MaterialTheme.typography.labelLarge)
                if (end == 0L) {
                    OutlinedButton(onClick = { end = endOfDay(time).coerceAtLeast(time + 3600_000L) }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("＋ Thêm thời gian kết thúc", "＋ Add end time"))
                    }
                } else {
                    DateTimeRow(end, onClear = { end = 0L }) { end = it; error = null }
                    Text(
                        tr("Quá giờ kết thúc sẽ không gửi được minh chứng. App sẽ nhắc bạn bổ sung minh chứng trước:", "After the end time you can't submit proof. The app reminds you before:"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(60, 180, 720, 1440, 2880, 4320).forEach { m ->
                            FilterChip(selected = proofBefore == m, onClick = { proofBefore = m }, label = { Text(beforeLabel(m)) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { proofDone = !proofDone }) {
                        Checkbox(checked = proofDone, onCheckedChange = { proofDone = it })
                        Text(tr("Đã nộp minh chứng (tắt nhắc)", "Proof submitted (stop reminders)"))
                    }
                }
                OutlinedTextField(
                    value = location, onValueChange = { location = it },
                    label = { Text(tr("Địa điểm (vd: Hội trường C2)", "Location (e.g. Hall C2)")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Text(tr("Nhắc trước giờ bắt đầu", "Remind before start"), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 30, 60, 120, 1440).forEach { m ->
                        FilterChip(selected = before == m, onClick = { before = m }, label = { Text(beforeLabel(m)) })
                    }
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text(tr("Ghi chú (mang thẻ SV, đăng ký trước…)", "Note (bring student ID, register first…)")) }, modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val pts = points.toIntOrNull() ?: 0
                error = when {
                    title.isBlank() -> tr("Nhập tên hoạt động", "Enter an activity name")
                    crit == null -> tr("Chọn tiêu chí", "Pick a criterion")
                    pts <= 0 -> tr("Nhập số điểm", "Enter points")
                    pts > crit.max -> tr("Tiêu chí này tối đa ${crit.max} điểm", "This criterion allows at most ${crit.max} pts")
                    end != 0L && end <= time -> tr("Thời gian kết thúc phải sau thời gian bắt đầu", "End time must be after the start")
                    else -> null
                }
                if (error == null) {
                    onSave(
                        initial.copy(
                            title = title.trim(), criterion = criterion, points = pts, timeMillis = time,
                            location = location.trim(), note = note.trim(), remindBeforeMin = before,
                            endMillis = end, proofRemindBeforeMin = proofBefore, proofSubmitted = proofDone,
                        ),
                    )
                }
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
                TextButton(onClick = onDismiss) { Text(tr("Huỷ", "Cancel")) }
            }
        },
    )

    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(tr("Chọn tiêu chí", "Pick a criterion")) },
            text = {
                LazyColumn(Modifier.heightIn(max = 460.dp)) {
                    DRL_TEMPLATE.forEach { section ->
                        item(key = section.code) {
                            Text(
                                "${section.code}. ${section.title}",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                            )
                        }
                        section.children.forEach { g ->
                            items(term.itemsIn(g.code), key = { it.code }) { c ->
                                val cur = term.itemScore(c)
                                Column(
                                    Modifier.fillMaxWidth().clickable {
                                        criterion = c.code
                                        if (points.isBlank()) points = (c.max - cur).coerceAtLeast(1).toString()
                                        picking = false
                                    }.padding(vertical = 6.dp),
                                ) {
                                    Text("${c.code} ${c.title}", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "$cur/${c.max}" + tr("đ", " pts") + if (cur >= c.max) tr(" · đã đủ", " · full") else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (cur >= c.max) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text(tr("Đóng", "Close")) } },
        )
    }
}

/** Nút chọn ngày + giờ; [onClear] (nếu có) thêm nút ✕ để bỏ. */
@Composable
private fun DateTimeRow(ms: Long, onClear: (() -> Unit)? = null, onChange: (Long) -> Unit) {
    val ctx = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = {
            val c = Calendar.getInstance().apply { timeInMillis = ms }
            DatePickerDialog(ctx, { _, y, m, d -> c.set(y, m, d); onChange(c.timeInMillis) },
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
        }, modifier = Modifier.weight(1f)) {
            Text("${weekdayVi(ms)}, ${fmtDate(ms).substringAfter(", ")}")
        }
        OutlinedButton(onClick = {
            val c = Calendar.getInstance().apply { timeInMillis = ms }
            TimePickerDialog(ctx, { _, h, mi ->
                c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, mi); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
                onChange(c.timeInMillis)
            }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
        }) { Text(fmtTime(ms)) }
        if (onClear != null) TextButton(onClick = onClear) { Text("✕") }
    }
}
