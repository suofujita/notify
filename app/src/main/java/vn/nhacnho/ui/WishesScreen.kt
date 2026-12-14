package vn.nhacnho.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import vn.nhacnho.R
import vn.nhacnho.Repo
import vn.nhacnho.Wish
import vn.nhacnho.dayKey
import vn.nhacnho.dayToMillis
import vn.nhacnho.tr

private val LOTUS = Color(0xFFE88BA6)
private val LOTUS_BG = Color(0xFFFFF0F4)
private val GOLD = Color(0xFFE0A526)

/** Mục 🪷 Điều ước: ghi các điều ước, tích khi thành hiện thực. */
@Composable
fun WishesScreen() {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val all by repo.wishes.collectAsState()
    var editing by remember { mutableStateOf<Wish?>(null) }
    val open = all.filter { !it.done }.sortedWith(compareBy({ it.targetDay.ifEmpty { "9999" } }, { it.createdAt }))
    val done = all.filter { it.done }.sortedByDescending { it.doneAt }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "banner") {
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = LOTUS_BG, contentColor = Color(0xFF4E342E)),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painterResource(R.drawable.banner_wishes), null,
                            Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop,
                        )
                        Text(
                            tr("Mong mọi điều ước đều thành hiện thực ✨", "May all your wishes come true ✨"),
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 10.dp, start = 12.dp, end = 12.dp),
                        )
                        Text(
                            if (all.isEmpty()) tr("Chưa có điều ước nào", "No wishes yet")
                            else tr("${done.size}/${all.size} điều ước đã thành hiện thực", "${done.size}/${all.size} wishes came true"),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF8D6E63),
                            modifier = Modifier.padding(bottom = 12.dp),
                        )
                    }
                }
            }
            if (all.isEmpty()) {
                item(key = "empty") {
                    Text(
                        tr("Bấm \"＋ Điều ước\" để viết điều ước đầu tiên 🪷", "Tap \"＋ Wish\" to write your first wish 🪷"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            }
            items(open, key = { "o" + it.id }) { w -> WishCard(w, onToggle = { repo.upsertWish(toggle(w)) }) { editing = w } }
            if (done.isNotEmpty()) {
                item(key = "doneTitle") {
                    Text(tr("🌸 Đã thành hiện thực", "🌸 Came true"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                }
                items(done, key = { "d" + it.id }) { w -> WishCard(w, onToggle = { repo.upsertWish(toggle(w)) }) { editing = w } }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { editing = Wish(0, "") },
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text(tr("Điều ước", "Wish")) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }

    editing?.let { w ->
        WishDialog(
            initial = w,
            onDismiss = { editing = null },
            onSave = {
                repo.upsertWish(if (it.id == 0) it.copy(id = repo.newId()) else it)
                editing = null
            },
            onDelete = { repo.deleteWish(w.id); editing = null },
        )
    }
}

private fun toggle(w: Wish) = w.copy(doneAt = if (w.done) 0L else System.currentTimeMillis())

@Composable
private fun WishCard(w: Wish, onToggle: () -> Unit, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (w.done) Color(0xFFFFF8E1) else Color(0xFFFFFBFC),
            contentColor = Color(0xFF4E342E),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = w.done,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(checkedColor = GOLD, uncheckedColor = LOTUS),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    (if (w.done) "🌸 " else "🪷 ") + w.text,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (w.done) TextDecoration.LineThrough else null,
                )
                val sub = listOfNotNull(
                    w.note.takeIf { it.isNotBlank() },
                    w.targetDay.takeIf { it.isNotEmpty() && !w.done }?.let { tr("🎯 Mong đạt trước ", "🎯 Hoping by ") + fmtDate(dayToMillis(it)) },
                    w.doneAt.takeIf { it > 0 }?.let { tr("✨ Thành hiện thực ", "✨ Came true ") + fmtDate(it) },
                )
                sub.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = Color(0xFF8D6E63)) }
            }
        }
    }
}

@Composable
private fun WishDialog(initial: Wish, onDismiss: () -> Unit, onSave: (Wish) -> Unit, onDelete: () -> Unit) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf(initial.text) }
    var note by remember { mutableStateOf(initial.note) }
    var target by remember { mutableStateOf(initial.targetDay) }
    var error by remember { mutableStateOf<String?>(null) }
    val isNew = initial.id == 0
    PaperDialog(
        style = PaperStyle.STICKY,
        emoji = "🪷",
        title = if (isNew) tr("Điều ước mới", "New wish") else tr("Sửa điều ước", "Edit wish"),
        onDismissRequest = onDismiss,
        content = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = PaperGap) {
                OutlinedTextField(
                    colors = paperFieldColors(PaperStyle.STICKY),
                    value = text, onValueChange = { text = it; error = null },
                    label = { Text(tr("Mình ước…", "I wish…")) },
                    minLines = 2, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    colors = paperFieldColors(PaperStyle.STICKY),
                    value = note, onValueChange = { note = it },
                    label = { Text(tr("Ghi chú / kế hoạch (tuỳ chọn)", "Note / plan (optional)")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = {
                            val base = if (target.isEmpty()) System.currentTimeMillis() else dayToMillis(target)
                            pickDate(ctx, base) { target = dayKey(it) }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (target.isEmpty()) tr("🎯 Đặt ngày mong đạt", "🎯 Set a target date") else "🎯 " + fmtDate(dayToMillis(target)))
                    }
                    if (target.isNotEmpty()) TextButton(onClick = { target = "" }) { Text("✕") }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (text.isBlank()) {
                    error = tr("Viết điều ước đã nhé", "Write your wish first")
                    return@TextButton
                }
                onSave(initial.copy(text = text.trim(), note = note.trim(), targetDay = target))
            }) { Text(tr("Lưu", "Save")) }
        },
        dismissButton = {
            Row {
                if (!isNew) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text(tr("Xoá", "Delete")) }
                }
                TextButton(onClick = onDismiss) { Text(tr("Huỷ", "Cancel")) }
            }
        },
    )
}
