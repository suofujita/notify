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
    val upcoming = events.filter { !it.attended && it.timeMillis >= now - 3 * 3600_000L }.sortedBy { it.timeMillis }
    val attended = events.filter { it.attended }.sortedByDescending { it.timeMillis }
    val missed = events.filter { !it.attended && it.timeMillis < now - 3 * 3600_000L }.sortedByDescending { it.timeMillis }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                terms.forEach { t ->
                    FilterChip(selected = t.id == term?.id, onClick = { selectedId = t.id }, label = { Text("Kỳ ${t.name}") })
                }
            }
            if (term == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Hãy tạo học kỳ ở tab Bảng điểm trước.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                val expected = upcoming.sumOf { it.points }
                Text(
                    "Kỳ ${term.name}: ${term.total}/100 · sắp tới có thể +$expected điểm từ ${upcoming.size} sự kiện",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                if (events.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "Chưa có sự kiện nào.\nBấm \"＋ Sự kiện\" để thêm hoạt động sắp tham gia,\napp sẽ nhắc trước giờ và tự cộng điểm khi bạn tích đã tham gia.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (upcoming.isNotEmpty()) item { GroupTitle("📅 Sắp tới") }
                        items(upcoming, key = { it.id }) { e -> EventCard(e, term, now, onClick = { editing = e }) }
                        if (missed.isNotEmpty()) item { GroupTitle("⌛ Đã qua – chưa tích tham gia") }
                        items(missed, key = { it.id }) { e -> EventCard(e, term, now, onClick = { editing = e }) }
                        if (attended.isNotEmpty()) item { GroupTitle("✅ Đã tham gia") }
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
                    editing = DrlEvent(0, term.id, "", "", 0, c.timeInMillis)
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Sự kiện") },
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

@Composable
private fun GroupTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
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
                        "🏅 Mục ${it.code}: ${it.title} (hiện $cur/${it.max})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
                if (!e.attended && e.timeMillis > now) {
                    Text(relative(e.timeMillis, now), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(
                "+${e.points}đ",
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
    val ctx = LocalContext.current
    var title by remember { mutableStateOf(initial.title) }
    var criterion by remember { mutableStateOf(initial.criterion) }
    var points by remember { mutableStateOf(if (initial.points > 0) initial.points.toString() else "") }
    var time by remember { mutableLongStateOf(initial.timeMillis) }
    var location by remember { mutableStateOf(initial.location) }
    var note by remember { mutableStateOf(initial.note) }
    var before by remember { mutableIntStateOf(initial.remindBeforeMin) }
    var picking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val isNew = initial.id == 0
    val crit = drlItemByCode(criterion)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Thêm sự kiện ĐRL" else "Sửa sự kiện ĐRL") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it; error = null },
                    label = { Text("Tên hoạt động") }, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(crit?.let { "🏅 ${it.code} · ${it.title}" } ?: "🏅 Chọn tiêu chí sẽ đạt được", maxLines = 3)
                }
                crit?.let {
                    Text(
                        "Tối đa ${it.max}đ · hiện đã có ${term.itemScore(it)}đ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = points,
                    onValueChange = { s -> points = s.filter { it.isDigit() }.take(2); error = null },
                    label = { Text("Số điểm sẽ đạt được") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val c = Calendar.getInstance().apply { timeInMillis = time }
                        DatePickerDialog(ctx, { _, y, m, d -> c.set(y, m, d); time = c.timeInMillis },
                            c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                    }, modifier = Modifier.weight(1f)) {
                        Text("${weekdayVi(time)}, ${fmtDate(time).substringAfter(", ")}")
                    }
                    OutlinedButton(onClick = {
                        val c = Calendar.getInstance().apply { timeInMillis = time }
                        TimePickerDialog(ctx, { _, h, mi ->
                            c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, mi); c.set(Calendar.SECOND, 0)
                            time = c.timeInMillis
                        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
                    }) { Text(fmtTime(time)) }
                }
                OutlinedTextField(
                    value = location, onValueChange = { location = it },
                    label = { Text("Địa điểm (vd: Hội trường C2)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Text("Nhắc trước", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 30, 60, 120, 1440).forEach { m ->
                        FilterChip(selected = before == m, onClick = { before = m }, label = { Text(beforeLabel(m)) })
                    }
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("Ghi chú (mang thẻ SV, đăng ký trước…)") }, modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val pts = points.toIntOrNull() ?: 0
                error = when {
                    title.isBlank() -> "Nhập tên hoạt động"
                    crit == null -> "Chọn tiêu chí"
                    pts <= 0 -> "Nhập số điểm"
                    pts > crit.max -> "Tiêu chí này tối đa ${crit.max} điểm"
                    else -> null
                }
                if (error == null) {
                    onSave(
                        initial.copy(
                            title = title.trim(), criterion = criterion, points = pts, timeMillis = time,
                            location = location.trim(), note = note.trim(), remindBeforeMin = before,
                        ),
                    )
                }
            }) { Text("Lưu") }
        },
        dismissButton = {
            Row {
                if (!isNew) {
                    TextButton(
                        onClick = { onDelete(initial) },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text("Xoá") }
                }
                TextButton(onClick = onDismiss) { Text("Huỷ") }
            }
        },
    )

    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Chọn tiêu chí") },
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
                                        "$cur/${c.max}đ" + if (cur >= c.max) " · đã đủ" else "",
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
            confirmButton = { TextButton(onClick = { picking = false }) { Text("Đóng") } },
        )
    }
}
