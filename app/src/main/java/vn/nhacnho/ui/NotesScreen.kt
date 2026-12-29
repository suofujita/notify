package vn.nhacnho.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.nhacnho.tr
import vn.nhacnho.Media
import vn.nhacnho.Note
import vn.nhacnho.Repo
import vn.nhacnho.dayKey
import vn.nhacnho.dayToMillis

/**
 * Ghi chú theo ngày: điều khó hiểu / cần nhớ trong ngày, kèm ảnh, file, phân loại.
 * Lọc tr("Tất cả", "All") theo phân loại sẽ hiện ghi chú của mọi ngày trong phân loại đó.
 */
@Composable
fun NotesScreen(onDelete: (Note) -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val all by repo.notes.collectAsState()
    var day by rememberSaveable { mutableStateOf(dayKey(System.currentTimeMillis())) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Note?>(null) }
    var fullImage by remember { mutableStateOf<String?>(null) }

    val active = all.filter { !it.inTrash }
    val categories = active.map { it.category }.distinct().sortedWith(compareBy({ it.isEmpty() }, { it }))
    // Không lọc → ghi chú của ngày đang xem. Có lọc → mọi ngày thuộc phân loại đó.
    val list = if (filter == null) active.filter { it.day == day }.sortedBy { it.createdAt }
    else active.filter { it.category == filter }.sortedByDescending { it.day + it.createdAt.toString().padStart(15, '0') }
    val daysWithNotes = active.map { it.day }.distinct().sortedDescending()

    fullImage?.let { FullImageDialog(it) { fullImage = null } }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (filter == null) DayNavigator(day) { day = it }
            CategoryFilterRow(categories, filter) { filter = it }
            HorizontalDivider(Modifier.padding(top = 6.dp))

            if (list.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        tr("Chưa có ghi chú nào ngày này.\nGhi lại điều khó hiểu hôm nay nhé!", "No notes for this day.\nWrite down what puzzled you today!"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val recent = daysWithNotes.filter { it != day }.take(5)
                    if (filter == null && recent.isNotEmpty()) {
                        Text(tr("Ngày có ghi chú:", "Days with notes:"), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.labelLarge)
                        recent.forEach { d -> TextButton(onClick = { day = d }) { Text(fmtDate(dayToMillis(d))) } }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(list, key = { _, it -> it.id }) { i, n ->
                        val paper = NOTE_PAPERS[i % NOTE_PAPERS.size]
                        Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Card(
                            Modifier.fillMaxWidth().clickable { editing = n },
                            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 4.dp, bottomEnd = 18.dp),
                            colors = CardDefaults.cardColors(containerColor = paper.first, contentColor = Color(0xFF3E2723)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        ) {
                            Column(
                                Modifier.linedPaper(paper.second.copy(alpha = 0.35f), spacing = 24.dp, margin = 10.dp)
                                    .padding(start = 18.dp, top = 16.dp, end = 14.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    buildString {
                                        if (filter != null) append(fmtDate(dayToMillis(n.day)) + " · ")
                                        append(fmtTime(n.createdAt))
                                        if (n.category.isNotEmpty()) append(" · 🏷 ${n.category}")
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF7A625C),
                                )
                                if (n.text.isNotBlank()) {
                                    Text(n.text, maxLines = 8, overflow = TextOverflow.Ellipsis)
                                }
                                if (n.ink.isNotEmpty()) InkPreview(n.ink)
                                n.images.forEach { p ->
                                    LocalImage(
                                        p, 1080,
                                        Modifier.fillMaxWidth().heightIn(max = 240.dp)
                                            .clip(RoundedCornerShape(10.dp)).clickable { fullImage = p },
                                        ContentScale.Crop,
                                    )
                                }
                                if (n.docs.isNotEmpty()) DocList(n.docs)
                            }
                        }
                        WashiTape(
                            paper.second,
                            Modifier.align(Alignment.TopCenter).offset(y = (-10).dp),
                            width = 72.dp,
                            angle = if (i % 2 == 0) -5f else 4f,
                        )
                        }
                    }
                }
            }
        }
        CatFab(
            onClick = { editing = Note(0, if (filter == null) day else dayKey(System.currentTimeMillis()), "", category = filter.orEmpty()) },
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text(tr("Ghi chú", "Note")) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }

    // Chạm vào ghi chú (hoặc thêm mới) → mở toàn màn hình
    editing?.let { n ->
        NoteFullScreen(
            initial = n,
            categories = categories,
            onClose = { editing = null },
            onSave = { saved ->
                repo.upsertNote(if (saved.id == 0) saved.copy(id = repo.newId()) else saved)
                editing = null
            },
            onDelete = { editing = null; onDelete(it) },
        )
    }
}

/** Màu giấy note (nền, băng dính) xoay vòng cho từng ghi chú. */
private val NOTE_PAPERS = listOf(
    Color(0xFFFFF6D8) to Color(0xFFF2B5BE), // vàng kem · băng hồng
    Color(0xFFFDEBEE) to Color(0xFF9EC3D6), // hồng phấn · băng xanh
    Color(0xFFEAF6EC) to Color(0xFFF4C27A), // xanh bạc hà · băng cam
    Color(0xFFEEF0FB) to Color(0xFFB9A6E0), // tím nhạt · băng tím
)

/** Form thêm/sửa ghi chú. [initialNewFiles]: file vừa tạo cho ghi chú mới (vd ảnh chụp nhanh) — huỷ thì xoá. */
@Composable
fun NoteDialog(
    initial: Note,
    categories: List<String>,
    onDismiss: () -> Unit,
    onSave: (Note) -> Unit,
    onDelete: (Note) -> Unit,
    initialNewFiles: Set<String> = emptySet(),
) {
    var text by remember { mutableStateOf(initial.text) }
    var category by remember { mutableStateOf(initial.category) }
    var images by remember { mutableStateOf(initial.images) }
    var docs by remember { mutableStateOf(initial.docs) }
    var newFiles by remember { mutableStateOf(initialNewFiles) }
    var error by remember { mutableStateOf<String?>(null) }
    val isNew = initial.id == 0

    val cancel = {
        Media.delete(newFiles)
        onDismiss()
    }

    PaperDialog(
        style = PaperStyle.LINED,
        emoji = "📒",
        title = if (isNew) tr("Ghi chú mới", "New note") else tr("Sửa ghi chú", "Edit note"),
        subtitle = fmtDate(dayToMillis(initial.day)),
        onDismissRequest = cancel,
        content = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    colors = paperFieldColors(PaperStyle.LINED),
                    value = text,
                    onValueChange = { text = it; error = null },
                    label = { Text(tr("Điều gì khó hiểu / cần nhớ?", "What puzzled you / to remember?")) },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                CategoryField(category, { category = it }, categories)
                AttachmentsEditor(
                    images = images,
                    onImagesChange = { images = it },
                    docs = docs,
                    onDocsChange = { docs = it },
                    onNewFiles = { newFiles = newFiles + it },
                    onError = { error = it },
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (text.isBlank() && images.isEmpty() && docs.isEmpty()) {
                    error = tr("Ghi chú đang trống", "Note is empty")
                    return@TextButton
                }
                val note = initial.copy(text = text.trim(), category = category.trim(), images = images, docs = docs)
                Media.delete((initial.allPaths + newFiles) - note.allPaths)
                onSave(note)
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
                TextButton(onClick = cancel) { Text(tr("Huỷ", "Cancel")) }
            }
        },
    )
}
