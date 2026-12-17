package vn.nhacnho.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Bảng màu "mèo pastel": kem bơ, hồng đào, xanh bạc hà, viền nâu cacao.
 * Không dùng màu theo hình nền (Material You) nữa để app luôn tươi, không bị xám đơn điệu.
 */
private val CatLight = lightColorScheme(
    primary = Color(0xFFE5737F),            // hồng đào (nút chính)
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9DC),
    onPrimaryContainer = Color(0xFF5A2A30),
    secondary = Color(0xFF5FA88F),          // xanh bạc hà
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F0E4),
    onSecondaryContainer = Color(0xFF1F4A3C),
    tertiary = Color(0xFFE59A3C),           // cam bí ngô
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE3C2),
    onTertiaryContainer = Color(0xFF5A3A10),
    background = Color(0xFFFFF8EC),
    onBackground = Color(0xFF3E2C28),
    surface = Color(0xFFFFF8EC),
    onSurface = Color(0xFF3E2C28),
    surfaceVariant = Color(0xFFF6E7DA),
    onSurfaceVariant = Color(0xFF7A625C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFAF2),
    surfaceContainer = Color(0xFFFFF4E6),
    surfaceContainerHigh = Color(0xFFFFF1E2),
    surfaceContainerHighest = Color(0xFFFFFDF8), // nền thẻ (Card)
    outline = Color(0xFFD9B8A8),
    outlineVariant = Color(0xFFEEDCCF),
    error = Color(0xFFC62828),
    errorContainer = Color(0xFFFFDAD6),
)

private val CatDark = darkColorScheme(
    primary = Color(0xFFFFB1B8),
    onPrimary = Color(0xFF561D25),
    primaryContainer = Color(0xFF73333C),
    onPrimaryContainer = Color(0xFFFFD9DC),
    secondary = Color(0xFF9AD8C0),
    onSecondary = Color(0xFF0E3A2C),
    secondaryContainer = Color(0xFF2B5446),
    onSecondaryContainer = Color(0xFFD5F0E4),
    tertiary = Color(0xFFFFC88A),
    tertiaryContainer = Color(0xFF6A4718),
    onTertiaryContainer = Color(0xFFFFE3C2),
    background = Color(0xFF2A2120),
    onBackground = Color(0xFFF3E3DA),
    surface = Color(0xFF2A2120),
    onSurface = Color(0xFFF3E3DA),
    surfaceVariant = Color(0xFF4A3B37),
    onSurfaceVariant = Color(0xFFD9C2B8),
    surfaceContainerLowest = Color(0xFF221A19),
    surfaceContainerLow = Color(0xFF2F2524),
    surfaceContainer = Color(0xFF342A28),
    surfaceContainerHigh = Color(0xFF3B302E),
    surfaceContainerHighest = Color(0xFF423634),
    outline = Color(0xFF9C8379),
    outlineVariant = Color(0xFF5A4A45),
)

/** Bo góc tròn trịa hơn cho thẻ, hộp thoại, nút. */
private val CatShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun NhacNhoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) CatDark else CatLight,
        shapes = CatShapes,
        content = content,
    )
}
