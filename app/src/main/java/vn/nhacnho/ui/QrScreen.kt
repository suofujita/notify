package vn.nhacnho.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.MoreVert
import vn.nhacnho.IncomingShare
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
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import vn.nhacnho.LinkHistory
import vn.nhacnho.Media
import vn.nhacnho.QrCode
import vn.nhacnho.QrStore
import vn.nhacnho.tr
import java.io.File

/** Nhóm gợi ý khi lưu mã. */
private fun defaultGroups() = listOf(tr("Sinh viên", "Student"), tr("Ngân hàng", "Bank"), tr("Khác", "Other"))

/** Mục "Mã QR": lưu QR sinh viên, QR chuyển khoản... mở nhanh toàn màn hình, sáng tối đa để người khác quét. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun QrScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { QrStore.load(ctx); LinkHistory.load(ctx) }
    val codes by QrStore.codes.collectAsState()
    val visits by LinkHistory.visits.collectAsState()

    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var addMenu by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf<QrCode?>(null) }
    var textInput by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<Long?>(null) }
    var menuFor by remember { mutableStateOf<Long?>(null) }
    var deleting by remember { mutableStateOf<QrCode?>(null) }
    var cameraFile by rememberSaveable { mutableStateOf<String?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 = Mã QR, 1 = Đường dẫn, 2 = Lịch sử link
    var linkDraft by remember { mutableStateOf<QrCode?>(null) }
    var scannedUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var scanPhoto by rememberSaveable { mutableStateOf(false) } // ảnh đang chụp là để quét mở link, không phải để lưu mã

    // Link chia sẻ từ app khác (Chrome, Facebook...) → tab Đường dẫn, mở sẵn hộp lưu
    val incomingLink by IncomingShare.link.collectAsState()
    LaunchedEffect(incomingLink) {
        incomingLink?.let { text ->
            IncomingShare.link.value = null
            tab = 1
            linkDraft = newLinkDraft(text)
        }
    }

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

    /** Nội dung vừa quét: link → lưu lịch sử + hỏi mở; mã khác (chuyển khoản, chữ...) → mở hộp lưu mã. */
    fun onScanned(content: String) {
        val url = if (QrStore.isBankQr(content)) null else QrStore.scannedUrl(content)
        if (url != null) {
            LinkHistory.scanned(ctx, url)
            scannedUrl = url
        } else {
            Toast.makeText(ctx, tr("Mã này không phải link, bạn có thể lưu lại", "This code isn't a link, you can save it"), Toast.LENGTH_LONG).show()
            tab = 0
            draft = newDraft(path = "", content = content)
        }
    }

    /** Đọc mã trong ảnh để mở link, không giữ lại ảnh. */
    fun scanImage(uri: Uri, cleanup: File? = null) {
        busy = true
        scope.launch {
            val content = withContext(Dispatchers.IO) {
                val path = Media.importImage(ctx, uri)
                cleanup?.delete()
                path?.let { p -> Media.decodeSampled(p, 2000)?.let { QrStore.decode(it) }.also { File(p).delete() } }
            }
            busy = false
            if (content == null) {
                Toast.makeText(ctx, tr("Không thấy mã QR trong ảnh này", "No QR code found in this image"), Toast.LENGTH_LONG).show()
            } else {
                onScanned(content)
            }
        }
    }

    val scanPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scanImage(uri)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) importImage(uri)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = cameraFile?.let { File(it) }
        cameraFile = null
        val forScan = scanPhoto
        scanPhoto = false
        if (ok && f != null && f.length() > 0) {
            if (forScan) scanImage(Uri.fromFile(f), cleanup = f) else importImage(Uri.fromFile(f), cleanup = f)
        } else {
            f?.delete()
        }
    }

    fun takePhoto(forScan: Boolean) {
        val f = File(File(ctx.filesDir, "images").apply { mkdirs() }, "qr_cam_${System.currentTimeMillis()}.jpg")
        cameraFile = f.absolutePath
        scanPhoto = forScan
        try {
            camera.launch(FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f))
        } catch (e: Exception) {
            cameraFile = null
            scanPhoto = false
            Toast.makeText(ctx, tr("Không mở được camera", "Couldn't open the camera"), Toast.LENGTH_SHORT).show()
        }
    }

    /** Trình quét của Google (qua Play Services, không cần quyền camera); máy không có thì chụp ảnh mã rồi đọc. */
    fun scanWithCamera() {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
        GmsBarcodeScanning.getClient(ctx, options).startScan()
            .addOnSuccessListener { code -> code.rawValue?.takeIf { it.isNotBlank() }?.let { onScanned(it) } }
            .addOnFailureListener {
                Toast.makeText(
                    ctx,
                    tr("Trình quét của Google chưa sẵn sàng, hãy chụp ảnh mã QR để đọc", "Google's scanner isn't ready, take a photo of the QR code instead"),
                    Toast.LENGTH_LONG,
                ).show()
                takePhoto(forScan = true)
            }
    }

    val groups = (defaultGroups() + codes.map { it.group }).filter { it.isNotBlank() }.distinct()
    val tabCodes = codes.filter { it.link == (tab == 1) }
    val shown = tabCodes.filter { filter == null || it.group == filter }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                listOf(tr("Mã QR", "QR codes"), tr("Đường dẫn", "Links"), tr("Lịch sử", "History")).forEachIndexed { i, l ->
                    SegmentedButton(
                        selected = tab == i,
                        onClick = { tab = i; filter = null },
                        shape = SegmentedButtonDefaults.itemShape(i, 3),
                        icon = {},
                    ) { Text(l, maxLines = 1) }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = { scanWithCamera() }, Modifier.weight(1f)) { Text(tr("📷 Quét mở link", "📷 Scan to open"), maxLines = 1) }
                OutlinedButton(onClick = {
                    scanPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text(tr("🖼 Từ ảnh", "🖼 From image"), maxLines = 1) }
            }
            val used = tabCodes.map { it.group }.filter { it.isNotBlank() }.distinct()
            if (tab != 2 && used.size > 1) {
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
            if (tab == 2) {
                LinkHistoryList(
                    visits,
                    onOpen = { openUrl(ctx, it) },
                    onCopy = { copy(ctx, it) },
                    onSave = { linkDraft = newLinkDraft(it) },
                    onDelete = { LinkHistory.delete(ctx, it) },
                    onClear = { LinkHistory.clear(ctx) },
                )
            } else if (tab == 1) {
                LinkList(
                    shown,
                    onShowQr = { viewing = it.id },
                    onEdit = { linkDraft = it },
                    onDelete = { deleting = it },
                )
            } else if (shown.isEmpty()) {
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
                                    IconButton(
                                        onClick = { menuFor = c.id },
                                        modifier = Modifier.size(34.dp).background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(50)),
                                    ) { Icon(Icons.Default.MoreVert, tr("Tuỳ chọn", "Options"), tint = Color.DarkGray) }
                                    DropdownMenu(expanded = menuFor == c.id, onDismissRequest = { menuFor = null }) {
                                        DropdownMenuItem(text = { Text(tr("📤 Chia sẻ", "📤 Share")) }, onClick = { menuFor = null; shareQr(ctx, c) })
                                        DropdownMenuItem(text = { Text(tr("✏️ Sửa tên / nhóm", "✏️ Edit name / group")) }, onClick = { menuFor = null; draft = c })
                                        DropdownMenuItem(text = { Text(tr("Lên trước", "Move up")) }, onClick = { menuFor = null; QrStore.move(ctx, c, -1) })
                                        DropdownMenuItem(text = { Text(tr("Xuống sau", "Move down")) }, onClick = { menuFor = null; QrStore.move(ctx, c, 1) })
                                        DropdownMenuItem(text = { Text(tr("🗑 Xoá", "🗑 Delete"), color = MaterialTheme.colorScheme.error) }, onClick = { menuFor = null; deleting = c })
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

        if (tab != 2) Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
            CatFab(
                onClick = { if (tab == 1) linkDraft = newLinkDraft(clipboardText(ctx)) else addMenu = true },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text(if (tab == 1) tr("Thêm đường dẫn", "Add link") else tr("Thêm mã QR", "Add QR code")) },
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
                        takePhoto(forScan = false)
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

    scannedUrl?.let { url ->
        ScannedLinkDialog(
            url,
            onOpen = { scannedUrl = null; openUrl(ctx, url) },
            onCopy = { copy(ctx, url) },
            onDismiss = { scannedUrl = null },
        )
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

    linkDraft?.let { d ->
        LinkEditDialog(
            initial = d,
            groups = codes.filter { it.link }.map { it.group }.filter { it.isNotBlank() }.distinct(),
            onDismiss = { linkDraft = null },
            onSave = { QrStore.save(ctx, it); linkDraft = null },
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
        if (start < 0) viewing = null else QrViewer(
            shown, start,
            onClose = { viewing = null },
            onEdit = { c -> viewing = null; if (c.link) linkDraft = c else draft = c },
            onDelete = { c -> viewing = null; deleting = c },
        )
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
private fun QrViewer(list: List<QrCode>, start: Int, onClose: () -> Unit, onEdit: (QrCode) -> Unit, onDelete: (QrCode) -> Unit) {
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
                    Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 56.dp, bottom = 120.dp),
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
                    QrStore.urlOf(c.content)?.let { url ->
                        Button(onClick = { openUrl(ctx, url) }) { Text(tr("🌐 Mở link", "🌐 Open link")) }
                    }
                    if (c.content.isNotEmpty() && c.account == null && !QrStore.isBankQr(c.content)) {
                        TextButton(onClick = { copy(ctx, c.content) }) {
                            Text(c.content, color = Color.DarkGray, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                        }
                    }
                }
            }
            // Thanh nút dưới: chia sẻ (sang app ngân hàng...), lưu ảnh, đổi tên, xoá
            val cur = list.getOrNull(pager.currentPage)
            if (cur != null) {
                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 44.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    QrAction("📤", if (cur.account != null || QrStore.isBankQr(cur.content)) tr("Gửi app NH", "To bank app") else tr("Chia sẻ", "Share")) { shareQr(ctx, cur) }
                    QrAction("💾", tr("Lưu ảnh", "Save image")) { saveQrToGallery(ctx, cur) }
                    QrAction("✏️", tr("Đổi tên", "Rename")) { onEdit(cur) }
                    QrAction("🗑", tr("Xoá", "Delete")) { onDelete(cur) }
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

private fun newLinkDraft(text: String): QrCode {
    val url = QrStore.urlOf(text)
    val title = if (url != null) text.replace(url, "").replace(url.removePrefix("https://"), "").trim().trim('-', '|', ':').trim() else ""
    return QrCode(
        id = System.currentTimeMillis(),
        name = title.take(80).ifEmpty { url?.let { runCatching { Uri.parse(it).host?.removePrefix("www.") }.getOrNull() }.orEmpty() },
        group = "",
        content = url ?: text.trim(),
        link = true,
    )
}

private fun clipboardText(ctx: Context): String {
    val t = runCatching {
        ctx.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()
    }.getOrNull().orEmpty()
    return if (QrStore.urlOf(t) != null) t else ""
}

/** Mở link bằng trình duyệt / app tương ứng và ghi vào lịch sử. */
private fun openUrl(ctx: Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url).normalizeScheme()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        LinkHistory.opened(ctx, url)
    } catch (e: Exception) {
        Toast.makeText(ctx, tr("Không mở được link", "Couldn't open the link"), Toast.LENGTH_SHORT).show()
    }
}

/** Tab "Đường dẫn": danh sách link đã lưu, chạm để mở. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LinkList(list: List<QrCode>, onShowQr: (QrCode) -> Unit, onEdit: (QrCode) -> Unit, onDelete: (QrCode) -> Unit) {
    val ctx = LocalContext.current
    if (list.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                tr(
                    "Chưa có đường dẫn nào.\nBấm \"Thêm đường dẫn\" (link đã sao chép sẽ tự điền), hoặc trong Chrome / Facebook bấm Chia sẻ → Nhắc nhở.\n\nChạm vào link để mở, giữ lâu để sửa.",
                    "No links yet.\nTap \"Add link\" (a copied link is filled in), or in Chrome / Facebook tap Share → NhacNho.\n\nTap a link to open it, long-press to edit.",
                ),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(list, key = { it.id }) { c ->
            var menu by remember { mutableStateOf(false) }
            Card(
                Modifier.fillMaxWidth().combinedClickable(
                    onClick = { QrStore.urlOf(c.content)?.let { openUrl(ctx, it) } ?: copy(ctx, c.content) },
                    onLongClick = { menu = true },
                ),
            ) {
                Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🔗", fontSize = 24.sp)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(c.name.ifBlank { c.content }, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(c.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (c.group.isNotBlank()) Text("🏷 ${c.group}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { copy(ctx, c.content) }) { Text("📋") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, tr("Tuỳ chọn", "Options")) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text(tr("🔳 Hiện mã QR", "🔳 Show as QR")) }, onClick = { menu = false; onShowQr(c) })
                            DropdownMenuItem(text = { Text(tr("📤 Chia sẻ", "📤 Share")) }, onClick = {
                                menu = false
                                ctx.startActivity(
                                    Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, c.content), null)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            })
                            DropdownMenuItem(text = { Text(tr("✏️ Sửa", "✏️ Edit")) }, onClick = { menu = false; onEdit(c) })
                            DropdownMenuItem(text = { Text(tr("🗑 Xoá", "🗑 Delete")) }, onClick = { menu = false; onDelete(c) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkEditDialog(initial: QrCode, groups: List<String>, onDismiss: () -> Unit, onSave: (QrCode) -> Unit) {
    var url by remember { mutableStateOf(initial.content) }
    var name by remember { mutableStateOf(initial.name) }
    var group by remember { mutableStateOf(initial.group) }
    val ok = url.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Lưu đường dẫn", "Save link")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    url, { url = it },
                    label = { Text(tr("Đường dẫn (link)", "Link (URL)")) },
                    placeholder = { Text("https://...") },
                    minLines = 2, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    name, { name = it },
                    label = { Text(tr("Tên (vd: Đăng ký học, Nhóm lớp...)", "Name (e.g. Course signup, Class group...)")) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(group, { group = it }, label = { Text(tr("Nhóm", "Group")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (groups.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        groups.forEach { g -> FilterChip(selected = group == g, onClick = { group = g }, label = { Text(g) }) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = ok, onClick = {
                val u = QrStore.urlOf(url) ?: url.trim()
                onSave(initial.copy(content = u, name = name.trim().ifBlank { Uri.parse(u).host?.removePrefix("www.") ?: u }, group = group.trim(), link = true))
            }) { Text(tr("Lưu", "Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Huỷ", "Cancel")) } },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QrAction(icon: String, label: String, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(14.dp)).combinedClickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(icon, fontSize = 24.sp)
        Text(label, color = Color.DarkGray, fontSize = 12.sp)
    }
}

/** Vẽ mã QR thành ảnh PNG (nền trắng, tên ở dưới); mã không đọc được thì dùng ảnh gốc. */
private fun qrImageFile(ctx: Context, c: QrCode): File? {
    val dir = File(ctx.filesDir, "qr_share").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val safe = c.name.replace(Regex("[^\\p{L}\\p{N}_ -]"), "_").ifBlank { "QR" }
    val out = File(dir, "$safe.png")
    val m = c.content.takeIf { it.isNotEmpty() }?.let { QrStore.encode(it) }
    if (m == null) {
        if (c.path.isEmpty()) return null
        return runCatching { File(c.path).copyTo(File(dir, "$safe.${c.path.substringAfterLast('.', "jpg")}"), overwrite = true) }.getOrNull()
    }
    val cell = 16
    val pad = 48
    val size = m.width * cell
    val bmp = android.graphics.Bitmap.createBitmap(size + pad * 2, size + pad * 2 + 70, android.graphics.Bitmap.Config.ARGB_8888)
    val cv = android.graphics.Canvas(bmp)
    cv.drawColor(android.graphics.Color.WHITE)
    val paint = android.graphics.Paint().apply { color = android.graphics.Color.BLACK }
    for (y in 0 until m.height) for (x in 0 until m.width) {
        if (m.get(x, y)) cv.drawRect((pad + x * cell).toFloat(), (pad + y * cell).toFloat(), (pad + (x + 1) * cell).toFloat(), (pad + (y + 1) * cell).toFloat(), paint)
    }
    val tp = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK; textSize = 40f; textAlign = android.graphics.Paint.Align.CENTER
    }
    cv.drawText(c.name.take(40), (bmp.width / 2).toFloat(), (size + pad + 60).toFloat(), tp)
    out.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    bmp.recycle()
    return out
}

/** Chia sẻ ảnh mã QR (chọn app ngân hàng, Zalo, Messenger...); QR chuyển khoản kèm số tài khoản. */
private fun shareQr(ctx: Context, c: QrCode) {
    val f = qrImageFile(ctx, c)
    if (f == null) {
        Toast.makeText(ctx, tr("Mã này không có ảnh để chia sẻ", "This code has no image to share"), Toast.LENGTH_SHORT).show()
        return
    }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    val text = listOfNotNull(c.name, c.account?.let { tr("STK: $it", "Account: $it") }, QrStore.urlOf(c.content)).joinToString("\n")
    val send = Intent(Intent.ACTION_SEND)
        .setType(if (f.name.endsWith(".png")) "image/png" else "image/*")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_TEXT, text)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        ctx.startActivity(Intent.createChooser(send, tr("Gửi mã QR", "Send QR code")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(ctx, tr("Không có app nào nhận ảnh", "No app can receive the image"), Toast.LENGTH_SHORT).show()
    }
}

/** Lưu ảnh mã QR vào Thư viện ảnh (Pictures/NhacNho) để mở trong app ngân hàng → Quét QR → Chọn ảnh. */
private fun saveQrToGallery(ctx: Context, c: QrCode) {
    val f = qrImageFile(ctx, c)
    if (f == null) {
        Toast.makeText(ctx, tr("Mã này không có ảnh", "This code has no image"), Toast.LENGTH_SHORT).show()
        return
    }
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
        // Android 9 trở xuống cần quyền bộ nhớ: dùng Chia sẻ → Lưu vào Ảnh thay thế
        shareQr(ctx, c)
        return
    }
    val ok = runCatching {
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "QR_${System.currentTimeMillis()}_${f.name}")
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, if (f.name.endsWith(".png")) "image/png" else "image/jpeg")
            put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/NhacNho")
        }
        val uri = ctx.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("insert")
        ctx.contentResolver.openOutputStream(uri)?.use { os -> f.inputStream().use { it.copyTo(os) } } ?: error("open")
    }.isSuccess
    Toast.makeText(
        ctx,
        if (ok) tr("Đã lưu vào Ảnh (Pictures/NhacNho). Mở app ngân hàng → Quét QR → chọn ảnh.", "Saved to Photos (Pictures/NhacNho). In your bank app: Scan QR → pick image.")
        else tr("Không lưu được ảnh", "Couldn't save the image"),
        Toast.LENGTH_LONG,
    ).show()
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
