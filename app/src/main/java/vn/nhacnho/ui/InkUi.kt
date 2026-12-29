package vn.nhacnho.ui

import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.motionEventSpy
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.nhacnho.Ink
import vn.nhacnho.InkStroke
import vn.nhacnho.tr
import kotlin.math.hypot

enum class InkTool { PEN, HIGHLIGHT, ERASER }

private val INK_COLORS = listOf(0xFF212121, 0xFF1565C0, 0xFFD32F2F, 0xFF2E7D32, 0xFF7B1FA2)
private val INK_HL_COLORS = listOf(0xFFFFEB3B, 0xFF80DEEA, 0xFFF48FB1, 0xFFA5D6A7)
private val INK_WIDTHS = listOf(0.004f, 0.007f, 0.012f)
private const val INK_HL_WIDTH = 0.04f
private const val ERASE_RADIUS = 0.018f

/** Nét viết + công cụ đang chọn + hoàn tác, của một ghi chú đang mở. */
class InkState(fingerDraws: Boolean) {
    var strokes by mutableStateOf<List<InkStroke>>(emptyList())
        private set
    var tool by mutableStateOf(InkTool.PEN)
    var penColor by mutableIntStateOf(INK_COLORS[0].toInt())
    var hlColor by mutableIntStateOf(INK_HL_COLORS[0].toInt())
    var penWidth by mutableStateOf(INK_WIDTHS[1])
    var fingerDraws by mutableStateOf(fingerDraws)
    private var undo by mutableStateOf<List<List<InkStroke>>>(emptyList())
    private var redo by mutableStateOf<List<List<InkStroke>>>(emptyList())

    val canUndo get() = undo.isNotEmpty()
    val canRedo get() = redo.isNotEmpty()

    fun load(list: List<InkStroke>) { strokes = list }

    fun change(list: List<InkStroke>) {
        undo = (undo + listOf(strokes)).takeLast(100)
        redo = emptyList()
        strokes = list
    }

    fun undo() {
        val prev = undo.lastOrNull() ?: return
        redo = redo + listOf(strokes)
        undo = undo.dropLast(1)
        strokes = prev
    }

    fun redo() {
        val next = redo.lastOrNull() ?: return
        undo = undo + listOf(strokes)
        redo = redo.dropLast(1)
        strokes = next
    }

    /** Khi đang tẩy: bỏ nét ngay trên màn hình; cả lần tẩy là một bước hoàn tác. */
    internal fun eraseLive(list: List<InkStroke>) { strokes = list }
    internal fun commitErase(before: List<InkStroke>) {
        if (before.size == strokes.size) return
        undo = (undo + listOf(before)).takeLast(100)
        redo = emptyList()
    }
}

// ---- Vẽ ----

private class InkPart(val path: Path, val width: Float)

/** Độ dày thay đổi theo lực ấn: chia 8 mức, mỗi đoạn cùng mức gộp thành một Path cho nhẹ. */
private fun widthFactor(p: Float) = 0.4f + 1.2f * ((p.coerceIn(0f, 1f) * 8).toInt() / 8f)

private fun partsOf(s: InkStroke, w: Float): List<InkPart> {
    val n = s.size
    if (n == 0) return emptyList()
    if (n == 1) {
        // Một chấm (dấu chấm, dấu i): đoạn rất ngắn, đầu tròn
        val path = Path().apply { moveTo(s.x(0) * w, s.y(0) * w); lineTo(s.x(0) * w + 0.1f, s.y(0) * w) }
        return listOf(InkPart(path, s.width * w * if (s.highlight) 1f else widthFactor(s.p(0))))
    }
    val out = ArrayList<InkPart>()
    var path: Path? = null
    var factor = -1f
    var px = s.x(0) * w
    var py = s.y(0) * w
    // Cong mềm: đi qua trung điểm các đoạn, điểm bút là điểm điều khiển
    for (i in 1..n) {
        val last = i == n
        val cx = s.x(i - 1) * w
        val cy = s.y(i - 1) * w
        val ex = if (last) cx else (cx + s.x(i) * w) / 2
        val ey = if (last) cy else (cy + s.y(i) * w) / 2
        val f = if (s.highlight) 1f else widthFactor(s.p(i - 1))
        if (path == null || f != factor) {
            path = Path().apply { moveTo(px, py) }
            factor = f
            out += InkPart(path, s.width * w * f)
        }
        path.quadraticTo(cx, cy, ex, ey)
        px = ex
        py = ey
    }
    return out
}

private fun DrawScope.drawInk(s: InkStroke, parts: List<InkPart>) {
    val color = if (s.highlight) Color(s.color).copy(alpha = 0.45f) else Color(s.color)
    parts.forEach { drawPath(it.path, color, style = Stroke(it.width, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
}

/** Các nét đã viết. Path được nhớ lại theo từng nét nên thêm nét mới không phải dựng lại tất cả. */
@Composable
private fun InkLayer(strokes: List<InkStroke>, modifier: Modifier) {
    val cache = remember { java.util.IdentityHashMap<InkStroke, List<InkPart>>() }
    val cachedWidth = remember { floatArrayOf(0f) }
    Canvas(modifier.graphicsLayer()) {
        if (cachedWidth[0] != size.width) { cache.clear(); cachedWidth[0] = size.width }
        // Tô sáng nằm dưới chữ
        strokes.forEach { if (it.highlight) drawInk(it, cache.getOrPut(it) { partsOf(it, size.width) }) }
        strokes.forEach { if (!it.highlight) drawInk(it, cache.getOrPut(it) { partsOf(it, size.width) }) }
    }
}

/** Ảnh thu nhỏ chữ viết tay trong danh sách ghi chú. */
@Composable
fun InkPreview(path: String, modifier: Modifier = Modifier, maxHeight: Dp = 240.dp) {
    val strokes by produceState<List<InkStroke>?>(null, path) {
        value = withContext(Dispatchers.IO) { Ink.load(path) } ?: emptyList()
    }
    val list = strokes ?: return
    if (list.isEmpty()) return
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val h = (maxWidth * (list.maxOf { it.bottom } + 0.03f)).coerceAtMost(maxHeight)
        InkLayer(list, Modifier.fillMaxWidth().height(h).clipToBounds())
    }
}

// ---- Trang viết ----

/**
 * Trang viết tay. Bút cảm ứng (stylus) chạm vào là viết ngay; ngón tay chỉ viết khi [writing] và bật "Ngón tay".
 * Đang viết bằng ngón tay thì hai ngón để cuộn ([onPan]). Đầu tẩy / nút trên thân bút = tẩy.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun InkSheet(
    state: InkState,
    writing: Boolean,
    enabled: Boolean,
    onStartWriting: () -> Unit,
    onPenDetected: () -> Unit,
    onPan: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = PaperStyle.LINED
    val isWriting by rememberUpdatedState(writing)
    val isEnabled by rememberUpdatedState(enabled)
    val startWriting by rememberUpdatedState(onStartWriting)
    val penDetected by rememberUpdatedState(onPenDetected)
    val pan by rememberUpdatedState(onPan)

    val current = remember { ArrayList<Float>() }
    var tick by remember { mutableIntStateOf(0) }
    var eraserAt by remember { mutableStateOf<Offset?>(null) }
    val sideButton = remember { booleanArrayOf(false) }
    val density = LocalDensity.current

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val contentBottom = maxWidth * (state.strokes.maxOfOrNull { it.bottom } ?: 0f)
        // Luôn chừa giấy trắng ở dưới để viết tiếp
        val height = maxOf(if (writing) 560.dp else 240.dp, contentBottom + if (writing) 280.dp else 48.dp)
        val lineGap = maxWidth / 11
        Box(
            Modifier.fillMaxWidth().height(height)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.75f))
                .border(if (writing) 2.dp else 1.dp, if (writing) style.accent else style.tape, RoundedCornerShape(12.dp))
                .semantics { contentDescription = tr("Trang viết tay", "Handwriting page") }
                .motionEventSpy { e ->
                    sideButton[0] = e.buttonState and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY) != 0
                }
                .pointerInput(state) {
                    val minStep = with(density) { 1.dp.toPx() }
                    awaitPointerEventScope {
                        var active: PointerId? = null
                        var activeIsPen = false
                        var erasing = false
                        var panning = false
                        var tapStart: Offset? = null
                        var before: List<InkStroke> = emptyList()

                        fun add(o: Offset, pressure: Float, force: Boolean = false) {
                            val w = size.width.toFloat()
                            val x = o.x.coerceIn(0f, w) / w
                            val y = o.y.coerceIn(0f, size.height.toFloat()) / w
                            val n = current.size
                            if (!force && n >= 3 && hypot(x - current[n - 3], y - current[n - 2]) * w < minStep) return
                            current.add(x); current.add(y)
                            current.add(if (activeIsPen) pressure.coerceIn(0f, 1f) else 0.5f)
                            tick++
                        }

                        fun erase(o: Offset) {
                            val w = size.width.toFloat()
                            eraserAt = o
                            val left = state.strokes.filter { it.distanceTo(o.x / w, o.y / w) > ERASE_RADIUS }
                            if (left.size != state.strokes.size) state.eraseLive(left)
                        }

                        fun finish(keep: Boolean) {
                            if (erasing) {
                                if (!keep) state.eraseLive(before) else state.commitErase(before)
                            } else if (keep && current.size >= 3) {
                                val hl = state.tool == InkTool.HIGHLIGHT
                                state.change(
                                    state.strokes + InkStroke(
                                        color = if (hl) state.hlColor else state.penColor,
                                        width = if (hl) INK_HL_WIDTH else state.penWidth,
                                        highlight = hl,
                                        points = current.toList(),
                                    ),
                                )
                            }
                            current.clear()
                            tick++
                            eraserAt = null
                            erasing = false
                            active = null
                        }

                        fun begin(c: PointerInputChange, pen: Boolean) {
                            active = c.id
                            activeIsPen = pen
                            before = state.strokes
                            erasing = state.tool == InkTool.ERASER || c.type == PointerType.Eraser || (pen && sideButton[0])
                            current.clear()
                            if (erasing) erase(c.position) else add(c.position, c.pressure)
                            c.consume()
                        }

                        try {
                            while (true) {
                                val ev = awaitPointerEvent()
                                val fingers = ev.changes.filter { it.type == PointerType.Touch && it.pressed }

                                ev.changes.forEach { c ->
                                    if (!isEnabled || !c.changedToDownIgnoreConsumed()) return@forEach
                                    val pen = c.type == PointerType.Stylus || c.type == PointerType.Eraser
                                    if (pen) {
                                        // Bút thật luôn được ưu tiên, bỏ nét do tì tay
                                        if (active != null) finish(keep = false)
                                        panning = false
                                        tapStart = null
                                        penDetected()
                                        if (!isWriting) startWriting()
                                        begin(c, pen = true)
                                    } else if (!isWriting) {
                                        tapStart = if (fingers.size == 1) c.position else null
                                    } else if (state.fingerDraws && !(active != null && activeIsPen)) {
                                        if (fingers.size == 1 && !panning) {
                                            begin(c, pen = false)
                                        } else {
                                            // Ngón thứ hai: chuyển sang cuộn trang
                                            if (active != null) finish(keep = false)
                                            panning = true
                                        }
                                    }
                                }

                                val a = ev.changes.firstOrNull { it.id == active }
                                if (a != null && !a.changedToDownIgnoreConsumed()) {
                                    if (a.pressed) {
                                        a.historical.forEach { if (erasing) erase(it.position) else add(it.position, a.pressure) }
                                        if (erasing) erase(a.position) else add(a.position, a.pressure)
                                        a.consume()
                                    } else {
                                        // Hệ thống huỷ cử chỉ (vd nhận ra lòng bàn tay) thì sự kiện nhấc lên đã bị "consume" sẵn
                                        val cancelled = a.isConsumed
                                        a.consume()
                                        finish(keep = !cancelled)
                                    }
                                }

                                if (panning) {
                                    val moved = ev.changes.filter { it.type == PointerType.Touch && it.pressed && it.previousPressed }
                                    if (moved.isNotEmpty() && ev.type == PointerEventType.Move) {
                                        pan(moved.map { it.position.y - it.previousPosition.y }.average().toFloat())
                                    }
                                    ev.changes.forEach { it.consume() }
                                    if (fingers.isEmpty()) panning = false
                                }

                                // Chưa ở chế độ viết: chạm một cái bằng ngón tay để bắt đầu (kéo thì vẫn là cuộn trang)
                                tapStart?.let { t ->
                                    val c = ev.changes.first()
                                    if (c.isConsumed || (c.position - t).getDistance() > viewConfiguration.touchSlop) tapStart = null
                                    else if (!c.pressed) { tapStart = null; c.consume(); startWriting() }
                                }
                            }
                        } finally {
                            if (active != null) finish(keep = false)
                        }
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val gap = lineGap.toPx()
                var y = gap
                while (y < size.height) {
                    drawLine(style.lines!!.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    y += gap
                }
            }
            if (state.strokes.isEmpty() && !writing) {
                Text(
                    tr("✍️ Viết tay: chạm bút vào đây để viết", "✍️ Handwriting: touch here with a pen to write"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.Center).padding(16.dp),
                )
            }
            InkLayer(state.strokes, Modifier.fillMaxSize())
            Canvas(Modifier.fillMaxSize()) {
                tick // đọc để vẽ lại khi có điểm mới
                if (current.isNotEmpty()) {
                    val hl = state.tool == InkTool.HIGHLIGHT
                    val s = InkStroke(
                        if (hl) state.hlColor else state.penColor, if (hl) INK_HL_WIDTH else state.penWidth, hl, current.toList(),
                    )
                    drawInk(s, partsOf(s, size.width))
                }
                eraserAt?.let {
                    drawCircle(Color.Gray.copy(alpha = 0.25f), ERASE_RADIUS * size.width, it)
                    drawCircle(Color.Gray, ERASE_RADIUS * size.width, it, style = Stroke(1.dp.toPx()))
                }
            }
        }
    }
}

/** Thanh công cụ khi đang viết tay: bút, tô sáng, tẩy, màu, độ dày, hoàn tác, viết bằng ngón tay. */
@Composable
fun InkToolbar(state: InkState, onFingerDraws: (Boolean) -> Unit, onDone: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(state.tool == InkTool.PEN, { state.tool = InkTool.PEN }, { Text(tr("✏️ Bút", "✏️ Pen")) })
            FilterChip(state.tool == InkTool.HIGHLIGHT, { state.tool = InkTool.HIGHLIGHT }, { Text(tr("🖍 Tô sáng", "🖍 Highlight")) })
            FilterChip(state.tool == InkTool.ERASER, { state.tool = InkTool.ERASER }, { Text(tr("🧽 Tẩy", "🧽 Eraser")) })
            FilterChip(state.fingerDraws, { onFingerDraws(!state.fingerDraws) }, { Text(tr("👆 Ngón tay", "👆 Finger")) })
        }
        TextButton(onClick = onDone) { Text(tr("Xong", "Done")) }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            if (state.tool != InkTool.ERASER) {
                val hl = state.tool == InkTool.HIGHLIGHT
                (if (hl) INK_HL_COLORS else INK_COLORS).forEach { c ->
                    val on = c.toInt() == if (hl) state.hlColor else state.penColor
                    Box(
                        Modifier.size(36.dp).clip(CircleShape)
                            .clickable { if (hl) state.hlColor = c.toInt() else state.penColor = c.toInt() }
                            .padding(6.dp)
                            .border(if (on) 3.dp else 0.dp, if (on) accent else Color.Transparent, CircleShape)
                            .padding(5.dp).background(Color(c), CircleShape),
                    )
                }
                if (!hl) INK_WIDTHS.forEachIndexed { i, v ->
                    val on = v == state.penWidth
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).clickable { state.penWidth = v }
                            .padding(4.dp).background(if (on) accent.copy(alpha = 0.25f) else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Box(Modifier.size((5 + i * 5).dp).background(Color(state.penColor), CircleShape)) }
                }
            } else {
                Text(tr("Chạm hoặc quét lên nét để tẩy", "Touch or swipe over a stroke to erase"), style = MaterialTheme.typography.bodySmall)
            }
        }
        IconButton(onClick = { state.undo() }, enabled = state.canUndo, modifier = Modifier.size(40.dp)) { Text("↶", style = MaterialTheme.typography.titleLarge) }
        IconButton(onClick = { state.redo() }, enabled = state.canRedo, modifier = Modifier.size(40.dp)) { Text("↷", style = MaterialTheme.typography.titleLarge) }
    }
}
