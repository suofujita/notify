package vn.nhacnho.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.nhacnho.CNode
import vn.nhacnho.Num
import vn.nhacnho.SciCalc
import vn.nhacnho.SciFormat
import vn.nhacnho.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private val CURVE_COLORS = listOf(Color(0xFFE53935), Color(0xFF1E88E5), Color(0xFF43A047))

/** Bỏ tiền tố "y =" / "f(x) =" người dùng hay gõ. */
private fun parseFunction(text: String): CNode? {
    val body = text.substringAfter('=', text).trim()
    if (body.isEmpty()) return null
    return try {
        SciCalc.parse(body)
    } catch (e: Exception) {
        null
    }
}

/** Bước lưới "đẹp" (1, 2, 5 × 10ⁿ) sao cho mỗi ô rộng khoảng ≥ [minPx] điểm ảnh. */
private fun niceStep(scale: Float, minPx: Float = 70f): Double {
    val raw = minPx / scale.toDouble()
    val p = 10.0.pow(floor(log10(raw)))
    return listOf(1.0, 2.0, 5.0, 10.0).map { it * p }.first { it >= raw }
}

/** Tab Đồ thị: vẽ tối đa 3 hàm y = f(x), kéo để di chuyển, chụm 2 ngón để phóng to, chạm để dò giá trị. */
@Composable
fun GraphPanel() {
    val fields = remember {
        mutableStateListOf(TextFieldValue("sin(x)"), TextFieldValue("x^2/4"), TextFieldValue(""))
    }
    var active by remember { mutableStateOf(0) }
    var cx by remember { mutableStateOf(0f) }
    var cy by remember { mutableStateOf(0f) }
    var scale by remember { mutableStateOf(40f) } // điểm ảnh / 1 đơn vị
    var traceX by remember { mutableStateOf<Double?>(null) }
    val nodes = fields.map { parseFunction(it.text) }

    val scheme = MaterialTheme.colorScheme
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 10.sp, color = scheme.onSurfaceVariant)

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Box(
            Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp))
                .background(scheme.surfaceVariant.copy(alpha = 0.35f)),
        ) {
            Canvas(
                Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            val w = size.width
                            val h = size.height
                            val wx = cx + (centroid.x - w / 2f) / scale
                            val wy = cy - (centroid.y - h / 2f) / scale
                            scale = (scale * zoom).coerceIn(2f, 20000f)
                            cx = wx - (centroid.x + pan.x - w / 2f) / scale
                            cy = wy + (centroid.y + pan.y - h / 2f) / scale
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { off ->
                            traceX = (cx + (off.x - size.width / 2f) / scale).toDouble()
                        }
                    },
            ) {
                val w = size.width
                val h = size.height
                fun sx(x: Double) = (w / 2 + (x - cx) * scale).toFloat()
                fun sy(y: Double) = (h / 2 - (y - cy) * scale).toFloat()
                val xMin = cx - w / 2 / scale
                val xMax = cx + w / 2 / scale
                val yMin = cy - h / 2 / scale
                val yMax = cy + h / 2 / scale

                // Lưới + nhãn
                val step = niceStep(scale)
                val gridColor = scheme.outlineVariant.copy(alpha = 0.6f)
                val axisY = sy(0.0).coerceIn(0f, h - 14f)
                val axisX = sx(0.0).coerceIn(0f, w - 30f)
                var k = ceil(xMin / step)
                while (k <= floor(xMax / step)) {
                    val x = k * step
                    val px = sx(x)
                    drawLine(gridColor, Offset(px, 0f), Offset(px, h), 1f)
                    if (abs(k) > 0.5) {
                        drawText(textMeasurer, SciFormat.decimal(x, 6), Offset(px + 2f, axisY + 1f), labelStyle)
                    }
                    k++
                }
                k = ceil(yMin / step)
                while (k <= floor(yMax / step)) {
                    val y = k * step
                    val py = sy(y)
                    drawLine(gridColor, Offset(0f, py), Offset(w, py), 1f)
                    if (abs(k) > 0.5) {
                        drawText(textMeasurer, SciFormat.decimal(y, 6), Offset(axisX + 3f, py + 1f), labelStyle)
                    }
                    k++
                }
                // Trục
                val axisColor = scheme.onSurface.copy(alpha = 0.7f)
                drawLine(axisColor, Offset(0f, sy(0.0)), Offset(w, sy(0.0)), 2f)
                drawLine(axisColor, Offset(sx(0.0), 0f), Offset(sx(0.0), h), 2f)
                drawText(textMeasurer, "O", Offset(sx(0.0) + 3f, sy(0.0) + 1f), labelStyle)

                // Đồ thị: lấy mẫu mỗi 2 điểm ảnh, ngắt nét khi không xác định hoặc nhảy vọt (tiệm cận)
                nodes.forEachIndexed { idx, node ->
                    if (node == null) return@forEachIndexed
                    val path = Path()
                    var started = false
                    var prevPy = 0f
                    var px = 0f
                    while (px <= w) {
                        val x = cx + (px - w / 2) / scale
                        val y = SciCalc.evalReal(node, x.toDouble())
                        if (!y.isFinite()) {
                            started = false
                        } else {
                            val py = sy(y).coerceIn(-h, 2 * h)
                            if (started && abs(py - prevPy) < h) path.lineTo(px, py) else path.moveTo(px, py)
                            started = true
                            prevPy = py
                        }
                        px += 2f
                    }
                    drawPath(path, CURVE_COLORS[idx], style = Stroke(width = 4f))
                }

                // Dò giá trị tại x đã chạm
                traceX?.let { tx ->
                    val px = sx(tx)
                    drawLine(scheme.primary.copy(alpha = 0.6f), Offset(px, 0f), Offset(px, h), 2f)
                    nodes.forEachIndexed { idx, node ->
                        if (node == null) return@forEachIndexed
                        val y = SciCalc.evalReal(node, tx)
                        if (y.isFinite()) drawCircle(CURVE_COLORS[idx], 8f, Offset(px, sy(y)))
                    }
                }
            }
            Row(Modifier.align(Alignment.TopEnd)) {
                TextButton(onClick = { scale = (scale * 1.5f).coerceAtMost(20000f) }) { Text("＋", fontSize = 20.sp) }
                TextButton(onClick = { scale = (scale / 1.5f).coerceAtLeast(2f) }) { Text("－", fontSize = 20.sp) }
                TextButton(onClick = { cx = 0f; cy = 0f; scale = 40f; traceX = null }) { Text("⟲", fontSize = 20.sp) }
            }
        }

        // Giá trị dò được
        traceX?.let { tx ->
            val parts = mutableListOf("x = " + SciFormat.decimal(tx, 6))
            nodes.forEachIndexed { idx, node ->
                if (node != null) parts += "y${idx + 1} = " + SciFormat.decimal(SciCalc.evalReal(node, tx), 6)
            }
            Text(parts.joinToString("   "), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Text(
            tr(
                "Kéo để di chuyển, chụm 2 ngón để phóng to, chạm để xem giá trị. x tính theo radian.",
                "Drag to pan, pinch to zoom, tap to read values. x is in radians.",
            ),
            fontSize = 12.sp,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 2.dp),
        )

        fields.forEachIndexed { idx, v ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(CURVE_COLORS[idx]))
                OutlinedTextField(
                    value = v,
                    onValueChange = { fields[idx] = it; active = idx },
                    label = { Text("y${idx + 1} =") },
                    singleLine = true,
                    isError = v.text.isNotBlank() && nodes[idx] == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.weight(1f).padding(start = 8.dp, bottom = 2.dp),
                )
                TextButton(onClick = { fields[idx] = TextFieldValue(""); active = idx }) { Text("✕") }
            }
        }
        // Chèn nhanh ký hiệu vào ô đang sửa
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("x", "^", "(", ")", "π", "√(", "sin(", "cos(", "tan(", "ln(", "abs(", "e^(").forEach { s ->
                AssistChip(onClick = {
                    val cur = fields[active]
                    val st = cur.selection.min
                    val en = cur.selection.max
                    val text = cur.text.substring(0, st) + s + cur.text.substring(en)
                    fields[active] = TextFieldValue(text, TextRange(st + s.length))
                }, label = { Text(s) })
            }
        }
    }
}

private fun gcdInt(a: Int, b: Int): Int = if (b == 0) a else gcdInt(b, a % b)

/** Tab Lissajous: chọn giữa mẫu x = sin(a·t + δ), y = sin(b·t) và tự nhập x(t), y(t). */
@Composable
fun LissajousPanel() {
    var custom by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(selected = !custom, onClick = { custom = false }, label = { Text(tr("〰 Mẫu sin", "〰 Sine preset")) })
            FilterChip(selected = custom, onClick = { custom = true }, label = { Text(tr("✏️ Tự nhập x(t), y(t)", "✏️ Custom x(t), y(t)")) })
        }
        if (custom) ParametricPanel() else SinePanel()
    }
}

/** Mẫu có sẵn cho đường cong tham số: tên, x(t), y(t), t chạy tới k·π. */
private fun paramPresets() = listOf(
    Triple("Lissajous 3:2", "sin(3t + π/2)", "sin(2t)") to 2,
    Triple("Lissajous 5:4", "sin(5t)", "sin(4t + π/4)") to 2,
    Triple(tr("Trái tim", "Heart"), "16sin(t)^3", "13cos(t) − 5cos(2t) − 2cos(3t) − cos(4t)") to 2,
    Triple(tr("Hoa hồng", "Rose"), "cos(4t)cos(t)", "cos(4t)sin(t)") to 2,
    Triple(tr("Xoắn ốc", "Spiral"), "t cos(t)", "t sin(t)") to 10,
    Triple("Epicycloid", "5cos(t) − cos(5t)", "5sin(t) − sin(5t)") to 2,
)

/** Đường cong tham số tự nhập: x = f(t), y = g(t), t từ 0 tới t_max; tự co giãn cho vừa khung. */
@Composable
private fun ParametricPanel() {
    var xText by rememberSaveable { mutableStateOf("sin(3t + π/2)") }
    var yText by rememberSaveable { mutableStateOf("sin(2t)") }
    var tPi by rememberSaveable { mutableStateOf(2) } // t chạy tới tPi·π
    val scheme = MaterialTheme.colorScheme
    val xn = remember(xText) { parseFunction(xText) }
    val yn = remember(yText) { parseFunction(yText) }
    val pts = remember(xn, yn, tPi) {
        if (xn == null || yn == null) emptyList()
        else {
            val n = 3000
            val tMax = tPi * PI
            List(n + 1) { j -> val t = tMax * j / n; SciCalc.evalRealT(xn, t) to SciCalc.evalRealT(yn, t) }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1f).padding(vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(scheme.surfaceVariant.copy(alpha = 0.35f)),
        ) {
            val ok = pts.filter { it.first.isFinite() && it.second.isFinite() }
            if (ok.size < 2) return@Canvas
            val minX = ok.minOf { it.first }; val maxX = ok.maxOf { it.first }
            val minY = ok.minOf { it.second }; val maxY = ok.maxOf { it.second }
            val span = maxOf(maxX - minX, maxY - minY, 1e-9)
            val r = size.minDimension * 0.44f
            val scale = (2 * r / span).toFloat()
            val cx = ((minX + maxX) / 2).toFloat()
            val cy = ((minY + maxY) / 2).toFloat()
            val c = Offset(size.width / 2f, size.height / 2f)
            // trục toạ độ nếu gốc nằm trong khung
            val ox = c.x - cx * scale
            val oy = c.y + cy * scale
            val axis = scheme.outlineVariant
            if (ox in 0f..size.width) drawLine(axis, Offset(ox, 0f), Offset(ox, size.height), 1.5f)
            if (oy in 0f..size.height) drawLine(axis, Offset(0f, oy), Offset(size.width, oy), 1.5f)
            val path = Path()
            var pen = false
            for ((x, y) in pts) {
                if (!x.isFinite() || !y.isFinite()) { pen = false; continue }
                val px = c.x + (x.toFloat() - cx) * scale
                val py = c.y - (y.toFloat() - cy) * scale
                if (pen) path.lineTo(px, py) else path.moveTo(px, py)
                pen = true
            }
            drawPath(path, scheme.primary, style = Stroke(width = 4f))
        }
        OutlinedTextField(
            xText, { xText = it },
            label = { Text("x(t) =") },
            isError = xn == null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            yText, { yText = it },
            label = { Text("y(t) =") },
            isError = yn == null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
        Text(
            tr(
                "Dùng biến t; có sin cos tan, √, ^, ³, π, e, ln, log... Ví dụ: 2sin(3t), cos(t)^3, t cos(t)",
                "Use variable t; sin cos tan, √, ^, ³, π, e, ln, log... e.g. 2sin(3t), cos(t)^3, t cos(t)",
            ),
            fontSize = 12.sp,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(tr("t chạy từ 0 tới", "t goes from 0 to") + " ${tPi}π", fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1, 2, 4, 6, 10, 20).forEach { k -> FilterChip(selected = tPi == k, onClick = { tPi = k }, label = { Text("${k}π") }) }
        }
        Text(tr("Mẫu", "Presets"), fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            paramPresets().forEach { (p, k) ->
                AssistChip(onClick = { xText = p.second; yText = p.third; tPi = k }, label = { Text(p.first) })
            }
        }
    }
}

/** Mẫu x = sin(a·t + δ), y = sin(b·t) với thanh trượt. */
@Composable
private fun SinePanel() {
    var a by rememberSaveable { mutableStateOf(3) }
    var b by rememberSaveable { mutableStateOf(2) }
    var phase by rememberSaveable { mutableStateOf(90f) } // độ
    var animate by rememberSaveable { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    LaunchedEffect(animate) {
        var last = 0L
        while (animate) {
            withFrameNanos { now ->
                if (last != 0L) phase = (phase + (now - last) / 1e9f * 30f) % 360f // 30°/giây
                last = now
            }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1f).padding(vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(scheme.surfaceVariant.copy(alpha = 0.35f)),
        ) {
            val half = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = half * 0.88f
            val axis = scheme.outlineVariant
            drawLine(axis, Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1.5f)
            drawLine(axis, Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1.5f)
            drawRect(axis, Offset(c.x - r, c.y - r), androidx.compose.ui.geometry.Size(2 * r, 2 * r), style = Stroke(1f))

            val d = phase * PI / 180
            val n = 2400
            val path = Path()
            for (j in 0..n) {
                val t = 2 * PI * j / n
                val x = c.x + r * sin(a * t + d).toFloat()
                val y = c.y - r * sin(b * t).toFloat()
                if (j == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, scheme.primary, style = Stroke(width = 4f))
        }

        val g = gcdInt(a, b)
        val phaseRad = SciFormat.format(Num.real(phase * PI / 180), true)
        Text(
            "x = sin(${a}t + δ),  y = sin(${b}t)",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            tr("Tỉ số tần số", "Frequency ratio") + " a : b = ${a / g} : ${b / g}    δ = ${phase.roundToInt()}° = $phaseRad",
            fontSize = 14.sp,
            color = scheme.onSurfaceVariant,
        )

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(1 to 1, 1 to 2, 1 to 3, 2 to 3, 3 to 4, 3 to 5, 4 to 5, 5 to 6).forEach { (pa, pb) ->
                FilterChip(
                    selected = a == pa && b == pb,
                    onClick = { a = pa; b = pb },
                    label = { Text("$pa:$pb") },
                )
            }
        }

        Text("a = $a", fontSize = 14.sp)
        Slider(value = a.toFloat(), onValueChange = { a = it.roundToInt() }, valueRange = 1f..12f, steps = 10)
        Text("b = $b", fontSize = 14.sp)
        Slider(value = b.toFloat(), onValueChange = { b = it.roundToInt() }, valueRange = 1f..12f, steps = 10)
        Text(tr("Độ lệch pha", "Phase shift") + " δ = ${phase.roundToInt()}°", fontSize = 14.sp)
        Slider(
            value = phase,
            onValueChange = { phase = (it / 15f).roundToInt() * 15f },
            valueRange = 0f..360f,
            steps = 23,
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
            Text(tr("Chạy pha (δ tăng dần)", "Animate phase (δ increases)"), modifier = Modifier.weight(1f))
            Switch(checked = animate, onCheckedChange = { animate = it })
        }
    }
}
