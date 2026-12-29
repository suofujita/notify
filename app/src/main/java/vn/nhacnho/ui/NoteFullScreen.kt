package vn.nhacnho.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.nhacnho.Ink
import vn.nhacnho.InkStroke
import vn.nhacnho.Media
import vn.nhacnho.Note
import vn.nhacnho.dayToMillis
import vn.nhacnho.tr

/**
 * Ghi chú mở toàn màn hình: trang vở kẻ dòng, chữ to, gõ / sửa thẳng trên trang,
 * bên dưới là trang viết tay bằng bút cảm ứng (InkUi.kt).
 * Bấm ← hoặc nút Back là tự lưu (ghi chú mới mà để trống thì bỏ).
 */
@Composable
fun NoteFullScreen(
    initial: Note,
    categories: List<String>,
    onClose: () -> Unit,
    onSave: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    val style = PaperStyle.LINED
    var text by remember { mutableStateOf(initial.text) }
    var category by remember { mutableStateOf(initial.category) }
    var images by remember { mutableStateOf(initial.images) }
    var docs by remember { mutableStateOf(initial.docs) }
    var newFiles by remember { mutableStateOf(setOf<String>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var editCategory by remember { mutableStateOf(false) }
    var fullImage by remember { mutableStateOf<String?>(null) }
    val isNew = initial.id == 0

    // Viết tay
    val ctx = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val ink = remember { InkState(Ink.fingerDraws(ctx)) }
    var savedInk by remember { mutableStateOf<List<InkStroke>?>(if (initial.ink.isEmpty()) emptyList() else null) } // null = chưa đọc được
    var writing by remember { mutableStateOf(false) }
    var sheetTop by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        if (initial.ink.isEmpty()) return@LaunchedEffect
        val list = withContext(Dispatchers.IO) { Ink.load(initial.ink) }
        if (list == null) error = tr("Không đọc được phần viết tay của ghi chú này.", "Couldn't read this note's handwriting.")
        else { ink.load(list); savedInk = list }
    }
    fun startWriting() {
        focus.clearFocus() // cất bàn phím
        writing = true
        error = null
    }

    fun close() {
        // Chưa đọc được nét cũ thì giữ nguyên file, không ghi đè
        val inkChanged = savedInk != null && ink.strokes != savedInk
        val hasInk = if (savedInk == null) true else ink.strokes.isNotEmpty()
        val empty = text.isBlank() && images.isEmpty() && docs.isEmpty() && !hasInk
        val inkPath = when {
            !inkChanged -> initial.ink
            !hasInk -> ""
            else -> Ink.save(ctx, ink.strokes) ?: run {
                error = tr("Không lưu được phần viết tay (máy hết bộ nhớ?).", "Couldn't save the handwriting (storage full?).")
                return
            }
        }
        val note = initial.copy(text = text.trim(), category = category.trim(), images = images, docs = docs, ink = inkPath)
        when {
            empty && isNew -> { Media.delete(newFiles); onClose() }
            empty -> { error = tr("Ghi chú đang trống. Dùng ⋮ → Xoá nếu muốn bỏ.", "The note is empty. Use ⋮ → Delete to remove it.") }
            note == initial -> onClose()
            else -> {
                Media.delete((initial.allPaths + newFiles) - note.allPaths)
                onSave(note)
            }
        }
    }

    fullImage?.let { FullImageDialog(it) { fullImage = null } }

    Dialog(
        onDismissRequest = { close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        PaperTheme(style) {
            Column(Modifier.fillMaxSize().background(style.paper).systemBarsPadding().imePadding()) {
                // Thanh trên
                Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { close() }) { Icon(Icons.Default.ArrowBack, tr("Lưu và đóng", "Save and close"), tint = style.accent) }
                    Column(Modifier.weight(1f)) {
                        Text(
                            fmtDate(dayToMillis(initial.day)) + " · " + fmtTime(initial.createdAt),
                            style = MaterialTheme.typography.labelLarge,
                            color = style.accent,
                        )
                        Text(
                            if (category.isBlank()) tr("🏷 Thêm phân loại", "🏷 Add category") else "🏷 $category",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clickable { editCategory = true },
                        )
                    }
                    if (!writing) {
                        TextButton(
                            onClick = { startWriting(); scope.launch { scroll.animateScrollTo(sheetTop) } },
                            enabled = savedInk != null,
                        ) { Text("✍️", fontSize = 20.sp, modifier = Modifier.semantics { contentDescription = tr("Viết tay", "Handwrite") }) }
                    }
                    TextButton(onClick = { close() }) { Text(tr("Lưu", "Save"), fontWeight = FontWeight.Bold) }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, tr("Thêm", "More")) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text(tr("🏷 Phân loại", "🏷 Category")) }, onClick = { menu = false; editCategory = true })
                            if (!isNew) {
                                DropdownMenuItem(
                                    text = { Text(tr("🗑 Xoá ghi chú", "🗑 Delete note"), color = MaterialTheme.colorScheme.error) },
                                    onClick = { menu = false; Media.delete(newFiles); onDelete(initial) },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(tr("Huỷ thay đổi", "Discard changes")) },
                                onClick = { menu = false; Media.delete(newFiles); onClose() },
                            )
                        }
                    }
                }
                HorizontalDivider(color = style.tape)

                // Trang vở
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)
                        .linedPaper(style.lines!!.copy(alpha = 0.7f), spacing = 30.dp, margin = 22.dp)
                        .padding(start = 32.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it; error = null },
                        textStyle = TextStyle(fontSize = 19.sp, lineHeight = 30.sp, color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(style.accent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp),
                        decorationBox = { inner ->
                            Box {
                                if (text.isEmpty()) {
                                    Text(
                                        tr("Điều gì khó hiểu / cần nhớ?", "What puzzled you / to remember?"),
                                        fontSize = 19.sp, lineHeight = 30.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    InkSheet(
                        state = ink,
                        writing = writing,
                        enabled = savedInk != null,
                        onStartWriting = { startWriting() },
                        onPenDetected = {
                            // Lần đầu máy nhận ra bút thật: ngón tay chỉ còn để cuộn, tì tay không ra nét
                            if (!Ink.penSeen(ctx)) {
                                Ink.setPenSeen(ctx)
                                Ink.setFingerDraws(ctx, false)
                                ink.fingerDraws = false
                            }
                        },
                        onPan = { scroll.dispatchRawDelta(-it) },
                        modifier = Modifier.onGloballyPositioned { sheetTop = it.positionInParent().y.toInt() },
                    )
                    images.forEach { p ->
                        LocalImage(
                            p, 1600,
                            Modifier.fillMaxWidth().heightIn(max = 420.dp).clip(RoundedCornerShape(12.dp)).clickable { fullImage = p },
                            ContentScale.Fit,
                        )
                    }
                    AttachmentsEditor(
                        images = images,
                        onImagesChange = { images = it },
                        docs = docs,
                        onDocsChange = { docs = it },
                        onNewFiles = { newFiles = newFiles + it },
                        onError = { error = it },
                    )
                }
                // Báo lỗi và thanh công cụ nằm dưới đáy: hiện ra giữa lúc đang viết cũng không đẩy trang lệch khỏi đầu bút
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
                if (writing) {
                    HorizontalDivider(color = style.tape)
                    InkToolbar(
                        ink,
                        onFingerDraws = { ink.fingerDraws = it; Ink.setFingerDraws(ctx, it) },
                        onDone = { writing = false },
                    )
                }
            }
        }
    }

    if (editCategory) {
        var c by remember { mutableStateOf(category) }
        PaperTheme(style) {
            AlertDialog(
                onDismissRequest = { editCategory = false },
                containerColor = style.paper,
                title = { Text(tr("Phân loại", "Category")) },
                text = { CategoryField(c, { c = it }, categories) },
                confirmButton = { TextButton(onClick = { category = c; editCategory = false }) { Text("OK") } },
                dismissButton = { TextButton(onClick = { editCategory = false }) { Text(tr("Huỷ", "Cancel")) } },
            )
        }
    }
}
