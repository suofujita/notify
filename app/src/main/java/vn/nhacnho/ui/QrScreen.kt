package vn.nhacnho.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.nhacnho.Media
import vn.nhacnho.QrCode
import vn.nhacnho.QrStore
import vn.nhacnho.tr
import java.io.File

/** Nhóm gợi ý khi lưu mã. */
private fun defaultGroups() = listOf(tr("Sinh viên", "Student"), tr("Ngân hàng", "Bank"), tr("Khác", "Other"))

/** Mục "Mã QR": lưu QR sinh viên, QR chuyển khoản... mở nhanh toàn màn hình, sáng tối đa để người khác quét. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QrScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { QrStore.load(ctx) }
    val codes by QrStore.codes.collectAsState()

    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var addMenu by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf<QrCode?>(null) }
    var textInput by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<Long?>(null) }
    var menuFor by remember { mutableStateOf<Long?>(null) }
    var deleting by remember { mutableStateOf<QrCode?>(null) }
    var cameraFile by rememberSaveable { mutableStateOf<String?>(null) }

    /** Ảnh vừa chọn / vừa chụp → chép vào app, đọc mã → mở hộp đặt tên. */
    fun importImage(uri: Uri, cleanup: File? = null) {
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val path = Media.importImage(ctx, uri)
                cleanup?.delete()
                path?.let { p -> p to Media.decodeSampled(p, 2000)?.let { QrStore.decode(it) } }
            }
            busy = false
            if (result == null) {
                Toast.makeText(ctx, tr("Không mở được ảnh này", "Couldn't open this image"), Toast.LENGTH_SHORT).show()
                return@launch
            }
            val (path, content) = result
            if (content == null) {
                Toast.makeText(
                    ctx,
                    tr("Không đọc được mã trong ảnh, sẽ lưu nguyên ảnh", "No QR code found, the image is saved as is"),
                    Toast.LENGTH_LONG,
                ).show()
            }
            draft = newDraft(path = path, content = content.orEmpty())
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) importImage(uri)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = cameraFile?.let { File(it) }
        cameraFile = null
        if (ok && f != null && f.length() > 0) importImage(Uri.fromFile(f), cleanup = f)
        else f?.delete()
    }

    val groups = (defaultGroups() + codes.map { it.group }).filter { it.isNotBlank() }.distinct()
    val shown = codes.filter { filter == null || it.group == filter }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            val used = codes.map { it.group }.filter { it.isNotBlank() }.distinct()
            if (used.size > 1) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text(tr("Tất cả", "All")) })
                    used.forEach { g ->
                        FilterChip(selected = filter == g, onClick = { filter = if (filter == g) null else g }, label = { Text(g) })
                    }
                }
            }
            if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        tr(
                            "Chưa có mã QR nào.\nBấm \"Thêm mã QR\" để chọn ảnh chụp màn hình mã QR (thẻ sinh viên, tài khoản ngân hàng...), chụp ảnh mã, hoặc dán nội dung.\n\nChạm vào mã để mở to, màn hình sáng hết cỡ cho người khác quét.",
                            "No QR codes yet.\nTap \"Add QR code\" to pick a screenshot of a QR code (student card, bank account...), take a photo of one, or paste its content.\n\nTap a code to show it full screen at max brightness for scanning.",
                        ),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(160.dp),
                    contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(shown, key = { it.id }) { c ->
                        Card(
                            Modifier.fillMaxWidth().combinedClickable(
                                onClick = { viewing = c.id },
                                onLongClick = { menuFor = c.id },
                            ),
                        ) {
                            Box(Modifier.fillMaxWidth().padding(10.dp)) {
                                QrPicture(c, preferImage = false, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp)))
                                Box(Modifier.align(Alignment.TopEnd)) {
                                    DropdownMenu(expanded = menuFor == c.id, onDismissRequest = { menuFor = null }) {
                                        DropdownMenuItem(text = { Text(tr("Sửa tên / nhóm", "Edit name / group")) }, onClick = { menuFor = null; draft = c })
                                        DropdownMenuItem(text = { Text(tr("Lên trước", "Move up")) }, onClick = { menuFor = null; QrStore.move(ctx, c, -1) })
                                        DropdownMenuItem(text = { Text(tr("Xuống sau", "Move down")) }, onClick = { menuFor = null; QrStore.move(ctx, c, 1) })
                                        DropdownMenuItem(text = { Text(tr("Xoá", "Delete")) }, onClick = { menuFor = null; deleting = c })
                                    }
                                }
                            }
                            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
                                Text(c.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val sub = listOfNotNull(c.group.ifBlank { null }, c.account?.let { tr("STK $it", "Acc. $it") }).joinToString(" · ")
                                if (sub.isNotEmpty()) {
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
            ExtendedFloatingActionButton(
                onClick = { addMenu = true },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text(tr("Thêm mã QR", "Add QR code")) },
            )
            DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                DropdownMenuItem(
                    text = { Text(tr("🖼  Chọn ảnh có mã QR", "🖼  Pick an image with a QR code")) },
                    onClick = {
                        addMenu = false
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                )
                DropdownMenuItem(
                    text = { Text(tr("📷  Chụp ảnh mã QR", "📷  Take a photo of a QR code")) },
                    onClick = {
                        addMenu = false
                        val f = File(File(ctx.filesDir, "images").apply { mkdirs() }, "qr_cam_${System.currentTimeMillis()}.jpg")
                        cameraFile = f.absolutePath
                        try {
                            camera.launch(FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f))
                        } catch (e: Exception) {
                            cameraFile = null
                            Toast.makeText(ctx, tr("Không mở được camera", "Couldn't open the camera"), Toast.LENGTH_SHORT).show()
                        }
                    },
                )
                DropdownMenuItem(
                    text = { Text(tr("⌨  Dán nội dung / đường link", "⌨  Paste text / link")) },
                    onClick = { addMenu = false; textInput = true },
                )
            }
        }

        if (busy) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }

    if (textInput) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { textInput = false },
            title = { Text(tr("Tạo mã QR từ nội dung", "QR code from text")) },
            text = {
                OutlinedTextField(
                    text, { text = it },
                    label = { Text(tr("Nội dung, đường link...", "Text, link...")) },
                    minLines = 3, modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = text.isNotBlank(),
                    onClick = {
                        if (QrStore.encode(text.trim()) == null) {
                            Toast.makeText(ctx, tr("Nội dung quá dài", "Text is too long"), Toast.LENGTH_SHORT).show()
                        } else {
                            textInput = false
                            draft = newDraft(path = "", content = text.trim())
                        }
                    },
                ) { Text(tr("Tiếp", "Next")) }
            },
            dismissButton = { TextButton(onClick = { textInput = false }) { Text(tr("Huỷ", "Cancel")) } },
        )
    }

    draft?.let { d ->
        val isNew = codes.none { it.id == d.id }
        QrEditDialog(
            initial = d,
            groups = groups,
            onDismiss = {
                // Bỏ mã mới chưa lưu → xoá ảnh đã chép vào app
                if (isNew && d.path.isNotEmpty()) File(d.path).delete()
                draft = null
            },
            onSave = { QrStore.save(ctx, it); draft = null },
        )
    }

    deleting?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(tr("Xoá mã \"${c.name}\"?", "Delete \"${c.name}\"?")) },
            confirmButton = { TextButton(onClick = { QrStore.delete(ctx, c); deleting = null }) { Text(tr("Xoá", "Delete")) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(tr("Huỷ", "Cancel")) } },
        )
    }

    viewing?.let { id ->
        val start = shown.indexOfFirst { it.id == id }
        if (start < 0) viewing = null else QrViewer(shown, start, onClose = { viewing = null })
    }
}

private fun newDraft(path: String, content: String): QrCode {
    val bank = QrStore.isBankQr(content)
    val acc = QrStore.vietQrAccount(content)
    return QrCode(
        id = System.currentTimeMillis(),
        name = when {
            acc != null -> tr("Chuyển khoản $acc", "Transfer $acc")
            bank -> tr("Mã chuyển khoản", "Payment QR")
            else -> ""
        },
        group = if (bank) tr("Ngân hàng", "Bank") else "",
        path = path,
        content = content,
    )
}

@Composable
private fun QrEditDialog(initial: QrCode, groups: List<String>, onDismiss: () -> Unit, onSave: (QrCode) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var group by remember { mutableStateOf(initial.group) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Lưu mã QR", "Save QR code")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QrPicture(initial, preferImage = false, Modifier.size(140.dp).align(Alignment.CenterHorizontally))
                if (initial.content.isEmpty()) {
                    Text(
                        tr("Không đọc được mã: app sẽ hiện nguyên ảnh.", "Couldn't read the code: the original image will be shown."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    name, { name = it },
                    label = { Text(tr("Tên (vd: QR sinh viên, Vietcombank...)", "Name (e.g. Student ID, My bank...)")) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    group, { group = it },
                    label = { Text(tr("Nhóm", "Group")) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    groups.forEach { g -> FilterChip(selected = group == g, onClick = { group = g }, label = { Text(g) }) }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(initial.copy(name = name.trim().ifBlank { tr("Mã QR", "QR code") }, group = group.trim())) },
            ) { Text(tr("Lưu", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Huỷ", "Cancel")) } },
    )
}

/** Hình mã QR: vẽ lại từ nội dung cho nét (nếu đọc được), không thì hiện ảnh gốc. */
@Composable
private fun QrPicture(code: QrCode, preferImage: Boolean, modifier: Modifier) {
    val matrix = remember(code.content) { code.content.takeIf { it.isNotEmpty() }?.let { QrStore.encode(it) } }
    if (matrix != null && !(preferImage && code.path.isNotEmpty())) {
        Canvas(modifier.background(Color.White)) {
            val n = matrix.width
            val cell = minOf(size.width, size.height) / n
            val ox = (size.width - cell * n) / 2
            val oy = (size.height - cell * n) / 2
            for (y in 0 until n) for (x in 0 until n) {
                if (matrix.get(x, y)) {
                    // +0.5px để các ô liền nhau không hở vạch trắng
                    drawRect(Color.Black, Offset(ox + x * cell, oy + y * cell), Size(cell + 0.5f, cell + 0.5f))
                }
            }
        }
    } else if (code.path.isNotEmpty()) {
        LocalImage(code.path, 2048, modifier.background(Color.White), ContentScale.Fit)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    }
}

/** Xem toàn màn hình: nền trắng, độ sáng tối đa, giữ màn hình sáng; vuốt ngang để đổi mã. */
@Composable
private fun QrViewer(list: List<QrCode>, start: Int, onClose: () -> Unit) {
    val ctx = LocalContext.current
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window) {
            window?.let { w ->
                w.attributes = w.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL }
                w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            // Cửa sổ dialog đóng là độ sáng tự về như cũ; chỉnh thêm cửa sổ activity cho chắc
            val act = ctx.findActivity()
            val before = act?.window?.attributes?.screenBrightness
            act?.window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL } }
            onDispose {
                act?.window?.let { w ->
                    w.attributes = w.attributes.apply {
                        screenBrightness = before ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
                }
            }
        }
        val pager = rememberPagerState(initialPage = start) { list.size }
        var original by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxSize().background(Color.White)) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                val c = list[page]
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 56.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(c.name, color = Color.Black, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    if (c.group.isNotBlank()) Text(c.group, color = Color.DarkGray, fontSize = 14.sp)
                    Spacer(Modifier.height(20.dp))
                    QrPicture(c, preferImage = original, Modifier.fillMaxWidth().aspectRatio(1f))
                    Spacer(Modifier.height(16.dp))
                    c.account?.let { acc ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("STK: $acc", "Account: $acc"), color = Color.Black, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                            TextButton(onClick = { copy(ctx, acc) }) { Text(tr("Sao chép", "Copy")) }
                        }
                    }
                    if (c.content.isNotEmpty() && c.path.isNotEmpty()) {
                        OutlinedButton(onClick = { original = !original }) {
                            Text(if (original) tr("Xem mã gọn", "Show clean code") else tr("Xem ảnh gốc", "Show original image"))
                        }
                    }
                    if (c.content.isNotEmpty() && c.account == null && !QrStore.isBankQr(c.content)) {
                        TextButton(onClick = { copy(ctx, c.content) }) {
                            Text(c.content, color = Color.DarkGray, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                        }
                    }
                }
            }
            IconButton(onClick = onClose, Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Icon(Icons.Default.Close, tr("Đóng", "Close"), tint = Color.Black)
            }
            if (list.size > 1) {
                Text(
                    "${pager.currentPage + 1}/${list.size}",
                    color = Color.Gray,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp),
                )
            }
        }
    }
}

private fun copy(ctx: Context, text: String) {
    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("QR", text))
    Toast.makeText(ctx, tr("Đã sao chép", "Copied"), Toast.LENGTH_SHORT).show()
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
