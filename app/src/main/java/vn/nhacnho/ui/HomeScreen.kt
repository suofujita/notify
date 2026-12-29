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
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.input.pointer.pointerInput
import vn.nhacnho.tr
import vn.nhacnho.R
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

private val MEOWS_EN = listOf(
    "Meow~ 🐾", "Meooow!", "You got this today!", "Feed me 🐟",
    "Had some water?", "Studied yet?", "Write it down 📒", "Purrr… 😽",
    "Don't overspend 💸", "Sleep early!",
)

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
    val courses by repo.courses.collectAsState()
    val program by repo.program.collectAsState()
    val tkb by repo.timetable.collectAsState()
    val examState by repo.exams.collectAsState()
    val att by repo.attendance.collectAsState()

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

    // ---- Lối tắt: chụp ảnh nhanh / ghi chú nhanh → lưu vào Ghi chú ngày hôm nay ----
    var quickNote by remember { mutableStateOf<vn.nhacnho.Note?>(null) }
    var quickNoteFiles by remember { mutableStateOf(setOf<String>()) }
    var camTarget by remember { mutableStateOf<java.io.File?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = camTarget
        camTarget = null
        if (ok && f != null && f.length() > 0) {
            // Thu nhỏ + xoay đúng chiều như ảnh chọn từ thư viện
            val path = Media.importImage(ctx, android.net.Uri.fromFile(f))
            if (path != null) {
                quickNoteFiles = setOf(path)
                quickNote = vn.nhacnho.Note(0, dayKey(System.currentTimeMillis()), "", images = listOf(path))
            }
        }
        f?.delete()
    }
    fun openCamera() {
        val (f, uri) = Media.newCameraTarget(ctx)
        camTarget = f
        try {
            camera.launch(uri)
        } catch (e: android.content.ActivityNotFoundException) {
            camTarget = null
            f.delete()
            android.widget.Toast.makeText(ctx, tr("Máy không có app Camera", "No camera app found"), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val now = System.currentTimeMillis()
    val today = dayKey(now)
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 5..10 -> tr("Chào buổi sáng ☀️", "Good morning ☀️")
        in 11..13 -> tr("Chào buổi trưa 🍚", "Good noon 🍚")
        in 14..17 -> tr("Chào buổi chiều 🌤", "Good afternoon 🌤")
        in 18..22 -> tr("Chào buổi tối 🌙", "Good evening 🌙")
        else -> tr("Khuya rồi, ngủ đi 😴", "It's late, go to sleep 😴")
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(greeting, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(fmtDate(now), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SectionIcon(Section.HOME, 56.dp)
        }

        // ---- Mèo ----
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Cat(photoPath = catPhoto)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text(tr("📷 Dùng ảnh mèo nhà mình", "📷 Use my cat's photo")) }
            if (catPhoto.isNotEmpty()) {
                TextButton(onClick = {
                    Media.delete(listOf(catPhoto))
                    catPhoto = ""
                    prefs(ctx).edit().remove("cat_photo").apply()
                }) { Text(tr("↺ Mèo vẽ", "↺ Drawn cat")) }
            }
        }

        // ---- Lối tắt ----
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ShortcutCard(
                img = R.drawable.ic_shortcut_camera,
                emoji = "📷",
                title = tr("Chụp ảnh", "Camera"),
                subtitle = tr("Lưu vào ghi chú hôm nay", "Saved to today's notes"),
                modifier = Modifier.weight(1f),
                onClick = { openCamera() },
            )
            ShortcutCard(
                img = null,
                emoji = "📝",
                title = tr("Ghi chú nhanh", "Quick note"),
                subtitle = tr("Ghi lại ngay", "Jot it down"),
                modifier = Modifier.weight(1f),
                onClick = {
                    quickNoteFiles = emptySet()
                    quickNote = vn.nhacnho.Note(0, dayKey(System.currentTimeMillis()), "")
                },
            )
        }

        // ---- Hôm nay học gì ----
        val classes = tkb.parsed.sessionsOn(today, tkb.week1)
        if (!tkb.parsed.isEmpty) {
            SummaryCard(tr("📚 Hôm nay học · Tuần ", "📚 Classes today · Week ") + vn.nhacnho.weekOf(today, tkb.week1), onClick = { onOpen(Section.CLASSES) }) {
                if (classes.isEmpty()) {
                    Text(tr("Hôm nay không có buổi học nào", "No classes today"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                classes.forEach { s ->
                    val mark = attendText(att[s.key])
                    Text(
                        "${s.timeText} · ${s.course.title}" + (if (s.room.isNotEmpty()) " · ${s.room}" else "") +
                            (if (mark.isNotEmpty()) "  $mark" else ""),
                    )
                }
                if (classes.isNotEmpty() && classes.any { (att[it.key]?.status ?: 0) == 0 }) {
                    Text(tr("Chạm để điểm danh", "Tap to mark attendance"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // ---- Sắp thi (trong 21 ngày tới) ----
        val soonExams = remember(tkb, examState, today) {
            examState.entries(tkb.parsed).filter {
                it.startMillis + 3 * 3600_000L >= now && vn.nhacnho.daysBetween(today, it.day) <= 21
            }
        }
        if (soonExams.isNotEmpty()) {
            SummaryCard(tr("📝 Sắp thi", "📝 Upcoming exams"), onClick = { onOpen(Section.EXAMS) }) {
                soonExams.forEach { e ->
                    Text(
                        "${vn.nhacnho.ScheduleNotifier.weekdayDay(e.day)} ${e.timeText} · ${e.name} · ${e.rooms}  (${examCountdown(e, now)})",
                    )
                }
            }
        }

        // ---- Tóm tắt hôm nay ----
        SummaryCard(tr("⏰ Sắp tới", "⏰ Coming up"), onClick = { onOpen(Section.REMINDER) }) {
            if (upcoming.isEmpty()) {
                Text(tr("Không có nhắc nhở/sự kiện nào sắp tới", "No upcoming reminders/events"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            upcoming.forEach {
                Text("${if (it.type == ItemType.EVENT) "📅" else "🔔"} ${fmtTime(it.timeMillis)} ${shortDay(it.timeMillis, now)} · ${it.title}")
            }
            nextAlarm?.let { Text(tr("⏰ Báo thức ", "⏰ Alarm ") + "%02d:%02d".format(it.hour, it.minute) + " · " + it.title) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MiniCard(tr("✅ Việc còn lại", "✅ Tasks left"), "$todo", Modifier.weight(1f)) { onOpen(Section.TASKS) }
            MiniCard(tr("💸 Chi hôm nay", "💸 Spent today"), vnd(spentToday), Modifier.weight(1f)) { onOpen(Section.EXPENSES) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MiniCard(tr("📒 Ghi chú hôm nay", "📒 Notes today"), "$notesToday", Modifier.weight(1f)) { onOpen(Section.NOTES) }
            MiniCard(tr("🎙 Bản ghi âm", "🎙 Recordings"), "$recCount", Modifier.weight(1f)) { onOpen(Section.RECORDER) }
        }
        courses.filter { !it.inTrash }.takeIf { it.isNotEmpty() }?.let { cs ->
            val lastTerm = cs.maxBy { it.term.padStart(10, '0') }.term
            val gpa = vn.nhacnho.termGpa(cs.filter { it.term == lastTerm })
            val cpaV = remember(program, cs) { vn.nhacnho.ProgramSummary(program, cs).cpa }
            SummaryCard(tr("🎓 Kết quả học tập", "🎓 Grades"), onClick = { onOpen(Section.STUDY) }) {
                Text(
                    "GPA $lastTerm: " + (gpa?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "—") +
                        " · CPA: " + (cpaV?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "—"),
                    style = MaterialTheme.typography.titleMedium,
                )
                val pending = cs.filter { it.term == lastTerm && it.grade == null && it.neededFinal() != null }
                pending.take(3).forEach { c ->
                    val n = c.neededFinal()!!
                    Text(
                        if (n > 10) tr("• ${c.name}: khó đạt ${c.target}", "• ${c.name}: ${c.target} is out of reach") else tr("• ${c.name}: cần CK ≥ ${vn.nhacnho.fmtScore(n)} để đạt ${c.target}", "• ${c.name}: need final ≥ ${vn.nhacnho.fmtScore(n)} for ${c.target}"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        drl.filter { !it.inTrash }.maxByOrNull { it.name.padStart(10, '0') }?.let { t ->
            SummaryCard(tr("🏅 Điểm rèn luyện kỳ ${t.name}", "🏅 Conduct score ${t.name}"), onClick = { onOpen(Section.DRL) }) {
                Text("${t.total}/100 · ${vn.nhacnho.drlRank(t.total)}", style = MaterialTheme.typography.titleLarge)
                val gap = t.target - t.total
                if (gap > 0) Text(tr("Còn thiếu $gap điểm để đạt mục tiêu ${t.target}", "$gap points short of your ${t.target} goal"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    quickNote?.let { n ->
        NoteDialog(
            initial = n,
            categories = notes.filter { !it.inTrash }.map { it.category }.filter { it.isNotEmpty() }.distinct().sorted(),
            initialNewFiles = quickNoteFiles,
            onDismiss = { quickNote = null },
            onSave = { saved ->
                repo.upsertNote(saved.copy(id = repo.newId()))
                quickNote = null
                android.widget.Toast.makeText(ctx, tr("Đã lưu vào Ghi chú ngày", "Saved to Daily notes"), android.widget.Toast.LENGTH_SHORT).show()
            },
            onDelete = { quickNote = null },
        )
    }
}

private fun shortDay(ms: Long, now: Long): String {
    val d = dayKey(ms)
    val c = Calendar.getInstance().apply { timeInMillis = now; add(Calendar.DAY_OF_YEAR, 1) }
    return when (d) {
        dayKey(now) -> tr("hôm nay", "today")
        dayKey(c.timeInMillis) -> tr("mai", "tmrw")
        else -> fmtDate(ms).substringAfter(", ").substring(0, 5)
    }
}

@Composable
private fun ShortcutCard(
    img: Int?,
    emoji: String,
    title: String,
    subtitle: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Card(modifier.clickable(onClick = onClick)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (img != null) {
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(img), contentDescription = null,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                )
            } else {
                Text(emoji, fontSize = 32.sp)
            }
            Column(Modifier.padding(start = 10.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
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

private fun customCatSounds(ctx: Context): List<String> =
    prefs(ctx).getString("cat_custom", "").orEmpty().split("\n").filter { it.isNotBlank() && java.io.File(it).exists() }

private fun saveCustomCatSounds(ctx: Context, list: List<String>) =
    prefs(ctx).edit().putString("cat_custom", list.joinToString("\n")).apply()

/**
 * Bộ phát tiếng mèo. Có tiếng mèo nhà mình thì phát tiếng đó (ngẫu nhiên),
 * không thì dùng tiếng mặc định (ngắn, nhẹ) trong res/raw.
 */
private class CatSounds(ctx: Context, custom: List<String>) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val useCustom = custom.isNotEmpty()
    private val meows = if (useCustom) custom.map { pool.load(it, 1) }
    else listOf(R.raw.cat_mew, R.raw.cat_mew2, R.raw.cat_mrrp).map { pool.load(ctx, it, 1) }
    private val purr = pool.load(ctx, R.raw.purr, 1)
    private var last = -1

    fun meow() {
        var i = meows.indices.random()
        if (meows.size > 1 && i == last) i = (i + 1) % meows.size // không lặp lại tiếng vừa kêu
        last = i
        // tiếng thật giữ nguyên; tiếng mặc định đổi cao độ rất nhẹ cho đỡ nhàm
        val rate = if (useCustom) 1f else 0.95f + Math.random().toFloat() * 0.1f
        pool.play(meows[i], 0.8f, 0.8f, 1, 0, rate)
    }

    fun purr() {
        pool.play(purr, 0.7f, 0.7f, 1, 0, 1f)
    }

    fun release() = pool.release()
}

/** Chọn tiếng mèo nhà mình: từ bản ghi trong mục Ghi âm hoặc file âm thanh. */
@Composable
private fun CatSoundDialog(current: List<String>, onDismiss: () -> Unit, onChange: (List<String>) -> Unit) {
    val ctx = LocalContext.current
    val recs by Repo.get(ctx).recordings.collectAsState()
    var list by remember { mutableStateOf(current) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        list = list + uris.mapNotNull { Media.importDoc(ctx, it)?.path }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("🐾 Tiếng mèo nhà mình", "🐾 My cat's sounds")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    tr(
                        "Ghi tiếng các bé ở mục 🎙 Ghi âm (mỗi đoạn vài giây là đẹp), rồi chọn ở đây. " +
                            "Chạm mèo trên trang chủ sẽ phát ngẫu nhiên các tiếng đã chọn.",
                        "Record your cats in 🎙 Recorder (a few seconds each), then pick them here. " +
                            "Tapping the cat on Home plays a random one.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(tr("Đang dùng (${list.size})", "In use (${list.size})"), style = MaterialTheme.typography.labelLarge)
                if (list.isEmpty()) Text(tr("Chưa có – đang dùng tiếng mặc định", "None – using default sounds"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                list.forEachIndexed { i, path ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Tiếng ${i + 1}", "Sound ${i + 1}"), Modifier.width(64.dp))
                        Box(Modifier.weight(1f)) { AudioPlayerRow(path, onDelete = { list = list - path }) }
                    }
                }
                val unused = recs.filter { !it.inTrash }.sortedByDescending { it.createdAt }.take(10)
                if (unused.isNotEmpty()) {
                    Text(tr("Lấy từ bản ghi âm", "From recordings"), style = MaterialTheme.typography.labelLarge)
                    unused.forEach { r ->
                        TextButton(onClick = {
                            // chép ra file riêng để xoá bản ghi gốc vẫn không mất tiếng mèo
                            val dst = java.io.File(java.io.File(ctx.filesDir, "cat").apply { mkdirs() }, "cat_${r.id}_${System.currentTimeMillis()}.m4a")
                            try {
                                java.io.File(r.path).copyTo(dst, overwrite = true)
                                list = list + dst.absolutePath
                            } catch (e: Exception) { }
                        }) { Text("＋ ${r.name} (${mmssShort(r.durationMs)})") }
                    }
                }
                OutlinedButton(onClick = { picker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("📁 Chọn file âm thanh khác", "📁 Pick another audio file"))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                Media.delete(current - list.toSet())
                onChange(list)
            }) { Text(tr("Lưu", "Save")) }
        },
        dismissButton = {
            TextButton(onClick = {
                Media.delete(list - current.toSet())
                onDismiss()
            }) { Text(tr("Huỷ", "Cancel")) }
        },
    )
}

private fun mmssShort(ms: Long) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

/** Chú mèo: chạm → kêu meo, giữ lâu → rừ rừ. Có ảnh riêng thì hiện ảnh, không thì mèo vẽ. */
@Composable
private fun Cat(photoPath: String) {
    val ctx = LocalContext.current
    var bubble by remember { mutableStateOf<String?>(null) }
    var tapCount by remember { mutableIntStateOf(0) }
    var soundOn by remember { mutableStateOf(prefs(ctx).getBoolean("cat_sound", true)) }
    val bounce = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    var custom by remember { mutableStateOf(customCatSounds(ctx)) }
    var choosing by remember { mutableStateOf(false) }
    val sounds = remember(custom) { CatSounds(ctx, custom) }
    DisposableEffect(sounds) { onDispose { sounds.release() } }

    LaunchedEffect(tapCount) {
        if (tapCount > 0) {
            delay(2200)
            bubble = null
        }
    }

    fun react(purring: Boolean) {
        bubble = if (purring) tr("Purrr… rừ rừ 😽", "Purrr… 😽") else (if (vn.nhacnho.Lang.isEn) MEOWS_EN else MEOWS).random()
        tapCount++
        if (soundOn) if (purring) sounds.purr() else sounds.meow()
        scope.launch {
            bounce.snapTo(if (purring) 0.96f else 0.9f)
            bounce.animateTo(1f, spring(dampingRatio = Spring.DampingRatioHighBouncy))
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
            Modifier.size(220.dp).scale(bounce.value).pointerInput(soundOn) {
                detectTapGestures(
                    onTap = { react(purring = false) },
                    onLongPress = { react(purring = true) },
                )
            },
            contentAlignment = Alignment.Center,
        ) {
            if (photoPath.isNotEmpty()) {
                LocalImage(photoPath, 600, Modifier.size(200.dp).clip(CircleShape))
            } else {
                DrawnCat(Modifier.fillMaxSize())
            }
        }
        Row {
            TextButton(onClick = {
                soundOn = !soundOn
                prefs(ctx).edit().putBoolean("cat_sound", soundOn).apply()
            }) {
                Text(
                    if (soundOn) tr("🔊 Chạm: meo · giữ: rừ rừ", "🔊 Tap: meow · hold: purr") else tr("🔇 Đã tắt tiếng", "🔇 Muted"),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            TextButton(onClick = { choosing = true }) {
                Text(
                    if (custom.isEmpty()) tr("🐾 Dùng tiếng mèo nhà mình", "🐾 Use my cat's sounds") else tr("🐾 Tiếng mèo nhà mình (${custom.size})", "🐾 My cat's sounds (${custom.size})"),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }

    if (choosing) {
        CatSoundDialog(
            current = custom,
            onDismiss = { choosing = false },
            onChange = {
                saveCustomCatSounds(ctx, it)
                custom = it
                choosing = false
            },
        )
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
