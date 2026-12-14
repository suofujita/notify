package vn.nhacnho.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.nhacnho.tr
import vn.nhacnho.EXPENSE_CATEGORIES
import vn.nhacnho.Expense
import vn.nhacnho.Repo
import vn.nhacnho.dayKey
import vn.nhacnho.dayToMillis
import vn.nhacnho.vnd
import java.util.Calendar

/** 350000 → "350k", 1200000 → "1,2tr" (nhãn ngắn cho biểu đồ). */
fun shortVnd(v: Long): String = when {
    v >= 1_000_000 -> String.format(java.util.Locale.US, "%.1ftr", v / 1_000_000.0)
        .replace(".0tr", "tr").replace('.', ',')
    v >= 1_000 -> "${v / 1_000}k"
    else -> "$v"
}

private fun monthOf(day: String) = day.substring(0, 7) // "yyyy-MM"

private fun shiftMonth(month: String, n: Int): String {
    val c = Calendar.getInstance().apply {
        set(month.substring(0, 4).toInt(), month.substring(5, 7).toInt() - 1, 1)
        add(Calendar.MONTH, n)
    }
    return "%04d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
}

private fun daysInMonth(month: String): Int = Calendar.getInstance().apply {
    set(month.substring(0, 4).toInt(), month.substring(5, 7).toInt() - 1, 1)
}.getActualMaximum(Calendar.DAY_OF_MONTH)

private fun monthLabel(month: String) = tr(
    "Tháng ${month.substring(5, 7).toInt()}/${month.substring(0, 4)}",
    java.time.Month.of(month.substring(5, 7).toInt()).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + " " + month.substring(0, 4),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(onDelete: (Expense) -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val all by repo.expenses.collectAsState()
    val active = all.filter { !it.inTrash }

    var mode by rememberSaveable { mutableIntStateOf(0) } // 0 = ngày, 1 = tháng
    var day by rememberSaveable { mutableStateOf(dayKey(System.currentTimeMillis())) }
    var month by rememberSaveable { mutableStateOf(monthOf(dayKey(System.currentTimeMillis()))) }
    var editing by remember { mutableStateOf<Expense?>(null) }
    var openCat by rememberSaveable { mutableStateOf<String?>(null) } // loại đang mở trong "Theo loại"

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                listOf(tr("Theo ngày", "By day"), tr("Theo tháng", "By month")).forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = mode == i,
                        onClick = {
                            mode = i
                            if (i == 1) month = monthOf(day)
                        },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                    ) { Text(label) }
                }
            }

            if (mode == 0) {
                // ---------- THEO NGÀY ----------
                DayNavigator(day) { day = it }
                val list = active.filter { it.day == day }.sortedByDescending { it.createdAt }
                val total = list.sumOf { it.amount }
                Text(
                    vnd(total),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 4.dp),
                )
                val monthTotal = active.filter { monthOf(it.day) == monthOf(day) }.sumOf { it.amount }
                Text(
                    tr("Cả ${monthLabel(monthOf(day)).lowercase()}: ", "All of ${monthLabel(monthOf(day))}: ") + vnd(monthTotal),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                HorizontalDivider(Modifier.padding(top = 8.dp))
                if (list.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(tr("Chưa có khoản chi nào ngày này.", "No expenses this day."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(list, key = { it.id }) { e ->
                            Card(Modifier.fillMaxWidth().clickable { editing = e }) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(vn.nhacnho.categoryLabel(e.category), style = MaterialTheme.typography.titleSmall)
                                        if (e.note.isNotBlank()) {
                                            Text(
                                                e.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Text(vnd(e.amount), style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                }
            } else {
                // ---------- THEO THÁNG (biểu đồ) ----------
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 96.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { month = shiftMonth(month, -1) }) { Text("◀") }
                        Text(
                            monthLabel(month),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        TextButton(onClick = { month = shiftMonth(month, 1) }) { Text("▶") }
                    }
                    val inMonth = active.filter { monthOf(it.day) == month }
                    val total = inMonth.sumOf { it.amount }
                    val nDays = daysInMonth(month)
                    val perDay = (1..nDays).map { d ->
                        val key = "$month-%02d".format(d)
                        inMonth.filter { it.day == key }.sumOf { it.amount }
                    }
                    val todayKey = dayKey(System.currentTimeMillis())
                    val daysSoFar = if (monthOf(todayKey) == month) todayKey.substring(8).toInt() else nDays
                    Text(
                        vnd(total),
                        fontSize = 34.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                    Text(
                        tr("Trung bình ", "Average ") + vnd(if (daysSoFar > 0) total / daysSoFar else 0) + tr("/ngày", "/day"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )

                    SectionTitle(tr("Chi theo ngày (chạm cột để xem ngày đó)", "Daily spending (tap a bar to open that day)"))
                    BarChart(
                        values = perDay,
                        labels = (1..nDays).map { "$it" },
                        labelEvery = 5,
                        highlight = if (monthOf(todayKey) == month) daysSoFar - 1 else -1,
                        onBarClick = { i ->
                            day = "$month-%02d".format(i + 1)
                            mode = 0
                        },
                        modifier = Modifier.fillMaxWidth().height(180.dp).padding(horizontal = 12.dp),
                    )

                    SectionTitle(tr("6 tháng gần đây", "Last 6 months"))
                    val months = (5 downTo 0).map { shiftMonth(month, -it) }
                    BarChart(
                        values = months.map { m -> active.filter { monthOf(it.day) == m }.sumOf { it.amount } },
                        labels = months.map { tr("T", "M") + it.substring(5, 7).toInt() },
                        highlight = 5,
                        onBarClick = { i -> month = months[i] },
                        modifier = Modifier.fillMaxWidth().height(160.dp).padding(horizontal = 12.dp),
                    )

                    SectionTitle(tr("Theo loại", "By category"))
                    val byCat = inMonth.groupBy { it.category }.mapValues { (_, v) -> v.sumOf { it.amount } }
                        .toList().sortedByDescending { it.second }
                    if (byCat.isEmpty()) {
                        Text(
                            tr("Chưa có khoản chi nào trong tháng.", "No expenses this month."),
                            Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (byCat.isNotEmpty()) {
                        Text(
                            tr("Chạm vào một loại để xem các khoản chi của loại đó", "Tap a category to see its expenses"),
                            Modifier.padding(horizontal = 16.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    byCat.forEach { (cat, sum) ->
                        val frac = if (total > 0) sum.toFloat() / total else 0f
                        val open = openCat == cat
                        Column(
                            Modifier.fillMaxWidth()
                                .clickable { openCat = if (open) null else cat }
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Row {
                                Text((if (open) "▾ " else "▸ ") + vn.nhacnho.categoryLabel(cat), Modifier.weight(1f))
                                Text("${vnd(sum)} · ${(frac * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                            }
                            LinearProgressIndicator(
                                progress = { frac },
                                modifier = Modifier.fillMaxWidth().height(8.dp).padding(top = 4.dp),
                            )
                            if (open) {
                                val rows = inMonth.filter { it.category == cat }
                                    .sortedWith(compareByDescending<Expense> { it.day }.thenByDescending { it.createdAt })
                                Text(
                                    tr("${rows.size} khoản", "${rows.size} expenses"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                                rows.forEach { e ->
                                    Row(
                                        Modifier.fillMaxWidth().clickable { editing = e }.padding(start = 12.dp, top = 6.dp, bottom = 2.dp),
                                    ) {
                                        Text(
                                            e.day.substring(8, 10) + "/" + e.day.substring(5, 7) +
                                                (if (e.note.isNotBlank()) " · ${e.note}" else ""),
                                            Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                        Text(vnd(e.amount), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { editing = Expense(0, if (mode == 0) day else dayKey(System.currentTimeMillis()), 0L, EXPENSE_CATEGORIES.first()) },
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text(tr("Khoản chi", "Expense")) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }

    editing?.let { e ->
        ExpenseDialog(
            initial = e,
            onDismiss = { editing = null },
            onSave = { saved ->
                repo.upsertExpense(if (saved.id == 0) saved.copy(id = repo.newId()) else saved)
                day = saved.day
                editing = null
            },
            onDelete = { editing = null; onDelete(it) },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
    )
}

/** Biểu đồ cột đơn giản vẽ bằng Canvas. */
@Composable
fun BarChart(
    values: List<Long>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    labelEvery: Int = 1,
    highlight: Int = -1,
    onBarClick: ((Int) -> Unit)? = null,
    valueLabel: (Long) -> String = { shortVnd(it) },
) {
    val barColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    val hiColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)

    Canvas(
        modifier.pointerInput(values, onBarClick) {
            if (onBarClick != null && values.isNotEmpty()) {
                detectTapGestures { o ->
                    val slot = size.width.toFloat() / values.size
                    onBarClick((o.x / slot).toInt().coerceIn(0, values.lastIndex))
                }
            }
        },
    ) {
        if (values.isEmpty()) return@Canvas
        val labelH = 18.dp.toPx()
        val topPad = 16.dp.toPx()
        val chartH = size.height - labelH - topPad
        val slot = size.width / values.size
        val barW = slot * 0.65f

        for (g in 0..3) {
            val y = topPad + chartH * (1 - g / 3f)
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }
        values.forEachIndexed { i, v ->
            val h = chartH * v / max
            val x = i * slot + (slot - barW) / 2
            if (v > 0) {
                drawRoundRect(
                    color = if (i == highlight) hiColor else barColor,
                    topLeft = Offset(x, topPad + chartH - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
            }
            if (i % labelEvery == 0 || i == highlight) {
                val tl = measurer.measure(labels[i], labelStyle)
                drawText(tl, topLeft = Offset(i * slot + slot / 2 - tl.size.width / 2, size.height - labelH + 3.dp.toPx()))
            }
        }
        drawText(measurer.measure("max ${valueLabel(values.max())}", labelStyle), topLeft = Offset(0f, 0f))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenseDialog(
    initial: Expense,
    onDismiss: () -> Unit,
    onSave: (Expense) -> Unit,
    onDelete: (Expense) -> Unit,
) {
    val ctx = LocalContext.current
    var amount by remember { mutableStateOf(if (initial.amount > 0) initial.amount.toString() else "") }
    var category by remember { mutableStateOf(initial.category) }
    var note by remember { mutableStateOf(initial.note) }
    var day by remember { mutableStateOf(initial.day) }
    var error by remember { mutableStateOf<String?>(null) }
    val isNew = initial.id == 0
    val value = amount.toLongOrNull() ?: 0L
    val custom by vn.nhacnho.ExpenseCats.custom(ctx).collectAsState()
    val cats = vn.nhacnho.ExpenseCats.all(custom.orEmpty()).let { if (initial.category in it) it else it + initial.category }
    var adding by remember { mutableStateOf(false) }
    var newEmoji by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) tr("Thêm khoản chi", "Add expense") else tr("Sửa khoản chi", "Edit expense")) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { s -> amount = s.filter { it.isDigit() }.take(12); error = null },
                    label = { Text(tr("Số tiền (₫)", "Amount (₫)")) },
                    supportingText = { if (value > 0) Text(vnd(value)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5_000L, 10_000L, 20_000L, 50_000L, 100_000L).forEach { add ->
                        AssistChip(onClick = { amount = (value + add).toString() }, label = { Text("+${shortVnd(add)}") })
                    }
                }
                Text(tr("Loại", "Category"), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cats.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(vn.nhacnho.categoryLabel(c)) })
                    }
                    AssistChip(onClick = { adding = !adding }, label = { Text(tr("＋ Loại mới", "＋ New category")) })
                }
                if (adding) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newEmoji,
                            onValueChange = { newEmoji = it.take(4) },
                            label = { Text("Emoji") },
                            placeholder = { Text("☕") },
                            singleLine = true,
                            modifier = Modifier.width(76.dp),
                        )
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it.take(30) },
                            label = { Text(tr("Tên loại", "Name")) },
                            placeholder = { Text(tr("Cà phê", "Coffee")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    TextButton(onClick = {
                        vn.nhacnho.ExpenseCats.add(ctx, newEmoji, newName)?.let {
                            category = it
                            newEmoji = ""
                            newName = ""
                            adding = false
                        }
                    }, enabled = newName.isNotBlank()) { Text(tr("Thêm loại", "Add category")) }
                }
                if (category in custom.orEmpty()) {
                    TextButton(
                        onClick = {
                            vn.nhacnho.ExpenseCats.remove(ctx, category)
                            if (isNew) category = EXPENSE_CATEGORIES.first()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text(tr("Bỏ loại \"$category\" khỏi danh sách", "Remove \"$category\" from the list")) }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(tr("Ghi chú (vd: cơm trưa, xăng…)", "Note (e.g. lunch, fuel…)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = {
                    val c = Calendar.getInstance().apply { timeInMillis = dayToMillis(day) }
                    android.app.DatePickerDialog(ctx, { _, y, m, d ->
                        c.set(y, m, d)
                        day = dayKey(c.timeInMillis)
                    }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                }, modifier = Modifier.fillMaxWidth()) { Text("📅 " + fmtDate(dayToMillis(day))) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (value <= 0) {
                    error = tr("Nhập số tiền", "Enter an amount")
                    return@TextButton
                }
                onSave(initial.copy(amount = value, category = category, note = note.trim(), day = day))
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
