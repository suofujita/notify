package vn.nhacnho.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.nhacnho.AlarmScheduler
import vn.nhacnho.ItemType
import vn.nhacnho.Media
import vn.nhacnho.Repo
import vn.nhacnho.dayKey
import vn.nhacnho.vnd
import java.util.Calendar

private val MEOWS = listOf(
    "Meo~ 🐾", "Meooo!", "Hôm nay cố lên nha!", "Cho tui ăn đi 🐟",
    "Uống nước chưa đó?", "Học bài chưa?", "Nhớ ghi chú lại nha 📒", "Purrr… 😽",
    "Đừng tiêu hoang nha 💸", "Ngủ sớm đi!",
)

private fun prefs(ctx: Context) = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

@Composable
fun HomeScreen(onOpen: (Section) -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val items by repo.items.collectAsState()
    val tasks by repo.tasks.collectAsState()
    val notes by repo.notes.collectAsState()
    val expenses by repo.expenses.collectAsState()
    val recs by repo.recordings.collectAsState()
    val drl by repo.drlTerms.collectAsState()

    var catPhoto by remember { mutableStateOf(prefs(ctx).getString("cat_photo", "").orEmpty()) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            Media.importImage(ctx, uri)?.let { path ->
                Media.delete(listOf(catPhoto))
                catPhoto = path
                prefs(ctx).edit().putString("cat_photo", path).apply()
            }
        }
    }

    val now = System.currentTimeMillis()
    val today = dayKey(now)
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 5..10 -> "Chào buổi sáng ☀️"
        in 11..13 -> "Chào buổi trưa 🍚"
        in 14..17 -> "Chào buổi chiều 🌤"
        in 18..22 -> "Chào buổi tối 🌙"
        else -> "Khuya rồi, ngủ đi 😴"
    }

    // Tóm tắt
    val upcoming = items.filter { !it.inTrash && it.type != ItemType.ALARM && it.timeMillis > now }
        .filter { it.type == ItemType.EVENT || it.enabled }
        .sortedBy { it.timeMillis }.take(3)
    val nextAlarm = items.filter { !it.inTrash && it.type == ItemType.ALARM && it.enabled }
        .minByOrNull { AlarmScheduler.nextAlarmTime(it.hour, it.minute, it.repeatDays, now) }
    val todo = tasks.count { !it.inTrash && !it.done }
    val spentToday = expenses.filter { !it.inTrash && it.day == today }.sumOf { it.amount }
    val notesToday = notes.count { !it.inTrash && it.day == today }
    val recCount = recs.count { !it.inTrash }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(greeting, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(fmtDate(now), color = MaterialTheme.colorScheme.onSurfaceVariant)

        // ---- Mèo ----
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Cat(photoPath = catPhoto)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text("📷 Dùng ảnh mèo nhà mình") }
            if (catPhoto.isNotEmpty()) {
                TextButton(onClick = {
                    Media.delete(listOf(catPhoto))
                    catPhoto = ""
                    prefs(ctx).edit().remove("cat_photo").apply()
                }) { Text("↺ Mèo vẽ") }
            }
        }

        // ---- Tóm tắt hôm nay ----
        SummaryCard("⏰ Sắp tới", onClick = { onOpen(Section.REMINDER) }) {
            if (upcoming.isEmpty()) {
                Text("Không có nhắc nhở/sự kiện nào sắp tới", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            upcoming.forEach {
                Text("${if (it.type == ItemType.EVENT) "📅" else "🔔"} ${fmtTime(it.timeMillis)} ${shortDay(it.timeMillis, now)} · ${it.title}")
            }
            nextAlarm?.let { Text("⏰ Báo thức " + "%02d:%02d".format(it.hour, it.minute) + " · " + it.title) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MiniCard("✅ Việc còn lại", "$todo", Modifier.weight(1f)) { onOpen(Section.TASKS) }
            MiniCard("💸 Chi hôm nay", vnd(spentToday), Modifier.weight(1f)) { onOpen(Section.EXPENSES) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MiniCard("📒 Ghi chú hôm nay", "$notesToday", Modifier.weight(1f)) { onOpen(Section.NOTES) }
            MiniCard("🎙 Bản ghi âm", "$recCount", Modifier.weight(1f)) { onOpen(Section.RECORDER) }
        }
        drl.filter { !it.inTrash }.maxByOrNull { it.name.padStart(10, '0') }?.let { t ->
            SummaryCard("🏅 Điểm rèn luyện kỳ ${t.name}", onClick = { onOpen(Section.DRL) }) {
                Text("${t.total}/100 · ${vn.nhacnho.drlRank(t.total)}", style = MaterialTheme.typography.titleLarge)
                val gap = t.target - t.total
                if (gap > 0) Text("Còn thiếu $gap điểm để đạt mục tiêu ${t.target}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun shortDay(ms: Long, now: Long): String {
    val d = dayKey(ms)
    val c = Calendar.getInstance().apply { timeInMillis = now; add(Calendar.DAY_OF_YEAR, 1) }
    return when (d) {
        dayKey(now) -> "hôm nay"
        dayKey(c.timeInMillis) -> "mai"
        else -> fmtDate(ms).substringAfter(", ").substring(0, 5)
    }
}

@Composable
private fun SummaryCard(title: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

@Composable
private fun MiniCard(title: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier.clickable(onClick = onClick)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Chú mèo: chạm vào để nghe "meo". Có ảnh riêng thì hiện ảnh, không thì mèo vẽ. */
@Composable
private fun Cat(photoPath: String) {
    var bubble by remember { mutableStateOf<String?>(null) }
    var tapCount by remember { mutableIntStateOf(0) }
    val bounce = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(tapCount) {
        if (tapCount > 0) {
            delay(2200)
            bubble = null
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height(44.dp), contentAlignment = Alignment.Center) {
            bubble?.let {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Text(it, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), fontSize = 16.sp)
                }
            }
        }
        Box(
            Modifier.size(220.dp).scale(bounce.value).clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                bubble = MEOWS.random()
                tapCount++
                scope.launch {
                    bounce.snapTo(0.9f)
                    bounce.animateTo(1f, spring(dampingRatio = Spring.DampingRatioHighBouncy))
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            if (photoPath.isNotEmpty()) {
                LocalImage(photoPath, 600, Modifier.size(200.dp).clip(CircleShape))
            } else {
                DrawnCat(Modifier.fillMaxSize())
            }
        }
    }
}

/** Mèo cam tự vẽ bằng Canvas: chớp mắt + vẫy đuôi. */
@Composable
private fun DrawnCat(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "cat")
    val blink by t.animateFloat(
        initialValue = 1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 3600
                1f at 0
                1f at 3300
                0.08f at 3420
                1f at 3600
            },
        ),
        label = "blink",
    )
    val tail by t.animateFloat(
        initialValue = -12f, targetValue = 12f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "tail",
    )

    val fur = Color(0xFFF6A04D)
    val furDark = Color(0xFFD9772B)
    val cream = Color(0xFFFFE3C4)
    val pink = Color(0xFFF48FB1)
    val ink = Color(0xFF3E2723)

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2

        // Đuôi (vẽ trước để nằm sau thân)
        rotate(tail, pivot = Offset(cx + w * 0.18f, h * 0.86f)) {
            val p = Path().apply {
                moveTo(cx + w * 0.18f, h * 0.86f)
                cubicTo(cx + w * 0.45f, h * 0.88f, cx + w * 0.48f, h * 0.62f, cx + w * 0.36f, h * 0.52f)
            }
            drawPath(p, fur, style = Stroke(width = w * 0.075f, cap = StrokeCap.Round))
        }
        // Thân
        drawOval(fur, topLeft = Offset(cx - w * 0.25f, h * 0.50f), size = Size(w * 0.50f, h * 0.44f))
        drawOval(cream, topLeft = Offset(cx - w * 0.13f, h * 0.60f), size = Size(w * 0.26f, h * 0.32f))
        // Chân
        drawOval(cream, topLeft = Offset(cx - w * 0.17f, h * 0.87f), size = Size(w * 0.13f, h * 0.08f))
        drawOval(cream, topLeft = Offset(cx + w * 0.04f, h * 0.87f), size = Size(w * 0.13f, h * 0.08f))

        // Tai
        fun ear(dir: Float) {
            val outer = Path().apply {
                moveTo(cx + dir * w * 0.25f, h * 0.22f)
                lineTo(cx + dir * w * 0.25f, h * 0.02f)
                lineTo(cx + dir * w * 0.06f, h * 0.14f)
                close()
            }
            drawPath(outer, fur)
            val inner = Path().apply {
                moveTo(cx + dir * w * 0.225f, h * 0.18f)
                lineTo(cx + dir * w * 0.23f, h * 0.06f)
                lineTo(cx + dir * w * 0.11f, h * 0.14f)
                close()
            }
            drawPath(inner, pink)
        }
        ear(-1f)
        ear(1f)

        // Đầu
        drawOval(fur, topLeft = Offset(cx - w * 0.30f, h * 0.10f), size = Size(w * 0.60f, h * 0.46f))
        // Vằn trên trán
        for (i in -1..1) {
            drawLine(
                furDark, Offset(cx + i * w * 0.06f, h * 0.12f), Offset(cx + i * w * 0.05f, h * 0.20f),
                strokeWidth = w * 0.025f, cap = StrokeCap.Round,
            )
        }
        // Mõm
        drawOval(cream, topLeft = Offset(cx - w * 0.13f, h * 0.34f), size = Size(w * 0.26f, h * 0.17f))

        // Mắt (chớp)
        val eyeH = h * 0.10f * blink
        for (dir in listOf(-1f, 1f)) {
            val ex = cx + dir * w * 0.12f
            drawOval(ink, topLeft = Offset(ex - w * 0.045f, h * 0.29f - eyeH / 2), size = Size(w * 0.09f, eyeH))
            if (blink > 0.5f) {
                drawCircle(Color.White, radius = w * 0.014f, center = Offset(ex + w * 0.015f, h * 0.27f))
            }
        }
        // Má hồng
        drawCircle(pink.copy(alpha = 0.45f), radius = w * 0.035f, center = Offset(cx - w * 0.2f, h * 0.39f))
        drawCircle(pink.copy(alpha = 0.45f), radius = w * 0.035f, center = Offset(cx + w * 0.2f, h * 0.39f))

        // Mũi + miệng
        val nose = Path().apply {
            moveTo(cx - w * 0.025f, h * 0.365f)
            lineTo(cx + w * 0.025f, h * 0.365f)
            lineTo(cx, h * 0.39f)
            close()
        }
        drawPath(nose, pink)
        val mouth = Path().apply {
            moveTo(cx, h * 0.39f)
            quadraticBezierTo(cx - w * 0.01f, h * 0.43f, cx - w * 0.05f, h * 0.42f)
            moveTo(cx, h * 0.39f)
            quadraticBezierTo(cx + w * 0.01f, h * 0.43f, cx + w * 0.05f, h * 0.42f)
        }
        drawPath(mouth, ink, style = Stroke(width = w * 0.01f, cap = StrokeCap.Round))

        // Ria
        for (dir in listOf(-1f, 1f)) {
            for (k in -1..1) {
                drawLine(
                    ink.copy(alpha = 0.7f),
                    Offset(cx + dir * w * 0.12f, h * (0.40f + k * 0.015f)),
                    Offset(cx + dir * w * 0.34f, h * (0.38f + k * 0.04f)),
                    strokeWidth = w * 0.006f, cap = StrokeCap.Round,
                )
            }
        }
    }
}
