package vn.nhacnho.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.nhacnho.tr
import vn.nhacnho.Course
import vn.nhacnho.GRADES
import vn.nhacnho.LAB_SESSIONS
import vn.nhacnho.Grade
import vn.nhacnho.Repo
import vn.nhacnho.academicRank
import vn.nhacnho.ProgramSummary
import vn.nhacnho.fmtScore
import vn.nhacnho.gradeOf
import vn.nhacnho.projectedGpa
import vn.nhacnho.targetGpa
import vn.nhacnho.termGpa
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.mutableIntStateOf

private const val ALL = "__all__"

private fun termKey(name: String) = name.trim().padStart(10, '0')

fun gradeColor(g: Grade?): Color = when (g?.letter) {
    "A+", "A" -> Color(0xFF2E7D32)
    "B+", "B" -> Color(0xFF1565C0)
    "C+", "C" -> Color(0xFFEF6C00)
    "D+", "D" -> Color(0xFFD84315)
    "F" -> Color(0xFFC62828)
    else -> Color.Gray
}

internal fun fmt2(x: Double?) = x?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "—"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(onDelete: (Course) -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val all by repo.courses.collectAsState()
    val active = all.filter { !it.inTrash }
    val program by repo.program.collectAsState()
    val summary = remember(program, all) { ProgramSummary(program, active) }
    val terms = active.map { it.term }.distinct().sortedBy { termKey(it) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 = điểm chính thức, 1 = mục tiêu, 2 = tích lũy
    val term = when {
        selected == ALL -> ALL
        selected != null && selected in terms -> selected!!
        else -> terms.lastOrNull() ?: "2026.1"
    }
    var editing by remember { mutableStateOf<Course?>(null) }

    val list = if (term == ALL) active.sortedWith(compareByDescending<Course> { termKey(it.term) }.thenBy { it.createdAt })
    else active.filter { it.term == term }.sortedBy { it.createdAt }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                listOf(tr("📋 Chính thức", "📋 Official"), tr("🎯 Mục tiêu", "🎯 Targets"), tr("🎓 Tích lũy", "🎓 Credits")).forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = tab == i,
                        onClick = { tab = i },
                        shape = SegmentedButtonDefaults.itemShape(i, 3),
                        icon = {},
                    ) { Text(label, maxLines = 1) }
                }
            }
            if (tab == 2) {
                ProgramTab(program, summary)
                Spacer(Modifier.height(24.dp))
                return@Column
            }
            // ---- Chọn kỳ ----
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                (terms.ifEmpty { listOf(term) }).forEach { t ->
                    FilterChip(selected = term == t, onClick = { selected = t }, label = { Text(t) })
                }
                FilterChip(selected = term == ALL, onClick = { selected = ALL }, label = { Text(tr("Tất cả", "All")) })
            }

            if (tab == 0) {
                OfficialSummary(active, summary, terms, term) { selected = it }
            } else {
                TargetSummary(active, terms, term)
            }

            if (list.isEmpty()) {
                Text(
                    tr("Chưa có môn học nào. Bấm \"＋ Môn học\" để thêm.", "No courses yet. Tap \"＋ Course\" to add one."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
            list.forEach { c ->
                if (tab == 0) OfficialCard(c, showTerm = term == ALL, onChange = repo::upsertCourse) { editing = c }
                else TargetCard(c, showTerm = term == ALL, onChange = repo::upsertCourse) { editing = c }
            }
            Spacer(Modifier.height(96.dp))
        }

        if (tab != 2) CatFab(
            onClick = { editing = Course(0, if (term == ALL) (terms.lastOrNull() ?: "2026.1") else term, "") },
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text(tr("Môn học", "Course")) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }

    editing?.let { c ->
        CourseDialog(
            initial = c,
            terms = terms,
            onDismiss = { editing = null },
            onSave = { saved ->
                repo.upsertCourse(if (saved.id == 0) saved.copy(id = repo.newId()) else saved)
                selected = saved.term
                editing = null
            },
            onDelete = { editing = null; onDelete(it) },
        )
    }
}

/** Tab Điểm chính thức: GPA thực tế, CPA, biểu đồ. */
@Composable
private fun OfficialSummary(active: List<Course>, summary: ProgramSummary, terms: List<String>, term: String, onPickTerm: (String) -> Unit) {
    val cpaValue = summary.cpa
    Card(Modifier.fillMaxWidth().padding(12.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (term != ALL) {
                val inTerm = active.filter { it.term == term }
                val gpa = termGpa(inTerm)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(tr("GPA kỳ $term  ", "GPA $term  "), style = MaterialTheme.typography.titleSmall)
                    Text(fmt2(gpa), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    gpa?.let { Text("  ${academicRank(it)}", style = MaterialTheme.typography.labelLarge) }
                }
                Text(
                    tr(
                        "Đăng ký ${inTerm.sumOf { it.credits }} tín chỉ (${inTerm.size} môn) · ${inTerm.count { it.grade != null }}/${inTerm.size} môn đã có điểm",
                        "${inTerm.sumOf { it.credits }} credits (${inTerm.size} courses) · ${inTerm.count { it.grade != null }}/${inTerm.size} graded",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text("CPA  ", style = MaterialTheme.typography.titleSmall)
                Text(fmt2(cpaValue), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                cpaValue?.let { Text("  ${academicRank(it)}", style = MaterialTheme.typography.labelLarge) }
            }
            Text(
                tr(
                    "Tổng đã đăng ký ${active.sumOf { it.credits }} tín chỉ · tích lũy ${summary.earnedCredits} tín chỉ (môn học lại tính lần cao nhất)",
                    "Registered ${active.sumOf { it.credits }} credits total · earned ${summary.earnedCredits} (retakes count best attempt)",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    val gpas = terms.map { t -> t to termGpa(active.filter { it.term == t }) }.filter { it.second != null }
    if (gpas.size >= 2) {
        Text(
            tr("GPA qua các kỳ", "GPA by term"),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
        )
        BarChart(
            values = gpas.map { Math.round(it.second!! * 100) },
            labels = gpas.map { it.first },
            highlight = gpas.indexOfFirst { it.first == term },
            onBarClick = { onPickTerm(gpas[it].first) },
            valueLabel = { v -> fmt2(v / 100.0) },
            modifier = Modifier.fillMaxWidth().height(160.dp).padding(horizontal = 12.dp),
        )
        Spacer(Modifier.height(8.dp))
    }
}

/** Tab Mục tiêu: GPA dự kiến của kỳ theo mục tiêu từng môn. */
@Composable
private fun TargetSummary(active: List<Course>, terms: List<String>, term: String) {
    Card(Modifier.fillMaxWidth().padding(12.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val shown = if (term == ALL) terms else listOf(term)
            shown.forEach { t ->
                val inTerm = active.filter { it.term == t }
                val goal = targetGpa(inTerm)
                val real = termGpa(inTerm)
                val mixed = projectedGpa(inTerm)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(tr("GPA dự kiến kỳ $t  ", "Projected GPA $t  "), style = MaterialTheme.typography.titleSmall)
                    Text(fmt2(goal), fontSize = if (term == ALL) 22.sp else 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                    goal?.let { Text("  ${academicRank(it)}", style = MaterialTheme.typography.labelLarge) }
                }
                val noTarget = inTerm.count { it.inGpa && it.targetGrade == null }
                Text(
                    buildString {
                        append(tr("Tính theo điểm chữ mục tiêu của ${inTerm.count { it.inGpa && it.targetGrade != null }} môn", "Based on target grades of ${inTerm.count { it.inGpa && it.targetGrade != null }} courses"))
                        if (noTarget > 0) append(tr(" · $noTarget môn chưa đặt mục tiêu", " · $noTarget without a target"))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (real != null) {
                    Text(
                        tr("GPA thực tế hiện tại: ", "Current actual GPA: ") + fmt2(real) +
                            (if (mixed != null && mixed != real) tr(" · nếu các môn còn lại đạt mục tiêu: ", " · if the rest hit targets: ") + fmt2(mixed) else ""),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (term == ALL) HorizontalDivider(Modifier.padding(vertical = 4.dp))
            }
            if (shown.isEmpty()) Text(tr("Chưa có môn học nào.", "No courses yet."))
        }
    }
}

@Composable
private fun CourseHeader(c: Course, showTerm: Boolean, badge: Grade?, badgeLabel: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(c.name, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                Tag(tr("${c.credits} tín chỉ", "${c.credits} credits"), MaterialTheme.colorScheme.primary)
                if (c.hasLab) Tag(tr("🧪 Có thí nghiệm", "🧪 Has lab"), MaterialTheme.colorScheme.tertiary)
            }
            Text(
                buildString {
                    if (showTerm) append("${c.term} · ")
                    append(if (c.weight >= 1.0) tr("Chỉ cuối kỳ", "Final only") else tr("QT", "Coursework") + " ${Math.round((1 - c.weight) * 100)}% – " + tr("CK", "Final") + " ${Math.round(c.weight * 100)}%")
                    if (!c.inGpa) append(tr(" · không tính GPA", " · not in GPA"))
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(shape = RoundedCornerShape(12.dp), color = gradeColor(badge).copy(alpha = 0.15f)) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(badgeLabel, style = MaterialTheme.typography.labelSmall, color = gradeColor(badge))
                Text(badge?.letter ?: "—", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = gradeColor(badge))
                Text(badge?.let { tr("hệ 4: ", "4-pt: ") + fmtScore(it.point) } ?: "", style = MaterialTheme.typography.labelSmall, color = gradeColor(badge))
            }
        }
    }
}

@Composable
private fun Tag(text: String, color: Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.12f)) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** Hàng thí nghiệm: 3 ô tích cho 3 buổi + ô Pass. Tích trực tiếp trên thẻ, lưu ngay. */
@Composable
private fun LabRow(c: Course, onChange: (Course) -> Unit) {
    if (!c.hasLab) return
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            val done = (0 until LAB_SESSIONS).count { c.labSession(it) }
            Text(
                tr("🧪 Thí nghiệm: $done/$LAB_SESSIONS buổi", "🧪 Lab: $done/$LAB_SESSIONS sessions") + if (c.labPassed) tr(" · ✓ Đã pass", " · ✓ Passed") else "",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp, top = 2.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                (0 until LAB_SESSIONS).forEach { i ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Checkbox(checked = c.labSession(i), onCheckedChange = { onChange(c.withLabSession(i, it)) })
                        Text(tr("Buổi", "Session") + " ${i + 1}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Checkbox(checked = c.labPassed, onCheckedChange = { onChange(c.copy(labPassed = it)) })
                    Text(
                        "Pass",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (c.labPassed) Color(0xFF2E7D32) else Color.Unspecified,
                    )
                }
            }
        }
    }
}

/** Thẻ môn ở tab Điểm chính thức. */
@Composable
private fun OfficialCard(c: Course, showTerm: Boolean, onChange: (Course) -> Unit, onClick: () -> Unit) {
    val g = c.grade
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clickable(onClick = onClick)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CourseHeader(c, showTerm, g, tr("Điểm chữ", "Letter"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScoreBox(tr("Quá trình", "Coursework"), if (c.weight >= 1.0) "—" else c.process?.let { fmtScore(it) } ?: "?", Modifier.weight(1f))
                ScoreBox(tr("Cuối kỳ", "Final"), c.final?.let { fmtScore(it) } ?: "?", Modifier.weight(1f))
                ScoreBox(tr("Điểm HP", "Score"), c.score?.let { fmtScore(it) } ?: "?", Modifier.weight(1f), bold = true)
                ScoreBox(tr("Điểm chữ", "Letter"), g?.letter ?: "?", Modifier.weight(1f), bold = true, color = gradeColor(g))
            }
            LabRow(c, onChange)
            if (c.failedComponent) {
                Text(tr("⚠️ Có điểm thành phần dưới 3 (điểm liệt) → F", "⚠️ A component is below 3 (fail mark) → F"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            c.targetGrade?.let { t ->
                Text(
                    when {
                        g == null -> tr("🎯 Mục tiêu ", "🎯 Target ") + t.letter
                        g.point >= t.point && g.letter != "F" -> tr("🎯 Mục tiêu ${t.letter} – ✓ đã đạt", "🎯 Target ${t.letter} – ✓ reached")
                        else -> tr("🎯 Mục tiêu ${t.letter} – ✗ chưa đạt", "🎯 Target ${t.letter} – ✗ not reached")
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/** Thẻ môn ở tab Mục tiêu. */
@Composable
private fun TargetCard(c: Course, showTerm: Boolean, onChange: (Course) -> Unit, onClick: () -> Unit) {
    val t = c.targetGrade
    val g = c.grade
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clickable(onClick = onClick)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CourseHeader(c, showTerm, t, tr("Mục tiêu", "Target"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScoreBox(tr("QT mục tiêu", "Target CW"), if (c.weight >= 1.0) "—" else c.targetProcess?.let { fmtScore(it) } ?: "?", Modifier.weight(1f))
                ScoreBox(tr("CK mục tiêu", "Target final"), c.targetFinal?.let { fmtScore(it) } ?: "?", Modifier.weight(1f))
                ScoreBox(tr("HP mục tiêu", "Target score"), c.targetScore?.let { fmtScore(it) } ?: "?", Modifier.weight(1f), bold = true)
                ScoreBox(tr("Chữ", "Letter"), t?.letter ?: "?", Modifier.weight(1f), bold = true, color = gradeColor(t))
            }
            val status = when {
                t == null -> tr("Chưa đặt mục tiêu – chạm để đặt", "No target – tap to set")
                g != null -> if (g.point >= t.point && g.letter != "F") tr("✓ Thực tế ${g.letter} – đã đạt mục tiêu", "✓ Actual ${g.letter} – target reached")
                else tr("✗ Thực tế ${g.letter} – chưa đạt mục tiêu", "✗ Actual ${g.letter} – target not reached")
                else -> {
                    val need = c.neededFinal()
                    when {
                        need == null -> tr("Nhập điểm QT chính thức để biết cần bao nhiêu điểm cuối kỳ", "Enter your official coursework score to see the final you need")
                        need > 10.0 -> tr("Với QT hiện tại (${fmtScore(c.process ?: 0.0)}) không thể đạt ${t.letter} 😢", "With coursework ${fmtScore(c.process ?: 0.0)}, ${t.letter} is out of reach 😢")
                        else -> tr("Với QT hiện tại ${fmtScore(c.process ?: 0.0)} → cần cuối kỳ ≥ ${fmtScore(need)} để đạt ${t.letter}", "With coursework ${fmtScore(c.process ?: 0.0)} → need final ≥ ${fmtScore(need)} for ${t.letter}")
                    }
                }
            }
            Text(status, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            LabRow(c, onChange)
        }
    }
}

@Composable
private fun ScoreBox(label: String, value: String, modifier: Modifier, bold: Boolean = false, color: Color = Color.Unspecified) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = modifier) {
        Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 18.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, color = color)
        }
    }
}

/** "7,5" → 7.5; rỗng → null; ngoài 0–10 → lỗi. */
internal fun parseScore(s: String): Double? = s.replace(',', '.').trim().toDoubleOrNull()

internal fun cleanScoreInput(s: String): String {
    val t = s.replace(',', '.').filter { it.isDigit() || it == '.' }
    val i = t.indexOf('.')
    return (if (i < 0) t else t.substring(0, i + 1) + t.substring(i + 1).replace(".", "")).take(5)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CourseDialog(
    initial: Course,
    terms: List<String>,
    onDismiss: () -> Unit,
    onSave: (Course) -> Unit,
    onDelete: (Course) -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var term by remember { mutableStateOf(initial.term) }
    var credits by remember { mutableStateOf(initial.credits.toString()) }
    var weight by remember { mutableStateOf(initial.weight) }
    var process by remember { mutableStateOf(initial.process?.let { fmtScore(it) } ?: "") }
    var final by remember { mutableStateOf(initial.final?.let { fmtScore(it) } ?: "") }
    var target by remember { mutableStateOf(initial.target) }
    var tProcess by remember { mutableStateOf(initial.targetProcess?.let { fmtScore(it) } ?: "") }
    var tFinal by remember { mutableStateOf(initial.targetFinal?.let { fmtScore(it) } ?: "") }
    var inGpa by remember { mutableStateOf(initial.inGpa) }
    var hasLab by remember { mutableStateOf(initial.hasLab) }
    var error by remember { mutableStateOf<String?>(null) }
    val isNew = initial.id == 0

    val preview = Course(
        0, term, name, credits.toIntOrNull() ?: 0, weight,
        parseScore(process), parseScore(final), target, parseScore(tProcess), parseScore(tFinal), inGpa,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) tr("Thêm môn học", "Add course") else tr("Sửa môn học", "Edit course")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it; error = null },
                    label = { Text(tr("Tên môn (vd: Vi xử lý)", "Course name (e.g. Microprocessors)")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = term, onValueChange = { term = it },
                    label = { Text(tr("Học kỳ (vd 2026.1)", "Term (e.g. 2026.1)")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                if (terms.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        terms.forEach { t -> FilterChip(selected = term == t, onClick = { term = t }, label = { Text(t) }) }
                    }
                }
                Text(tr("Số tín chỉ học phần", "Credits"), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { n ->
                        FilterChip(selected = credits == "$n", onClick = { credits = "$n" }, label = { Text("$n") })
                    }
                    OutlinedTextField(
                        value = credits, onValueChange = { s -> credits = s.filter { it.isDigit() }.take(2) },
                        singleLine = true, modifier = Modifier.width(72.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("🧪 Có thí nghiệm", "🧪 Has lab"))
                        Text(
                            tr("Hiện 3 ô tích cho 3 buổi và ô Pass trên thẻ môn", "Shows 3 session checkboxes and a Pass box on the course card"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = hasLab, onCheckedChange = { hasLab = it })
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
                HorizontalDivider()
                Text(tr("📋 Điểm chính thức", "📋 Official scores"), style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (weight < 1.0) {
                        OutlinedTextField(
                            value = process, onValueChange = { process = cleanScoreInput(it); error = null },
                            label = { Text(tr("Điểm QT", "Coursework")) }, singleLine = true, modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                    }
                    OutlinedTextField(
                        value = final, onValueChange = { final = cleanScoreInput(it); error = null },
                        label = { Text(tr("Điểm CK", "Final")) }, singleLine = true, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                preview.grade?.let { g ->
                    Text(
                        tr("→ Điểm HP ${fmtScore(preview.score!!)} · điểm chữ ${g.letter} · hệ 4: ${fmtScore(g.point)}", "→ Score ${fmtScore(preview.score!!)} · letter ${g.letter} · 4-pt: ${fmtScore(g.point)}"),
                        fontWeight = FontWeight.SemiBold,
                        color = gradeColor(g),
                    )
                }
                HorizontalDivider()
                Text(tr("🎯 Mục tiêu", "🎯 Target"), style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (weight < 1.0) {
                        OutlinedTextField(
                            value = tProcess, onValueChange = { tProcess = cleanScoreInput(it); error = null },
                            label = { Text(tr("QT mục tiêu", "Target CW")) }, singleLine = true, modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                    }
                    OutlinedTextField(
                        value = tFinal, onValueChange = { tFinal = cleanScoreInput(it); error = null },
                        label = { Text(tr("CK mục tiêu", "Target final")) }, singleLine = true, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                Text(
                    tr("Điểm chữ mục tiêu (bỏ trống thì tự quy đổi từ QT/CK mục tiêu)", "Target letter (leave empty to derive from target scores)"),
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GRADES.dropLast(1).forEach { g ->
                        FilterChip(
                            selected = target == g.letter,
                            onClick = { target = if (target == g.letter) "" else g.letter },
                            label = { Text(g.letter) },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Tính vào GPA/CPA", "Count in GPA/CPA"), Modifier.weight(1f))
                    Switch(checked = inGpa, onCheckedChange = { inGpa = it })
                }
                Text(
                    tr("Tắt cho các môn không tính điểm trung bình (GDTC, GDQP-AN…)", "Turn off for courses not counted in GPA (PE, military training…)"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Xem trước mục tiêu
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Column(Modifier.fillMaxWidth().padding(10.dp)) {
                        val tg = preview.targetGrade
                        Text(
                            when {
                                tg == null -> tr("Chưa đặt mục tiêu", "No target set")
                                preview.targetScore != null && target.isEmpty() ->
                                    tr("Mục tiêu: HP ${fmtScore(preview.targetScore!!)} → ${tg.letter} (hệ 4: ${fmtScore(tg.point)})", "Target: score ${fmtScore(preview.targetScore!!)} → ${tg.letter} (4-pt: ${fmtScore(tg.point)})")
                                else -> tr("Mục tiêu: ${tg.letter} (≥ ${fmtScore(tg.min)}, hệ 4: ${fmtScore(tg.point)})", "Target: ${tg.letter} (≥ ${fmtScore(tg.min)}, 4-pt: ${fmtScore(tg.point)})")
                            },
                            fontWeight = FontWeight.SemiBold,
                        )
                        val need = preview.neededFinal()
                        if (preview.grade == null && need != null && tg != null) {
                            Text(
                                if (need > 10) tr("Với QT chính thức hiện tại không thể đạt ${tg.letter}", "With current coursework, ${tg.letter} is out of reach")
                                else tr("Với QT chính thức hiện tại cần cuối kỳ ≥ ${fmtScore(need)}", "With current coursework you need final ≥ ${fmtScore(need)}"),
                            )
                        }
                        if (preview.failedComponent) Text(tr("⚠️ Điểm chính thức có điểm liệt (< 3) → F", "⚠️ Official scores include a fail mark (< 3) → F"), color = MaterialTheme.colorScheme.error)
                    }
                }
                Text(
                    tr("Quy đổi: ", "Scale: ") + GRADES.dropLast(1).joinToString(" · ") { "${it.letter} ≥${fmtScore(it.min)}" } + " · F <4",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val p = parseScore(process)
                val f = parseScore(final)
                val cr = credits.toIntOrNull() ?: 0
                error = when {
                    name.isBlank() -> tr("Nhập tên môn", "Enter a course name")
                    term.isBlank() -> tr("Nhập học kỳ", "Enter a term")
                    cr <= 0 -> tr("Số tín chỉ phải > 0", "Credits must be > 0")
                    process.isNotBlank() && (p == null || p > 10) -> tr("Điểm QT phải từ 0 đến 10", "Coursework must be 0–10")
                    final.isNotBlank() && (f == null || f > 10) -> tr("Điểm CK phải từ 0 đến 10", "Final must be 0–10")
                    tProcess.isNotBlank() && (parseScore(tProcess) ?: 99.0) > 10 -> tr("QT mục tiêu phải từ 0 đến 10", "Target coursework must be 0–10")
                    tFinal.isNotBlank() && (parseScore(tFinal) ?: 99.0) > 10 -> tr("CK mục tiêu phải từ 0 đến 10", "Target final must be 0–10")
                    else -> null
                }
                if (error == null) {
                    onSave(
                        initial.copy(
                            name = name.trim(), term = term.trim(), credits = cr, weight = weight,
                            process = if (weight >= 1.0) null else p, final = f, target = target, inGpa = inGpa, hasLab = hasLab,
                            targetProcess = if (weight >= 1.0) null else parseScore(tProcess),
                            targetFinal = parseScore(tFinal),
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
}

@Suppress("unused")
private fun letterOf(score: Double) = gradeOf(score).letter
