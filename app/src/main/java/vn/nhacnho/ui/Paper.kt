package vn.nhacnho.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import vn.nhacnho.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Giao diện "giấy note" cho các form: nền giấy kem, băng dính washi ở trên,
 * dòng kẻ như vở cho ghi chú. Vẽ bằng code nên đẹp ở mọi kích thước, cả chế độ tối.
 */
enum class PaperStyle(
    val paper: Color,
    val tape: Color,
    val accent: Color,
    val lines: Color?,
    @DrawableRes val tapeImg: Int,
    @DrawableRes val sticker: Int,
) {
    /** Sự kiện / nhắc nhở / báo thức: giấy kem, băng dính hồng chấm bi + thỏ (ảnh giấy note có thỏ). */
    STICKY(Color(0xFFFFF8EC), Color(0xFFE8A0A8), Color(0xFFC75B6B), null, R.drawable.deco_tape_pink, R.drawable.deco_bunny),

    /** Ghi chú ngày: giấy kẻ dòng hồng nhạt, băng dính xanh + ngôi sao (ảnh giấy kẻ dòng). */
    LINED(Color(0xFFFFFBF3), Color(0xFF9EC3D6), Color(0xFF4F86A6), Color(0xFFF3C6CC), R.drawable.deco_tape_blue, R.drawable.deco_star),
}

/** Bảng màu sáng cho phần trong form (chữ đậm trên giấy sáng, kể cả khi máy đang để chế độ tối). */
@Composable
fun PaperTheme(style: PaperStyle, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = style.accent,
            onPrimary = Color.White,
            primaryContainer = style.tape.copy(alpha = 0.35f),
            onPrimaryContainer = Color(0xFF3E2723),
            secondaryContainer = style.tape.copy(alpha = 0.45f),
            onSecondaryContainer = Color(0xFF3E2723),
            surface = style.paper,
            onSurface = Color(0xFF3E2723),
            onSurfaceVariant = Color(0xFF7A625C),
            surfaceVariant = Color(0xFFF1E6DA),
            surfaceContainerHigh = style.paper,
            surfaceContainerHighest = Color(0xFFF4EBDF),
            outline = style.tape,
            outlineVariant = style.tape.copy(alpha = 0.5f),
            error = Color(0xFFC62828),
            errorContainer = Color(0xFFFFDAD6),
        ),
        content = content,
    )
}

/** Dải băng dính washi hơi nghiêng, mép răng cưa, chấm bi trắng. */
@Composable
fun WashiTape(color: Color, modifier: Modifier = Modifier, width: Dp = 110.dp, angle: Float = -4f) {
    Canvas(modifier.width(width).height(26.dp).rotate(angle)) {
        val tooth = 4.dp.toPx()
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            // mép phải răng cưa
            var y = 0f
            var out = true
            while (y < size.height) {
                y = (y + tooth).coerceAtMost(size.height)
                lineTo(size.width - if (out) tooth else 0f, y)
                out = !out
            }
            lineTo(0f, size.height)
            // mép trái răng cưa
            y = size.height
            out = true
            while (y > 0f) {
                y = (y - tooth).coerceAtLeast(0f)
                lineTo(if (out) tooth else 0f, y)
                out = !out
            }
            close()
        }
        drawPath(path, color.copy(alpha = 0.85f))
        val r = 2.2.dp.toPx()
        val step = 12.dp.toPx()
        var x = step / 2 + tooth
        var row = 0
        while (x < size.width - tooth) {
            drawCircle(Color.White.copy(alpha = 0.8f), r, Offset(x, if (row % 2 == 0) size.height * 0.33f else size.height * 0.7f))
            x += step / 2
            row++
        }
    }
}

/** Nền giấy kẻ dòng + lề đỏ bên trái, như trang vở. */
fun Modifier.linedPaper(line: Color, spacing: Dp = 28.dp, margin: Dp = 18.dp): Modifier = drawBehind {
    val gap = spacing.toPx()
    var y = gap
    while (y < size.height) {
        drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        y += gap
    }
    val mx = margin.toPx()
    drawLine(line.copy(alpha = 1f), Offset(mx, 0f), Offset(mx, size.height), strokeWidth = 1.5.dp.toPx())
}

/** Ngôi sao nhỏ trang trí góc. */
@Composable
fun DoodleStar(color: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier.width(size).height(size)) {
        val cx = this.size.width / 2
        val cy = this.size.height / 2
        val ro = this.size.minDimension / 2
        val ri = ro * 0.45f
        val p = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) ro else ri
            val a = Math.toRadians((i * 36 - 90).toDouble())
            val x = cx + (r * Math.cos(a)).toFloat()
            val y = cy + (r * Math.sin(a)).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        drawPath(p, color.copy(alpha = 0.55f))
        drawPath(p, Color(0xFF3E2723), style = Stroke(width = 1.2.dp.toPx()))
    }
}

/** Màu ô nhập trên giấy: nền trắng mờ, viền theo màu băng dính. */
@Composable
fun paperFieldColors(style: PaperStyle): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color.White.copy(alpha = 0.7f),
    unfocusedContainerColor = Color.White.copy(alpha = 0.55f),
    focusedBorderColor = style.accent,
    unfocusedBorderColor = style.tape,
)

/** Hộp thoại kiểu giấy note: băng dính ở trên, tiêu đề có emoji, nền giấy. */
@Composable
fun PaperDialog(
    style: PaperStyle,
    emoji: String,
    title: String,
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    PaperTheme(style) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            containerColor = style.paper,
            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 6.dp),
            title = {
                Column(Modifier.fillMaxWidth()) {
                    Image(
                        painterResource(style.tapeImg), null,
                        Modifier.align(Alignment.CenterHorizontally).padding(bottom = 6.dp).height(if (style == PaperStyle.LINED) 44.dp else 28.dp),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(emoji, fontSize = 26.sp, modifier = Modifier.padding(end = 8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, fontWeight = FontWeight.SemiBold, color = style.accent)
                            if (subtitle != null) {
                                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Image(painterResource(style.sticker), null, Modifier.size(34.dp))
                    }
                }
            },
            text = {
                Box(
                    if (style.lines != null) Modifier.fillMaxWidth().linedPaper(style.lines.copy(alpha = 0.6f))
                    else Modifier.fillMaxWidth(),
                ) { content() }
            },
            confirmButton = confirmButton,
            dismissButton = dismissButton,
        )
    }
}

/** Khoảng cách chuẩn giữa các ô trong form giấy. */
val PaperGap: Arrangement.Vertical = Arrangement.spacedBy(12.dp)
