package vn.nhacnho.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/*
 * Trang trí "mèo pastel" vẽ hoàn toàn bằng code (không dùng ảnh có bản quyền):
 * nền kem → vàng bơ → bạc hà, dấu chân mèo, tim, lấp lánh, và một bé mèo ló đầu ở góc dưới.
 */

private val Cocoa = Color(0xFF4A3530)
private val Blush = Color(0xFFF7A8B0)

/** Nền cả app: gradient pastel + họa tiết mờ + mèo ló đầu ở góc. */
@Composable
fun CatBackground(modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val top = if (dark) Color(0xFF2A2120) else Color(0xFFFFF6E6)
    val mid = if (dark) Color(0xFF2E2523) else Color(0xFFFFF3D6)
    val bottom = if (dark) Color(0xFF243029) else Color(0xFFE9F6E4)
    val ink = if (dark) Color.White.copy(alpha = 0.06f) else Color(0xFFE5737F).copy(alpha = 0.10f)
    val ink2 = if (dark) Color.White.copy(alpha = 0.05f) else Color(0xFF5FA88F).copy(alpha = 0.10f)
    val spark = if (dark) Color(0xFFFFE6A8).copy(alpha = 0.18f) else Color(0xFFFFC94D).copy(alpha = 0.45f)
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(top, mid, bottom)))
        // Họa tiết rải đều theo lưới lệch, cố định (không nhảy khi vẽ lại)
        val step = 92.dp.toPx()
        var row = 0
        var y = step * 0.4f
        while (y < size.height + step) {
            var x = if (row % 2 == 0) step * 0.3f else step * 0.8f
            var col = 0
            while (x < size.width + step) {
                when ((row * 3 + col) % 4) {
                    0 -> drawPaw(Offset(x, y), 9.dp.toPx(), ink, angle = -20f + (col % 3) * 15f)
                    1 -> drawSparkle(Offset(x, y), 7.dp.toPx(), spark)
                    2 -> drawHeart(Offset(x, y), 7.dp.toPx(), ink)
                    else -> drawPaw(Offset(x, y), 7.dp.toPx(), ink2, angle = 25f)
                }
                x += step
                col++
            }
            y += step * 0.85f
            row++
        }
        // Mèo ló đầu ở góc dưới trái
        val r = 34.dp.toPx()
        drawCatHead(
            Offset(r * 1.4f, size.height - r * 0.35f), r,
            fur = if (dark) Color(0xFFEDE0D8) else Color.White,
            patch = Color(0xFFF2B26B), sleepy = true,
        )
        // hai bàn chân bám mép
        drawPawBean(Offset(r * 0.55f, size.height - r * 0.05f), r * 0.32f, if (dark) Color(0xFFEDE0D8) else Color.White)
        drawPawBean(Offset(r * 2.25f, size.height - r * 0.05f), r * 0.32f, if (dark) Color(0xFFEDE0D8) else Color.White)
    }
}

/** Mặt mèo nhỏ (dùng cạnh tiêu đề, màn trống...). */
@Composable
fun CatFace(modifier: Modifier = Modifier, fur: Color = Color.White, patch: Color? = Color(0xFF3E3A39), sleepy: Boolean = false) {
    Canvas(modifier) {
        val r = size.minDimension * 0.36f
        drawCatHead(Offset(size.width / 2, size.height * 0.58f), r, fur, patch, sleepy)
    }
}

/**
 * Nút nổi (thay ExtendedFloatingActionButton): viên thuốc gradient hồng đào → cam, viền trắng,
 * có hai tai mèo nhô lên ở trên. [text] null = nút tròn chỉ có icon.
 */
@Composable
fun CatFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit = {},
    text: (@Composable () -> Unit)? = null,
) {
    val c1 = MaterialTheme.colorScheme.primary
    val c2 = MaterialTheme.colorScheme.tertiary
    Box(modifier.padding(top = 10.dp)) {
        // tai mèo
        Canvas(Modifier.align(Alignment.TopCenter).offset(y = (-9).dp).size(width = 64.dp, height = 14.dp)) {
            val w = size.width
            val h = size.height
            fun ear(cx: Float, flip: Boolean) {
                val p = Path().apply {
                    moveTo(cx - w * 0.16f, h + 2f)
                    lineTo(cx + (if (flip) 0.04f else -0.04f) * w, 0f)
                    lineTo(cx + w * 0.16f, h + 2f)
                    close()
                }
                drawPath(p, c1)
                val q = Path().apply {
                    moveTo(cx - w * 0.08f, h + 2f)
                    lineTo(cx + (if (flip) 0.03f else -0.03f) * w, h * 0.38f)
                    lineTo(cx + w * 0.08f, h + 2f)
                    close()
                }
                drawPath(q, Blush)
            }
            ear(w * 0.2f, false)
            ear(w * 0.8f, true)
        }
        val shape = RoundedCornerShape(50)
        Row(
            Modifier
                .shadow(6.dp, shape, ambientColor = c1, spotColor = c1)
                .clip(shape)
                .background(Brush.horizontalGradient(listOf(c1, c2)))
                .border(2.dp, Color.White.copy(alpha = 0.85f), shape)
                .clickable(role = Role.Button, onClick = onClick)
                .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                .padding(horizontal = if (text != null) 20.dp else 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            CompositionLocalProvider(LocalContentColor provides Color.White) {
                ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)) {
                    icon()
                    text?.invoke()
                }
            }
        }
    }
}

// ------------------------------------------------------------ hình vẽ

/** Đầu mèo tròn mũm mĩm: tai, mắt (hoặc mắt ngủ ^^), má hồng, mũi, miệng ω, ria. */
fun DrawScope.drawCatHead(center: Offset, r: Float, fur: Color, patch: Color?, sleepy: Boolean) {
    val line = r * 0.07f
    // tai
    fun ear(sign: Float) {
        val base = Offset(center.x + sign * r * 0.62f, center.y - r * 0.55f)
        val p = Path().apply {
            moveTo(base.x - sign * r * 0.42f, base.y + r * 0.05f)
            lineTo(base.x + sign * r * 0.18f, base.y - r * 0.62f)
            lineTo(base.x + sign * r * 0.38f, base.y + r * 0.25f)
            close()
        }
        drawPath(p, if (sign > 0 && patch != null) patch else fur)
        drawPath(p, Cocoa, style = Stroke(line))
        val inner = Path().apply {
            moveTo(base.x - sign * r * 0.18f, base.y + r * 0.02f)
            lineTo(base.x + sign * r * 0.14f, base.y - r * 0.38f)
            lineTo(base.x + sign * r * 0.24f, base.y + r * 0.12f)
            close()
        }
        drawPath(inner, Blush)
    }
    ear(-1f)
    ear(1f)
    // đầu
    val headSize = Size(r * 2.2f, r * 1.8f)
    val headTl = Offset(center.x - headSize.width / 2, center.y - headSize.height / 2)
    drawOval(fur, headTl, headSize)
    if (patch != null) {
        drawArc(patch, startAngle = -80f, sweepAngle = 75f, useCenter = true, topLeft = headTl, size = headSize)
    }
    drawOval(Cocoa, headTl, headSize, style = Stroke(line))
    // mắt
    val ey = center.y - r * 0.02f
    val ex = r * 0.45f
    if (sleepy) {
        for (s in listOf(-1f, 1f)) {
            drawArc(
                Cocoa, 200f, 140f, false,
                topLeft = Offset(center.x + s * ex - r * 0.17f, ey - r * 0.05f), size = Size(r * 0.34f, r * 0.22f),
                style = Stroke(line),
            )
        }
    } else {
        for (s in listOf(-1f, 1f)) {
            drawCircle(Cocoa, r * 0.12f, Offset(center.x + s * ex, ey))
            drawCircle(Color.White, r * 0.04f, Offset(center.x + s * ex + r * 0.04f, ey - r * 0.04f))
        }
    }
    // má hồng
    for (s in listOf(-1f, 1f)) drawOval(Blush.copy(alpha = 0.8f), Offset(center.x + s * r * 0.72f - r * 0.16f, ey + r * 0.16f), Size(r * 0.32f, r * 0.18f))
    // mũi + miệng ω
    val ny = ey + r * 0.2f
    val nose = Path().apply {
        moveTo(center.x - r * 0.08f, ny)
        lineTo(center.x + r * 0.08f, ny)
        lineTo(center.x, ny + r * 0.08f)
        close()
    }
    drawPath(nose, Color(0xFFE5737F))
    for (s in listOf(-1f, 1f)) {
        drawArc(
            Cocoa, 0f, 180f, false,
            topLeft = Offset(center.x + (if (s < 0) -r * 0.2f else 0f), ny + r * 0.02f), size = Size(r * 0.2f, r * 0.16f),
            style = Stroke(line * 0.9f),
        )
    }
    // ria
    for (s in listOf(-1f, 1f)) {
        for (k in listOf(-1f, 1f)) {
            drawLine(
                Cocoa,
                Offset(center.x + s * r * 0.95f, ny + k * r * 0.06f),
                Offset(center.x + s * r * 1.35f, ny + k * r * 0.14f),
                strokeWidth = line * 0.8f,
            )
        }
    }
}

/** Bàn chân mèo bám mép: hình hạt đậu trắng viền nâu. */
fun DrawScope.drawPawBean(c: Offset, r: Float, fur: Color) {
    val tl = Offset(c.x - r * 1.2f, c.y - r)
    val s = Size(r * 2.4f, r * 2f)
    drawOval(fur, tl, s)
    drawOval(Cocoa, tl, s, style = Stroke(r * 0.18f))
    for (i in -1..1) drawLine(Cocoa, Offset(c.x + i * r * 0.45f, c.y - r * 0.95f), Offset(c.x + i * r * 0.45f, c.y - r * 0.55f), strokeWidth = r * 0.14f)
}

/** Dấu chân mèo: đệm lớn + 4 ngón. */
fun DrawScope.drawPaw(c: Offset, r: Float, color: Color, angle: Float = 0f) {
    rotate(angle, c) {
        drawOval(color, Offset(c.x - r, c.y - r * 0.2f), Size(r * 2f, r * 1.6f))
        val toes = listOf(-0.95f to -0.45f, -0.35f to -0.95f, 0.35f to -0.95f, 0.95f to -0.45f)
        toes.forEach { (dx, dy) -> drawCircle(color, r * 0.38f, Offset(c.x + dx * r, c.y + dy * r)) }
    }
}

/** Tim nhỏ. */
fun DrawScope.drawHeart(c: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(c.x, c.y + r)
        cubicTo(c.x - r * 1.6f, c.y - r * 0.2f, c.x - r * 0.7f, c.y - r * 1.4f, c.x, c.y - r * 0.5f)
        cubicTo(c.x + r * 0.7f, c.y - r * 1.4f, c.x + r * 1.6f, c.y - r * 0.2f, c.x, c.y + r)
        close()
    }
    drawPath(p, color)
}

/** Ngôi sao lấp lánh 4 cánh. */
fun DrawScope.drawSparkle(c: Offset, r: Float, color: Color) {
    val p = Path()
    for (i in 0 until 8) {
        val rr = if (i % 2 == 0) r else r * 0.28f
        val a = Math.toRadians((i * 45 - 90).toDouble())
        val x = c.x + (rr * cos(a)).toFloat()
        val y = c.y + (rr * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, color)
}
