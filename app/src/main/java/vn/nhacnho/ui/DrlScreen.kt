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
import vn.nhacnho.DRL_TEMPLATE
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

@Composable
fun DrlScreen(onDelete: (DrlTerm) -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val all by repo.drlTerms.collectAsState()
    val terms = all.filter { !it.inTrash }.sortedBy { termKey(it.name) }
    var selectedId by rememberSaveable { mutableIntStateOf(-1) }
    val term = terms.firstOrNull { it.id == selectedId } ?: terms.lastOrNull()

    var onlyMissing by rememberSaveable { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(setOf<String>()) }
    var editingLeaf by remember { mutableStateOf<DrlNode?>(null) }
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
                    label = { Text("${t.name} · ${t.total}đ") },
                )
            }
            AssistChip(onClick = { termDialog = DrlTerm(0, suggestNextTerm(terms)) }, label = { Text("＋ Kỳ mới") })
        }

        if (term == null) {
            Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                Text("Chưa có học kỳ nào. Bấm \"＋ Kỳ mới\".", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {

        val total = term.total
        val rank = drlRank(total)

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
                    Text("Kỳ ${term.name}", style = MaterialTheme.typography.titleMedium)
                    Surface(shape = RoundedCornerShape(8.dp), color = rankColor(total).copy(alpha = 0.15f)) {
                        Text(
                            "Xếp loại: $rank",
                            color = rankColor(total),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    val gap = term.target - total
                    Text(
                        if (gap > 0) "🎯 Mục tiêu ${term.target} (${drlRank(term.target)}) · còn thiếu $gap điểm"
                        else "🎯 Đã đạt mục tiêu ${term.target} 🎉",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row {
                        TextButton(onClick = { termDialog = term }) { Text("Sửa kỳ / mục tiêu") }
                        TextButton(
                            onClick = { onDelete(term) },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) { Text("Xoá kỳ") }
                    }
                }
            }
        }

        // ---- Bộ lọc ----
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = onlyMissing,
                onClick = { onlyMissing = !onlyMissing },
                label = { Text("Chỉ mục còn kiếm được điểm") },
            )
            AssistChip(
                onClick = {
                    expanded = if (expanded.size == DRL_TEMPLATE.size) emptySet() else DRL_TEMPLATE.map { it.code }.toSet()
                },
                label = { Text(if (expanded.size == DRL_TEMPLATE.size) "Thu gọn" else "Mở hết") },
            )
        }

        // ---- 5 phần ----
        DRL_TEMPLATE.forEachIndexed { i, section ->
            val sScore = section.score(term.scores)
            val open = section.code in expanded
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                Column(
                    Modifier.fillMaxWidth().clickable {
                        expanded = if (open) expanded - section.code else expanded + section.code
                    }.padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${ROMAN[i]}. ${section.title}",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("$sScore/${section.max}", fontWeight = FontWeight.Bold)
                        Text(if (open) " ▲" else " ▼", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    LinearProgressIndicator(
                        progress = { sScore.toFloat() / section.max },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
                if (open) {
                    section.children.forEach { group ->
                        val gScore = group.score(term.scores)
                        val full = gScore >= group.max
                        if (!(onlyMissing && full)) {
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
                            if (!full && gScore > 0) {
                                Text(
                                    "Còn kiếm được tối đa ${group.max - gScore} điểm ở nhóm này",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        group.children.forEach { leaf ->
                            val v = term.scores[leaf.code] ?: 0
                            if (!(onlyMissing && v > 0)) {
                                LeafRow(leaf, v, term.proofs[leaf.code]) { editingLeaf = leaf }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        } // if
                    }
                }
            }
        }

        // ---- Qua các kỳ ----
        if (terms.size >= 2) {
            Text(
                "Điểm qua các kỳ",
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

    // ---- Chấm điểm một mục ----
    val t = term
    editingLeaf?.let { leaf ->
        if (t != null) {
            LeafDialog(
                leaf = leaf,
                score = t.scores[leaf.code] ?: 0,
                proof = t.proofs[leaf.code] ?: DrlProof(),
                onDismiss = { editingLeaf = null },
                onSave = { newScore, newProof ->
                    val scores = t.scores.toMutableMap().apply { if (newScore > 0) put(leaf.code, newScore) else remove(leaf.code) }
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
            title = { Text(if (td.id == 0) "Thêm học kỳ" else "Sửa học kỳ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it }, singleLine = true,
                        label = { Text("Tên kỳ (vd 2026.2)") }, modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = target,
                        onValueChange = { s -> target = s.filter { it.isDigit() }.take(3) },
                        singleLine = true,
                        label = { Text("Mục tiêu điểm") },
                        supportingText = { target.toIntOrNull()?.let { Text("Xếp loại ${drlRank(it)}") } },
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
                }) { Text("Lưu") }
            },
            dismissButton = { TextButton(onClick = { termDialog = null }) { Text("Huỷ") } },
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
private fun LeafRow(leaf: DrlNode, value: Int, proof: DrlProof?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(leaf.title, style = MaterialTheme.typography.bodyMedium)
            if (proof != null && !proof.isEmpty) {
                Text(
                    buildString {
                        append("📎 ")
                        append(proof.text.ifBlank { "Minh chứng" })
                        if (proof.images.isNotEmpty()) append(" · 🖼${proof.images.size}")
                        if (proof.docs.isNotEmpty()) append(" · 📄${proof.docs.size}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (value > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Text(
                "$value/${leaf.max}",
                fontWeight = if (value > 0) FontWeight.Bold else FontWeight.Normal,
                color = if (value > 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun LeafDialog(
    leaf: DrlNode,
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
    val oldPaths = proof.images + proof.docs.map { it.path }

    val cancel = {
        Media.delete(newFiles)
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = cancel,
        title = { Text("Mục ${leaf.code}", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(leaf.title)
                Text("Tối đa ${leaf.max} điểm", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { if (value > 0) value-- }) { Text("−") }
                    Text("$value", fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(48.dp))
                    OutlinedButton(onClick = { if (value < leaf.max) value++ }) { Text("+") }
                    FilledTonalButton(onClick = { value = leaf.max }) { Text("Tối đa") }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Minh chứng hoạt động") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Ảnh / file minh chứng", style = MaterialTheme.typography.labelLarge)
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
            }) { Text("Lưu") }
        },
        dismissButton = { TextButton(onClick = cancel) { Text("Huỷ") } },
    )
}
