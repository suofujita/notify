package vn.nhacnho.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.nhacnho.Course
import vn.nhacnho.GRADES
import vn.nhacnho.GroupKind
import vn.nhacnho.PROGRAM
import vn.nhacnho.PdfEngine
import vn.nhacnho.ProgramEntry
import vn.nhacnho.ProgramGroup
import vn.nhacnho.ProgramImport
import vn.nhacnho.ProgramResult
import vn.nhacnho.ProgramState
import vn.nhacnho.ProgramSummary
import vn.nhacnho.Repo
import vn.nhacnho.academicRank
import vn.nhacnho.fmtScore
import vn.nhacnho.tr
import java.io.File

private val DONE = Color(0xFF2E7D32)

/** Tab Tích lũy: tín chỉ theo chương trình đào tạo + CPA. */
@Composable
fun ProgramTab(state: ProgramState, sum: ProgramSummary) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun importPdf(uri: Uri) {
        busy = true
        scope.launch {
            val codes = withContext(Dispatchers.IO) {
                val f = File(ctx.cacheDir, "program_import.pdf")
                try {
                    ctx.contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { i.copyTo(it) } }
                    ProgramImport.passedCodes(PdfEngine.text(f))
                } catch (t: Throwable) {
                    null
                } finally {
                    f.delete()
                }
            }
            busy = false
            val before = repo.program.value
            val after = ProgramImport.apply(before, codes.orEmpty())
            val known = codes.orEmpty().count { it in sum.results }
            message = when {
                codes == null -> tr("Không đọc được file PDF này.", "Couldn't read this PDF.")
                known == 0 -> tr(
                    "Không thấy môn đã qua nào trong file. Hãy dùng PDF in từ trang Chương trình đào tạo của CTTBK (Ctrl+P → Lưu thành PDF).",
                    "No passed courses found. Use a PDF printed from the CTTBK Student Program page (Ctrl+P → Save as PDF).",
                )
                else -> {
                    repo.saveProgram(after)
                    tr("Đã đánh dấu $known môn đã qua. Điểm bạn tự điền vẫn giữ nguyên.", "Marked $known passed courses. Scores you entered are kept.") +
                        if (codes.size > known) tr("\n${codes.size - known} mã không có trong chương trình nên bỏ qua: ", "\n${codes.size - known} codes aren't in the program, skipped: ") +
                            codes.filter { it !in sum.results }.joinToString() else ""
                }
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) importPdf(uri) }

    // ---- Tổng quan ----
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Tín chỉ tích lũy", "Credits earned"), style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${sum.towardDegree}", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text("/${sum.required}", fontSize = 20.sp, modifier = Modifier.padding(bottom = 3.dp))
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("CPA", style = MaterialTheme.typography.labelLarge)
                    Text(fmt2(sum.cpa), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                }
            }
            LinearProgressIndicator(
                progress = { (sum.towardDegree.toFloat() / sum.required).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp),
            )
            val left = sum.required - sum.towardDegree
            Text(
                (if (left > 0) tr("Còn $left tín chỉ nữa là đủ", "$left credits to go") else tr("🎉 Đã đủ tín chỉ", "🎉 All credits earned")) +
                    (sum.cpa?.let { tr(" · CPA tính trên ${sum.cpaCredits} tín chỉ, loại ${academicRank(it)}", " · CPA over ${sum.cpaCredits} credits, ${academicRank(it)}") } ?: ""),
                style = MaterialTheme.typography.bodySmall,
            )
            if (sum.missingGrades > 0) {
                Text(
                    tr("${sum.missingGrades} môn đã qua chưa có điểm nên chưa tính vào CPA. Mở nhóm bên dưới, chạm vào môn để điền.", "${sum.missingGrades} passed courses have no grade yet, so CPA leaves them out. Open a group below and tap a course to fill it in."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(enabled = !busy, onClick = { picker.launch(arrayOf("application/pdf")) }) {
                Text(if (busy) tr("Đang đọc…", "Reading…") else tr("📄 Nhập môn đã qua từ PDF", "📄 Import passed courses from PDF"))
            }
        }
    }

    // ---- Các nhóm học phần ----
    PROGRAM.filter { it.kind == GroupKind.CORE }.forEach { g -> GroupCard(g, sum) { editing = it } }

    Text(
        tr("Mô đun chuyên ngành (chọn 1)", "Specialisation module (pick 1)"),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp),
    )
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PROGRAM.filter { it.kind == GroupKind.MODULE }.forEachIndexed { i, g ->
            FilterChip(
                selected = g === sum.module,
                onClick = { repo.saveProgram(state.copy(module = g.id)) },
                label = { Text(tr("Mô đun ${i + 1}", "Module ${i + 1}") + " · ${sum.earnedIn(g)}/${g.required}") },
            )
        }
    }
    GroupCard(sum.module, sum) { editing = it }

    Text(
        tr("Không cộng vào tổng tín chỉ", "Not counted in the total"),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp),
    )
    PROGRAM.filter { it.kind == GroupKind.ZERO || it.kind == GroupKind.EXTRA }.forEach { g -> GroupCard(g, sum) { editing = it } }

    editing?.let { code ->
        val r = sum.results.getValue(code)
        ScoreDialog(
            r, state.entries[code] ?: ProgramEntry(),
            onDismiss = { editing = null },
            onSave = { entry, study ->
                repo.saveProgram(state.with(code, entry))
                study?.let(repo::upsertCourse)
                editing = null
            },
        )
    }
    message?.let { m ->
        AlertDialog(
            onDismissRequest = { message = null },
            text = { Text(m) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } },
        )
    }
}

@Composable
private fun GroupCard(g: ProgramGroup, sum: ProgramSummary, onPick: (String) -> Unit) {
    var open by rememberSaveable(g.id) { mutableStateOf(false) }
    val rows = sum.of(g)
    val earned = sum.earnedIn(g)
    val zero = g.kind == GroupKind.ZERO
    val done = !zero && earned >= g.required
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Column(Modifier.fillMaxWidth().clickable { open = !open }.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(g.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(
                    if (zero) tr("${rows.count { it.earned }} môn đã qua", "${rows.count { it.earned }} passed")
                    else (if (done) "✓ " else "") + "$earned/${g.required} " + tr("TC", "cr"),
                    fontWeight = FontWeight.Bold,
                    color = if (done) DONE else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 8.dp),
                )
                Text(if (open) "  ▴" else "  ▾", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!zero) {
                LinearProgressIndicator(
                    progress = { (earned.toFloat() / g.required).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = if (done) DONE else MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (open) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
                HeadCell(tr("Học phần", "Course"), null)
                HeadCell(tr("TC", "Cr"), 30.dp)
                HeadCell(tr("QT", "CW"), 42.dp)
                HeadCell(tr("CK", "Final"), 42.dp)
                HeadCell(tr("Chữ", "Grade"), 44.dp)
            }
            rows.forEach { r ->
                HorizontalDivider(Modifier.padding(horizontal = 14.dp))
                ResultRow(r) { onPick(r.course.code) }
            }
            Text("", Modifier.height(8.dp))
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.HeadCell(text: String, width: Dp?) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = if (width == null) TextAlign.Start else TextAlign.Center,
        maxLines = 1,
        modifier = if (width == null) Modifier.weight(1f) else Modifier.width(width),
    )
}

@Composable
private fun ResultRow(r: ProgramResult, onClick: () -> Unit) {
    val c = r.course
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(c.name, style = MaterialTheme.typography.bodyMedium)
            Text(
                c.code + (if (c.term.isNotEmpty()) tr(" · kỳ ${c.term}", " · term ${c.term}") else "") + (if (r.earned) tr(" · ✓ đã qua", " · ✓ passed") else ""),
                style = MaterialTheme.typography.labelSmall,
                color = if (r.earned) DONE else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text("${c.credits}", Modifier.width(30.dp), textAlign = TextAlign.Center)
        Text(if (r.weight >= 1.0) "—" else r.process?.let { fmtScore(it) } ?: "·", Modifier.width(42.dp), textAlign = TextAlign.Center)
        Text(r.final?.let { fmtScore(it) } ?: "·", Modifier.width(42.dp), textAlign = TextAlign.Center)
        Text(
            r.grade?.letter ?: "·",
            Modifier.width(44.dp), textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold, fontSize = 18.sp, color = gradeColor(r.grade),
        )
    }
}

/** Điền / sửa điểm một môn. Đủ QT + CK thì điểm chữ tự nhảy theo điểm. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScoreDialog(r: ProgramResult, entry: ProgramEntry, onDismiss: () -> Unit, onSave: (ProgramEntry, Course?) -> Unit) {
    var process by remember { mutableStateOf(r.process?.let { fmtScore(it) }.orEmpty()) }
    var final by remember { mutableStateOf(r.final?.let { fmtScore(it) }.orEmpty()) }
    var weight by remember { mutableStateOf(r.weight) }
    var letter by remember { mutableStateOf(entry.letter) }
    var passed by remember { mutableStateOf(entry.passed) }
    val p = if (weight >= 1.0) null else parseScore(process)
    val f = parseScore(final)
    val bad = (weight < 1.0 && process.isNotBlank() && (p == null || p > 10)) || (final.isNotBlank() && (f == null || f > 10))
    val calc = if (bad) null else Course(0, "", r.course.name, r.course.credits, weight, p, f)
    val auto = calc?.grade
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(r.course.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    "${r.course.code} · " + tr("${r.course.credits} tín chỉ", "${r.course.credits} credits"),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (weight < 1.0) {
                        OutlinedTextField(
                            value = process, onValueChange = { process = cleanScoreInput(it) },
                            label = { Text(tr("Quá trình", "Coursework")) }, singleLine = true, modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                    }
                    OutlinedTextField(
                        value = final, onValueChange = { final = cleanScoreInput(it) },
                        label = { Text(tr("Cuối kỳ", "Final")) }, singleLine = true, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                Text(tr("Trọng số (quá trình – cuối kỳ)", "Weight (coursework – final)"), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.5, 0.6, 0.7, 0.8, 1.0).forEach { w ->
                        FilterChip(
                            selected = weight == w,
                            onClick = { weight = w },
                            label = { Text(if (w >= 1.0) tr("Chỉ CK", "Final only") else "${Math.round((1 - w) * 10)}–${Math.round(w * 10)}") },
                        )
                    }
                }
                when {
                    bad -> Text(tr("Điểm phải từ 0 đến 10", "Scores must be 0–10"), color = MaterialTheme.colorScheme.error)
                    auto != null -> Text(
                        tr("→ Điểm HP ${fmtScore(calc.score!!)} · điểm chữ ${auto.letter} · hệ 4: ${fmtScore(auto.point)}", "→ Score ${fmtScore(calc.score!!)} · letter ${auto.letter} · 4-pt: ${fmtScore(auto.point)}") +
                            if (calc.failedComponent) tr(" (có điểm dưới 3)", " (a component is below 3)") else "",
                        fontWeight = FontWeight.SemiBold, color = gradeColor(auto),
                    )
                    else -> {
                        Text(
                            tr("Điểm chữ (khi điền đủ điểm ở trên, chữ sẽ tự đổi theo)", "Letter grade (follows the scores once they're filled in)"),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GRADES.forEach { g ->
                                FilterChip(selected = letter == g.letter, onClick = { letter = if (letter == g.letter) "" else g.letter }, label = { Text(g.letter) })
                            }
                        }
                        if (letter.isEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tr("Đã qua môn (tính tín chỉ)", "Passed (counts credits)"), Modifier.weight(1f))
                                Switch(checked = passed, onCheckedChange = { passed = it })
                            }
                        }
                    }
                }
                if (r.study != null) {
                    Text(
                        tr("Môn này có trong tab Chính thức (kỳ ${r.study.term}), sửa ở đây thì bên đó cũng đổi.", "This course is in the Official tab (${r.study.term}); edits here change it there too."),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !bad, onClick = {
                val e = entry.copy(passed = passed, letter = auto?.letter ?: letter, weight = weight)
                // Môn đã có ở tab Chính thức thì điểm số chỉ lưu ở đó
                if (r.study != null) onSave(e.copy(process = null, final = null), r.study.copy(process = p, final = f, weight = weight))
                else onSave(e.copy(process = p, final = f), null)
            }) { Text(tr("Lưu", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Huỷ", "Cancel")) } },
    )
}
