package vn.nhacnho.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.nhacnho.tr
import vn.nhacnho.DRL_TEMPLATE
import vn.nhacnho.DrlItem
import vn.nhacnho.DrlEvent
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import vn.nhacnho.DrlNode
import vn.nhacnho.DrlProof
import vn.nhacnho.DrlTerm
import vn.nhacnho.Media
import vn.nhacnho.Repo
import vn.nhacnho.drlRank

private val ROMAN = listOf("I", "II", "III", "IV", "V")

private fun rankColor(total: Int): Color = when {
    total >= 90 -> Color(0xFF2E7D32)
    total >= 80 -> Color(0xFF558B2F)
    total >= 65 -> Color(0xFF1565C0)
    total >= 50 -> Color(0xFFEF6C00)
    else -> Color(0xFFC62828)
}

/** Sắp xếp "2025.2" < "2026.1" < "2026.2". */
private fun termKey(name: String) = name.trim().padStart(10, '0')

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrlScreen(onDelete: (DrlTerm) -> Unit, onDeleteEvent: (DrlEvent) -> Unit) {
    var sub by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            listOf(tr("📋 Bảng điểm", "📋 Scorecard"), tr("📅 Sự kiện ĐRL", "📅 Events")).forEachIndexed { i, label ->
                SegmentedButton(
                    selected = sub == i,
                    onClick = { sub = i },
                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                ) { Text(label) }
            }
        }
        if (sub == 0) DrlBoard(onDelete) else DrlEventsTab(onDeleteEvent)
    }
}

@Composable
private fun DrlBoard(onDelete: (DrlTerm) -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val all by repo.drlTerms.collectAsState()
    val events by repo.drlEvents.collectAsState()
    val terms = all.filter { !it.inTrash }.sortedBy { termKey(it.name) }
    var selectedId by rememberSaveable { mutableIntStateOf(-1) }
    val term = terms.firstOrNull { it.id == selectedId } ?: terms.lastOrNull()

    var editingLeaf by remember { mutableStateOf<DrlItem?>(null) }
    var termDialog by remember { mutableStateOf<DrlTerm?>(null) } // thêm / sửa kỳ

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // ---- Chọn học kỳ ----
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            terms.forEach { t ->
                FilterChip(
                    selected = t.id == term?.id,
                    onClick = { selectedId = t.id },
                    label = { Text("${t.name} · ${t.total}" + tr("đ", " pts")) },
                )
            }
            AssistChip(onClick = { termDialog = DrlTerm(0, suggestNextTerm(terms)) }, label = { Text(tr("＋ Kỳ mới", "＋ New term")) })
        }

        if (term == null) {
            Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                Text(tr("Chưa có học kỳ nào. Bấm \"＋ Kỳ mới\".", "No terms yet. Tap \"＋ New term\"."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {

        val total = term.total
        val rank = drlRank(total)
        val achieved = term.criteria.count { term.itemScore(it) > 0 }

        // ---- Tổng quan ----
        Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { total / 100f },
                        modifier = Modifier.size(96.dp),
                        strokeWidth = 9.dp,
                        color = rankColor(total),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$total", fontSize = 30.sp, fontWeight = FontWeight.Bold)
                        Text("/100", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(tr("Kỳ ${term.name}", "Term ${term.name}"), style = MaterialTheme.typography.titleMedium)
                    Surface(shape = RoundedCornerShape(8.dp), color = rankColor(total).copy(alpha = 0.15f)) {
                        Text(
                            tr("Xếp loại: ", "Rank: ") + rank,
                            color = rankColor(total),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Text(tr("✓ Đã đạt $achieved/${term.criteria.size} tiêu chí", "✓ Met $achieved/${term.criteria.size} criteria"), style = MaterialTheme.typography.bodySmall)
                    val gap = term.target - total
                    Text(
                        if (gap > 0) tr("🎯 Mục tiêu ${term.target} (${drlRank(term.target)}) · còn thiếu $gap điểm", "🎯 Goal ${term.target} (${drlRank(term.target)}) · $gap points short")
                        else tr("🎯 Đã đạt mục tiêu ${term.target} 🎉", "🎯 Goal ${term.target} reached 🎉"),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row {
                        TextButton(onClick = { termDialog = term }) { Text(tr("Sửa kỳ / mục tiêu", "Edit term / goal")) }
                        TextButton(
                            onClick = { onDelete(term) },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) { Text(tr("Xoá kỳ", "Delete term")) }
                    }
                }
            }
        }
        Text(
            tr("Chạm vào tiêu chí để sửa điểm hoặc minh chứng. Mục ✅ xanh là đã đạt.", "Tap a criterion to edit its score or proof. Green ✅ means met."),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        // ---- 5 phần: luôn hiện đủ mọi tiêu chí ----
        DRL_TEMPLATE.forEachIndexed { i, section ->
            val sScore = term.sectionScore(section)
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${ROMAN[i]}. ${section.title}",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("$sScore/${section.max}", fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(
                        progress = { sScore.toFloat() / section.max },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
                section.children.forEach { group ->
                    val gScore = term.groupScore(group)
                    val full = gScore >= group.max
                    HorizontalDivider()
                    Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${group.code} ${group.title}",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "$gScore/${group.max}" + if (full) " ✓" else "",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (full) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (full) {
                            Text(
                                tr("Nhóm đã đủ điểm tối đa", "Group is at its maximum"),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF2E7D32),
                            )
                        } else if (gScore > 0) {
                            Text(
                                tr("Còn kiếm được tối đa ${group.max - gScore} điểm ở nhóm này", "Up to ${group.max - gScore} more points available here"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    term.itemsIn(group.code).forEach { item ->
                        val upcoming = events.filter {
                            !it.inTrash && !it.attended && it.termId == term.id && it.criterion == item.code &&
                                it.timeMillis > System.currentTimeMillis() - 86_400_000L
                        }.minByOrNull { it.timeMillis }
                        LeafRow(item, term.itemScore(item), term.proofs[item.code], upcoming) { editingLeaf = item }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }

        // ---- Qua các kỳ ----
        if (terms.size >= 2) {
            Text(
                tr("Điểm qua các kỳ", "Score by term"),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp),
            )
            BarChart(
                values = terms.map { it.total.toLong() },
                labels = terms.map { it.name },
                highlight = terms.indexOfFirst { it.id == term.id },
                onBarClick = { selectedId = terms[it].id },
                modifier = Modifier.fillMaxWidth().height(170.dp).padding(horizontal = 12.dp),
            )
        }
        Spacer(Modifier.height(32.dp))
        } // else
    }

    // ---- Chấm điểm / minh chứng một tiêu chí ----
    val t = term
    editingLeaf?.let { leaf ->
        if (t != null) {
            LeafDialog(
                leaf = leaf,
                score = t.scores[leaf.code] ?: 0,
                proof = t.proofs[leaf.code] ?: DrlProof(),
                onDismiss = { editingLeaf = null },
                onSave = { newScore, newProof ->
                    val scores = t.scores.toMutableMap().apply {
                        val v = newScore.coerceIn(0, leaf.max)
                        if (v > 0) put(leaf.code, v) else remove(leaf.code)
                    }
                    val proofs = t.proofs.toMutableMap().apply { if (newProof.isEmpty) remove(leaf.code) else put(leaf.code, newProof) }
                    repo.upsertDrl(t.copy(scores = scores, proofs = proofs))
                    editingLeaf = null
                },
            )
        }
    }

    // ---- Thêm / sửa kỳ ----
    termDialog?.let { td ->
        var name by remember(td.id) { mutableStateOf(td.name) }
        var target by remember(td.id) { mutableStateOf(td.target.toString()) }
        AlertDialog(
            onDismissRequest = { termDialog = null },
            title = { Text(if (td.id == 0) tr("Thêm học kỳ", "Add term") else tr("Sửa học kỳ", "Edit term")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it }, singleLine = true,
                        label = { Text(tr("Tên kỳ (vd 2026.2)", "Term name (e.g. 2026.2)")) }, modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = target,
                        onValueChange = { s -> target = s.filter { it.isDigit() }.take(3) },
                        singleLine = true,
                        label = { Text(tr("Mục tiêu điểm", "Score goal")) },
                        supportingText = { target.toIntOrNull()?.let { Text(tr("Xếp loại ", "Rank ") + drlRank(it)) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(65, 80, 90).forEach { v ->
                            AssistChip(onClick = { target = "$v" }, label = { Text("$v · ${drlRank(v)}") })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val tg = (target.toIntOrNull() ?: 80).coerceIn(0, 100)
                    if (td.id == 0) {
                        val created = DrlTerm(repo.newId(), name.trim(), target = tg)
                        repo.upsertDrl(created)
                        selectedId = created.id
                    } else {
                        repo.upsertDrl(td.copy(name = name.trim(), target = tg))
                    }
                    termDialog = null
                }) { Text(tr("Lưu", "Save")) }
            },
            dismissButton = { TextButton(onClick = { termDialog = null }) { Text(tr("Huỷ", "Cancel")) } },
        )
    }
}

/** "2026.1" → "2026.2", "2026.2" → "2027.1". */
private fun suggestNextTerm(terms: List<DrlTerm>): String {
    val last = terms.lastOrNull()?.name ?: return "2026.1"
    val y = last.substringBefore('.').toIntOrNull() ?: return ""
    val k = last.substringAfter('.', "").toIntOrNull() ?: return ""
    return if (k >= 2) "${y + 1}.1" else "$y.${k + 1}"
}

@Composable
private fun LeafRow(leaf: DrlItem, value: Int, proof: DrlProof?, upcoming: DrlEvent?, onClick: () -> Unit) {
    val done = value > 0
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (done) "✅" else "⬜",
            modifier = Modifier.padding(end = 10.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                leaf.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (done) FontWeight.SemiBold else FontWeight.Normal,
                color = if (done) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurface,
            )
            if (proof != null && !proof.isEmpty) {
                Text(
                    buildString {
                        append("📎 ")
                        append(proof.text.ifBlank { tr("Minh chứng", "Proof") })
                        if (proof.images.isNotEmpty()) append(" · 🖼${proof.images.size}")
                        if (proof.docs.isNotEmpty()) append(" · 📄${proof.docs.size}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            upcoming?.let {
                Text(
                    tr("📅 Sắp tới: ", "📅 Next: ") + "${it.title} · ${weekdayVi(it.timeMillis)} ${fmtTime(it.timeMillis)} · +${it.points}" + tr("đ", " pts"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (done) Color(0xFF2E7D32).copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Text(
                "$value/${leaf.max}",
                fontWeight = if (done) FontWeight.Bold else FontWeight.Normal,
                color = if (done) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun LeafDialog(
    leaf: DrlItem,
    score: Int,
    proof: DrlProof,
    onDismiss: () -> Unit,
    onSave: (Int, DrlProof) -> Unit,
) {
    var value by remember { mutableIntStateOf(score) }
    var text by remember { mutableStateOf(proof.text) }
    var images by remember { mutableStateOf(proof.images) }
    var docs by remember { mutableStateOf(proof.docs) }
    var newFiles by remember { mutableStateOf(setOf<String>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val oldPaths = proof.images + proof.docs.map { it.path }
    val hasProof = text.isNotBlank() || images.isNotEmpty() || docs.isNotEmpty()

    val cancel = {
        Media.delete(newFiles)
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = cancel,
        title = { Text(tr("Mục ${leaf.code} · tối đa ${leaf.max} điểm", "Item ${leaf.code} · max ${leaf.max} pts"), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(leaf.title)
                Text(tr("Điểm đạt được", "Points earned"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { if (value > 0) value-- }) { Text("−") }
                    Text("$value", fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(48.dp))
                    OutlinedButton(onClick = { if (value < leaf.max) value++ }) { Text("+") }
                    FilledTonalButton(onClick = { value = leaf.max }) { Text(tr("Tối đa", "Max")) }
                }
                TextButton(onClick = { value = 0 }) { Text(tr("Đặt về 0 (chưa đạt)", "Reset to 0 (not met)")) }
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Minh chứng hoạt động", "Activity proof"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    if (hasProof) {
                        TextButton(
                            onClick = { confirmClear = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) { Text(tr("🗑 Xoá minh chứng", "🗑 Delete proof")) }
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(tr("Tên hoạt động / ghi chú", "Activity / note")) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    tr("Ảnh / file minh chứng (bấm ✕ trên từng ảnh, file để bỏ riêng)", "Proof images / files (tap ✕ to remove one)"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AttachmentsEditor(
                    images = images,
                    onImagesChange = { images = it },
                    docs = docs,
                    onDocsChange = { docs = it },
                    onNewFiles = { newFiles = newFiles + it },
                    onError = { error = it },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val p = DrlProof(text.trim(), images, docs)
                val keep = (p.images + p.docs.map { it.path }).toSet()
                Media.delete((oldPaths + newFiles) - keep)
                onSave(value, p)
            }) { Text(tr("Lưu", "Save")) }
        },
        dismissButton = { TextButton(onClick = cancel) { Text(tr("Huỷ", "Cancel")) } },
    )

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(tr("Xoá minh chứng?", "Delete proof?")) },
            text = { Text(tr("Xoá mô tả, ảnh và file minh chứng của mục này. Điểm vẫn giữ nguyên.", "Deletes this item's description, images and files. The score stays.")) },
            confirmButton = {
                TextButton(onClick = {
                    // Chỉ xoá trên màn hình; bấm tr("Lưu", "Save") mới xoá hẳn file, bấm tr("Huỷ", "Cancel") thì giữ lại như cũ
                    text = ""
                    images = emptyList()
                    docs = emptyList()
                    confirmClear = false
                }) { Text(tr("Xoá", "Delete")) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(tr("Huỷ", "Cancel")) } },
        )
    }
}
