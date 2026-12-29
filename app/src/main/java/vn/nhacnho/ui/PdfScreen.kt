package vn.nhacnho.ui

import android.graphics.Bitmap
import android.util.LruCache
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.nhacnho.AnnKind
import vn.nhacnho.Media
import vn.nhacnho.PdfAnn
import vn.nhacnho.PdfDoc
import vn.nhacnho.PdfImport
import vn.nhacnho.PdfPasswordNeeded
import vn.nhacnho.PdfEngine
import vn.nhacnho.PdfOutlineItem
import vn.nhacnho.PdfSource
import vn.nhacnho.copyPdfTo
import vn.nhacnho.pdfFileName
import vn.nhacnho.savePdfToDownloads
import vn.nhacnho.IncomingShare
import vn.nhacnho.tr
import android.net.Uri
import vn.nhacnho.PdfStore
import vn.nhacnho.exportAnnotatedPdf
import java.io.Closeable
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/** Mục "Đọc PDF": danh sách file đã mở + trình đọc có bút, tô sáng, ghi chú gõ chữ. */
@Composable
fun PdfScreen() {
    val ctx = LocalContext.current
    val store = remember { PdfStore.get(ctx) }
    val docs by store.docs.collectAsState()
    val scope = rememberCoroutineScope()
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<PdfDoc?>(null) }
    var renaming by remember { mutableStateOf<PdfDoc?>(null) }
    var deleting by remember { mutableStateOf<PdfDoc?>(null) }

    var error by remember { mutableStateOf<String?>(null) }
    var askPassword by remember { mutableStateOf<PdfImport.NeedPassword?>(null) }

    fun handle(r: PdfImport) {
        when (r) {
            is PdfImport.Ok -> openId = r.doc.id
            is PdfImport.Failed -> error = r.reason
            is PdfImport.NeedPassword -> askPassword = r
        }
    }

    fun importUri(uri: Uri) {
        importing = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { store.import(uri) }
            importing = false
            handle(r)
        }
    }

    // Có app nhận dạng file PDF là "application/octet-stream" (Zalo, Messenger, một số trình quản lý file)
    // nên cho chọn mọi loại file rồi tự kiểm tra có phải PDF không.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importUri(uri)
    }

    // PDF do app khác gửi sang ("Mở bằng" / "Chia sẻ" → Nhắc nhở)
    val incoming by IncomingShare.pdf.collectAsState()
    LaunchedEffect(incoming) {
        incoming?.let { IncomingShare.pdf.value = null; importUri(it) }
    }

    // Scan tài liệu (Google ML Kit) → lưu thành PDF trong mục này
    val scanner = rememberDocScanner { r -> handle(r) }
    val wantScan by IncomingShare.startScan.collectAsState()
    LaunchedEffect(wantScan) {
        if (wantScan) { IncomingShare.startScan.value = false; scanner() }
    }

    error?.let { msg ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text(tr("Không mở được PDF", "Couldn't open the PDF")) },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }

    askPassword?.let { req ->
        var pw by remember(req) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {},
            title = { Text(tr("PDF có mật khẩu", "Password-protected PDF")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (req.wrong) tr("Mật khẩu chưa đúng, nhập lại nhé.", "Wrong password, try again.")
                        else tr("Nhập mật khẩu để mở \"${req.name}\".", "Enter the password to open \"${req.name}\"."),
                    )
                    OutlinedTextField(
                        pw, { pw = it }, singleLine = true,
                        label = { Text(tr("Mật khẩu", "Password")) },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    askPassword = null
                    importing = true
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { store.unlock(req.path, req.name, pw) }
                        importing = false
                        handle(r)
                    }
                }, enabled = pw.isNotEmpty()) { Text(tr("Mở", "Open")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    askPassword = null
                    scope.launch(Dispatchers.IO) { store.discardPending(req.path) }
                }) { Text(tr("Huỷ", "Cancel")) }
            },
        )
    }

    docs.firstOrNull { it.id == openId }?.let { doc ->
        PdfReader(doc, onClose = { openId = null })
        return
    }

    val download = rememberPdfDownloader()

    Box(Modifier.fillMaxSize()) {
        if (docs.isEmpty()) {
            Text(
                tr(
                    "Chưa có file PDF nào.\nBấm \"Mở PDF\" để chọn file trong máy, hoặc \"Scan\" để chụp tài liệu giấy thành PDF,\nrồi ghi chú, tô sáng, vẽ trực tiếp lên trang.",
                    "No PDFs yet.\nTap \"Open PDF\" to pick a file, or \"Scan\" to turn paper documents into a PDF,\nthen annotate, highlight and draw on the pages.",
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(docs.sortedByDescending { it.openedAt }, key = { it.id }) { d ->
                    val notes = remember(d.id, d.openedAt) { store.annotationCount(d.id) }
                    Card(onClick = { openId = d.id }, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("📄", fontSize = 28.sp)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(d.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${d.pages} trang · đang ở trang ${d.lastPage + 1}" + if (notes > 0) " · $notes ghi chú" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box {
                                IconButton(onClick = { menuFor = d }) { Icon(Icons.Default.MoreVert, "Tuỳ chọn") }
                                DropdownMenu(expanded = menuFor?.id == d.id, onDismissRequest = { menuFor = null }) {
                                    DropdownMenuItem(text = { Text(tr("Tải về máy", "Download")) }, onClick = { menuFor = null; download(d) })
                                    DropdownMenuItem(text = { Text("Đổi tên") }, onClick = { menuFor = null; renaming = d })
                                    DropdownMenuItem(text = { Text("Xoá khỏi app") }, onClick = { menuFor = null; deleting = d })
                                }
                            }
                        }
                    }
                }
            }
        }
        CatFab(
            onClick = { scanner() },
            icon = { Text("📷") },
            text = { Text(tr("Scan", "Scan")) },
            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
        )
        CatFab(
            onClick = { if (!importing) picker.launch(arrayOf("application/pdf", "application/x-pdf", "application/octet-stream", "*/*")) },
            icon = {
                if (importing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.Add, null)
            },
            text = { Text(if (importing) tr("Đang mở…", "Opening…") else tr("Mở PDF", "Open PDF")) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }

    renaming?.let { d ->
        var name by remember(d.id) { mutableStateOf(d.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Đổi tên") },
            text = { OutlinedTextField(name, { name = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = { if (name.isNotBlank()) store.rename(d.id, name.trim()); renaming = null }) { Text("Lưu") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Huỷ") } },
        )
    }
    deleting?.let { d ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Xoá \"${d.name}\"?") },
            text = { Text("Bản sao PDF trong app và toàn bộ ghi chú của file này sẽ bị xoá. File gốc trong máy không bị ảnh hưởng.") },
            confirmButton = { TextButton(onClick = { store.delete(d.id); deleting = null }) { Text("Xoá") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Huỷ") } },
        )
    }
}

// ---------------------------------------------------------------- Trình đọc

private enum class Tool(val icon: String, val label: String) {
    SCROLL("✋", "Cuộn"),
    PEN("✏️", "Bút"),
    HIGHLIGHT("🖍", "Tô sáng"),
    TEXT("🔤", "Gõ chữ"),
    ERASER("🧽", "Tẩy"),
}

private val PEN_COLORS = listOf(0xFF212121, 0xFFD32F2F, 0xFF1565C0, 0xFF2E7D32)
private val HL_COLORS = listOf(0xFFFFEB3B, 0xFF76FF03, 0xFFFF80AB, 0xFF40C4FF)
private val TEXT_COLORS = listOf(0xFFD32F2F, 0xFF1565C0, 0xFF212121, 0xFF2E7D32)
private val PEN_WIDTHS = listOf(0.003f, 0.006f, 0.012f)
private val TEXT_SIZES = listOf(0.018f, 0.025f, 0.035f)
private const val HL_WIDTH = 0.022f
private val ZOOMS = listOf(1f, 1.5f, 2f, 3f)

@Composable
private fun PdfReader(doc: PdfDoc, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { PdfStore.get(ctx) }
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onClose)

    var failed by remember(doc.path) { mutableStateOf<String?>(null) }
    val pages by produceState<PdfPages?>(null, doc.path) {
        val r = withContext(Dispatchers.IO) {
            try {
                PdfPages(File(doc.path), doc.password) to null
            } catch (e: PdfPasswordNeeded) {
                null to tr("File PDF có mật khẩu. Hãy xoá mục này rồi mở lại file để nhập mật khẩu.", "The PDF is password-protected. Remove it and open the file again to enter the password.")
            } catch (e: Throwable) {
                null to if (!File(doc.path).exists()) tr("Bản sao của file trong app đã bị mất. Hãy xoá mục này và mở lại file gốc.", "The app's copy of this file is missing. Remove it and open the original again.")
                else tr("File PDF bị hỏng hoặc định dạng không được hỗ trợ.", "The PDF is damaged or its format isn't supported.") +
                    "\n\n(${e.javaClass.simpleName}: ${e.message.orEmpty().take(120)})"
            }
        }
        value = r.first
        failed = r.second
        // Đóng file khi rời trình đọc. (Trước đây onDispose đọc lại biến `pages` nên đóng nhầm
        // chính file vừa mở xong → mọi trang trắng / quay mãi, đó là lỗi "không đọc được PDF".)
        val opened = r.first
        if (opened != null) awaitDispose { opened.close() }
    }

    val list = rememberLazyListState(initialFirstVisibleItemIndex = doc.topPage.coerceIn(0, (doc.pages - 1).coerceAtLeast(0)))
    // Trang đang xem = trang nằm ngay dưới mép trên màn hình một chút; cuộn hết file thì là trang cuối
    val curPage by remember(doc.id) {
        derivedStateOf {
            val info = list.layoutInfo
            val line = info.viewportStartOffset + (info.viewportEndOffset - info.viewportStartOffset) / 4
            when {
                info.visibleItemsInfo.isEmpty() -> list.firstVisibleItemIndex
                !list.canScrollForward -> info.totalItemsCount - 1
                else -> info.visibleItemsInfo.firstOrNull { it.offset + it.size > line }?.index ?: list.firstVisibleItemIndex
            }
        }
    }
    // Chỉ lưu sau khi đã cuộn về chỗ cũ, để không ghi đè vị trí cũ bằng vị trí tạm lúc mới mở
    var restored by remember(doc.id) { mutableStateOf(false) }
    fun savePos() {
        if (!restored) return
        val top = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == list.firstVisibleItemIndex } ?: return
        store.touch(doc.id, curPage, top.index, (list.firstVisibleItemScrollOffset.toFloat() / top.size.coerceAtLeast(1)).coerceIn(0f, 1f))
    }
    // Nhớ chỗ đang đọc: khi dừng cuộn, mỗi lần sửa ghi chú, và khi rời trình đọc
    LaunchedEffect(doc.id, restored) {
        if (restored) {
            snapshotFlow { list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }.collectLatest { delay(700); savePos() }
        }
    }
    DisposableEffect(doc.id) { onDispose { savePos() } }

    val anns = remember(doc.id) { mutableStateListOf<PdfAnn>().apply { addAll(store.annotations(doc.id)) } }
    val undo = remember(doc.id) { mutableStateListOf<List<PdfAnn>>() }
    fun commit(list: List<PdfAnn>) {
        undo.add(anns.toList())
        if (undo.size > 100) undo.removeAt(0)
        anns.clear()
        anns.addAll(list)
        store.saveAnnotations(doc.id, list)
        savePos()
    }

    var tool by rememberSaveable { mutableStateOf(Tool.SCROLL) }
    var penColor by rememberSaveable { mutableIntStateOf(PEN_COLORS[1].toInt()) }
    var hlColor by rememberSaveable { mutableIntStateOf(HL_COLORS[0].toInt()) }
    var textColor by rememberSaveable { mutableIntStateOf(TEXT_COLORS[0].toInt()) }
    var penWidth by rememberSaveable { mutableFloatStateOf(PEN_WIDTHS[1]) }
    var textSize by rememberSaveable { mutableFloatStateOf(TEXT_SIZES[1]) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var menu by remember { mutableStateOf(false) }
    var editingText by remember { mutableStateOf<PdfAnn?>(null) }
    var showList by remember { mutableStateOf(false) }
    var jump by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }

    var showOutline by remember { mutableStateOf(false) }
    // Mục lục (bookmark) có sẵn trong file; null = đang đọc
    val outline by produceState<List<PdfOutlineItem>?>(null, pages) {
        value = pages?.let { p -> withContext(Dispatchers.IO) { p.outline() } }
    }
    val download = rememberPdfDownloader()

    Column(Modifier.fillMaxSize()) {
        // Thanh trên: quay lại, tên file, trang, phóng to, menu
        Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.ArrowBack, "Quay lại") }
            Text(doc.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { jump = true }) { Text("${curPage + 1}/${doc.pages}") }
            TextButton(
                onClick = { zoom = ZOOMS[(ZOOMS.indexOf(zoom) + 1).mod(ZOOMS.size)] },
            ) { Text("🔍 ${if (zoom % 1f == 0f) zoom.toInt() else zoom}x") }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Thêm") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(tr("Mục lục", "Contents")) }, onClick = { menu = false; showOutline = true })
                    DropdownMenuItem(text = { Text(tr("Tải PDF về máy", "Download PDF")) }, onClick = { menu = false; download(doc) })
                    DropdownMenuItem(text = { Text("Danh sách ghi chú") }, onClick = { menu = false; showList = true })
                    DropdownMenuItem(
                        text = { Text("Xuất / gửi PDF kèm ghi chú") },
                        onClick = {
                            menu = false
                            exporting = true
                            scope.launch {
                                val f = withContext(Dispatchers.IO) { runCatching { exportAnnotatedPdf(ctx, doc, anns.toList()) }.getOrNull() }
                                exporting = false
                                if (f == null) Toast.makeText(ctx, "Không xuất được PDF", Toast.LENGTH_SHORT).show()
                                else Media.share(ctx, f.absolutePath, "application/pdf", "Gửi PDF kèm ghi chú")
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Xoá ghi chú trang ${curPage + 1}") },
                        enabled = anns.any { it.page == curPage },
                        onClick = { menu = false; commit(anns.filter { it.page != curPage }) },
                    )
                }
            }
        }
        // Thanh công cụ
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(selected = false, onClick = { showOutline = true }, label = { Text(tr("📑 Mục lục", "📑 Contents")) })
            Tool.entries.forEach { t ->
                FilterChip(selected = tool == t, onClick = { tool = t }, label = { Text("${t.icon} ${t.label}") })
            }
            TextButton(
                enabled = undo.isNotEmpty(),
                onClick = {
                    val prev = undo.removeAt(undo.lastIndex)
                    anns.clear(); anns.addAll(prev); store.saveAnnotations(doc.id, prev)
                    savePos()
                },
            ) { Text("↶ Hoàn tác") }
        }
        // Màu + độ dày theo công cụ
        when (tool) {
            Tool.PEN -> OptionRow(PEN_COLORS, penColor, { penColor = it }, PEN_WIDTHS, penWidth, { penWidth = it }, listOf("Mảnh", "Vừa", "Đậm"))
            Tool.HIGHLIGHT -> OptionRow(HL_COLORS, hlColor, { hlColor = it })
            Tool.TEXT -> OptionRow(TEXT_COLORS, textColor, { textColor = it }, TEXT_SIZES, textSize, { textSize = it }, listOf("Nhỏ", "Vừa", "To"))
            Tool.ERASER -> Hint("Chạm hoặc kéo qua nét vẽ / ghi chú để xoá.")
            Tool.SCROLL -> {}
        }
        if (tool == Tool.TEXT) Hint("Chạm vào chỗ muốn ghi chú trên trang. Chạm vào ghi chú cũ để sửa.")
        if (tool == Tool.PEN || tool == Tool.HIGHLIGHT) Hint("Đang vẽ: chọn ✋ Cuộn để lướt trang.")
        HorizontalDivider()

        val p = pages
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF9E9E9E))) {
            if (p == null) {
                val why = failed
                if (why != null) {
                    Column(
                        Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(why, color = Color.White, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        androidx.compose.material3.Button(onClick = { Media.open(ctx, doc.path, "application/pdf") }) {
                            Text(tr("Mở bằng app khác", "Open with another app"))
                        }
                    }
                } else {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                }
                return@BoxWithConstraints
            }
            val density = LocalDensity.current
            val pageW = maxWidth * zoom
            val pageWpx = with(density) { pageW.roundToPx() }
            // Mở lại đúng chỗ đang đọc dở, kể cả giữa trang
            LaunchedEffect(p) {
                if (!restored) {
                    val top = doc.topPage.coerceIn(0, (p.count - 1).coerceAtLeast(0))
                    list.scrollToItem(top, (doc.topFrac * pageWpx * p.aspect(top)).roundToInt())
                    restored = true
                }
            }
            Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                LazyColumn(
                    state = list,
                    userScrollEnabled = tool == Tool.SCROLL || tool == Tool.TEXT,
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.width(pageW).fillMaxHeight(),
                ) {
                    items(p.count, key = { it }) { i ->
                        PdfPageView(
                            pages = p,
                            index = i,
                            widthPx = pageWpx,
                            anns = anns.filter { it.page == i },
                            tool = tool,
                            penColor = penColor,
                            penWidth = penWidth,
                            hlColor = hlColor,
                            onAdd = { commit(anns + it) },
                            onErase = { ids -> if (ids.isNotEmpty()) commit(anns.filter { it.id !in ids }) },
                            onTapPoint = { x, y ->
                                val aspect = p.aspect(i)
                                val hit = anns.filter { it.page == i && it.kind == AnnKind.TEXT }
                                    .minByOrNull { it.distanceTo(x, y, aspect) }
                                    ?.takeIf { it.distanceTo(x, y, aspect) < 0.015f }
                                when {
                                    hit != null -> editingText = hit
                                    tool == Tool.TEXT -> editingText = PdfAnn(
                                        id = System.nanoTime(), page = i, kind = AnnKind.TEXT,
                                        color = textColor, width = textSize, x = x, y = y,
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    editingText?.let { a ->
        TextNoteDialog(
            initial = a,
            isNew = anns.none { it.id == a.id },
            onDismiss = { editingText = null },
            onSave = { upd ->
                editingText = null
                commit(if (anns.any { it.id == upd.id }) anns.map { if (it.id == upd.id) upd else it } else anns + upd)
            },
            onDelete = { editingText = null; commit(anns.filter { it.id != a.id }) },
        )
    }

    if (showOutline) {
        OutlineDialog(
            items = if (failed != null) emptyList() else outline,
            curPage = curPage,
            onDismiss = { showOutline = false },
            onPick = { page -> showOutline = false; scope.launch { list.scrollToItem(page) } },
        )
    }

    if (showList) {
        AlertDialog(
            onDismissRequest = { showList = false },
            title = { Text("Ghi chú trong file") },
            text = {
                val byPage = anns.groupBy { it.page }.toSortedMap()
                if (byPage.isEmpty()) {
                    Text("Chưa có ghi chú nào.")
                } else {
                    LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        byPage.forEach { (page, l) ->
                            item(key = page) {
                                Column(
                                    Modifier.fillMaxWidth().clickable {
                                        showList = false
                                        scope.launch { list.scrollToItem(page) }
                                    }.padding(vertical = 8.dp),
                                ) {
                                    Text("Trang ${page + 1}", style = MaterialTheme.typography.titleSmall)
                                    l.filter { it.kind == AnnKind.TEXT }.forEach {
                                        Text("• ${it.text}", maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    }
                                    val marks = buildList {
                                        l.count { it.kind == AnnKind.HIGHLIGHT }.takeIf { it > 0 }?.let { add("$it chỗ tô sáng") }
                                        l.count { it.kind == AnnKind.PEN }.takeIf { it > 0 }?.let { add("$it nét bút") }
                                    }
                                    if (marks.isNotEmpty()) {
                                        Text(marks.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showList = false }) { Text("Đóng") } },
        )
    }

    if (jump) {
        var s by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { jump = false },
            title = { Text("Đến trang (1–${doc.pages})") },
            text = {
                OutlinedTextField(s, { s = it.filter(Char::isDigit) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            },
            confirmButton = {
                TextButton(onClick = {
                    jump = false
                    s.toIntOrNull()?.let { n -> scope.launch { list.scrollToItem((n - 1).coerceIn(0, doc.pages - 1)) } }
                }) { Text("Đến") }
            },
            dismissButton = { TextButton(onClick = { jump = false }) { Text("Huỷ") } },
        )
    }

    if (exporting) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                    Spacer(Modifier.width(16.dp))
                    Text("Đang tạo PDF kèm ghi chú…")
                }
            },
        )
    }
}

/** Mục lục của file: bấm vào chương / mục để nhảy đến trang, bấm ▸ để mở các mục con. */
@Composable
private fun OutlineDialog(items: List<PdfOutlineItem>?, curPage: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Mục lục", "Contents")) },
        text = {
            when {
                items == null -> CircularProgressIndicator(Modifier.size(32.dp))
                items.isEmpty() -> Text(
                    tr(
                        "File này không có sẵn mục lục (bookmark), thường gặp ở bản scan. Bạn có thể bấm vào số trang ở góc trên để nhảy đến trang cần đọc.",
                        "This file has no built-in contents (bookmarks), which is common for scans. Tap the page number at the top to jump to a page.",
                    ),
                )
                else -> OutlineList(items, curPage, onPick)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Đóng", "Close")) } },
    )
}

@Composable
private fun OutlineList(items: List<PdfOutlineItem>, curPage: Int, onPick: (Int) -> Unit) {
    val current = remember(items) { currentOutlineIndex(items, curPage) }
    // Mục lục ngắn thì mở hết; dài thì chỉ mở nhánh đang đọc
    val open = remember(items) {
        mutableStateListOf<Boolean>().apply {
            val single = items.count { it.level == 0 } == 1
            addAll(items.map { items.size <= 40 || (single && it.level == 0) })
            var level = items.getOrNull(current)?.level ?: 0
            for (i in current - 1 downTo 0) {
                if (items[i].level < level) { this[i] = true; level = items[i].level }
            }
        }
    }
    val rows by remember(items) { derivedStateOf { visibleOutline(items, open) } }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (rows.indexOf(current) - 2).coerceAtLeast(0))
    LazyColumn(Modifier.heightIn(max = 480.dp), state = state) {
        items(rows, key = { it }) { i ->
            val it = items[i]
            val hasChild = i + 1 < items.size && items[i + 1].level > it.level
            Row(
                Modifier.fillMaxWidth()
                    .background(if (i == current) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent, RoundedCornerShape(8.dp))
                    .clickable(enabled = it.page >= 0) { onPick(it.page) }
                    .padding(start = (it.level.coerceAtMost(5) * 14).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(40.dp).let { m -> if (hasChild) m.clickable { open[i] = !open[i] } else m },
                    contentAlignment = Alignment.Center,
                ) { if (hasChild) Text(if (open[i]) "▾" else "▸", fontSize = 18.sp) }
                Text(
                    it.title,
                    Modifier.weight(1f).padding(vertical = 10.dp),
                    style = if (it.level == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (it.page >= 0) {
                    Text(
                        "${it.page + 1}",
                        Modifier.padding(horizontal = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Mục đang đọc: mục có trang gần nhất không vượt quá trang hiện tại (-1 nếu chưa tới mục nào). */
internal fun currentOutlineIndex(items: List<PdfOutlineItem>, curPage: Int): Int {
    val page = items.filter { it.page in 0..curPage }.maxOfOrNull { it.page } ?: return -1
    return items.indexOfLast { it.page == page }
}

/** Vị trí các dòng đang hiện, bỏ các mục con của nhánh đang thu gọn. */
internal fun visibleOutline(items: List<PdfOutlineItem>, open: List<Boolean>): List<Int> = buildList {
    var hideBelow = Int.MAX_VALUE
    items.forEachIndexed { i, it ->
        if (it.level > hideBelow) return@forEachIndexed
        add(i)
        hideBelow = if (open[i]) Int.MAX_VALUE else it.level
    }
}

/**
 * Tải PDF về máy (thư mục Tải xuống). File có ghi chú thì hỏi muốn bản kèm ghi chú hay file gốc.
 * Android 9 trở xuống: mở hộp chọn nơi lưu của hệ thống để không phải xin quyền bộ nhớ.
 */
@Composable
private fun rememberPdfDownloader(): (PdfDoc) -> Unit {
    val ctx = LocalContext.current
    val store = remember { PdfStore.get(ctx) }
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf<PdfDoc?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pending by rememberSaveable { mutableStateOf<String?>(null) }

    fun report(ok: Boolean, where: String) = Toast.makeText(
        ctx, if (ok) where else tr("Không lưu được PDF", "Couldn't save the PDF"), Toast.LENGTH_LONG,
    ).show()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val src = pending
        pending = null
        if (uri != null && src != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { runCatching { copyPdfTo(ctx, File(src), uri) }.isSuccess }
                report(ok, tr("Đã lưu PDF", "PDF saved"))
            }
        }
    }

    fun save(d: PdfDoc, withNotes: Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            val name = pdfFileName(d.name, if (withNotes) "_ghichu" else "")
            val src = withContext(Dispatchers.IO) {
                runCatching { if (withNotes) exportAnnotatedPdf(ctx, d, store.annotations(d.id)) else File(d.path) }.getOrNull()
            }
            when {
                src == null || !src.exists() -> report(false, "")
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q -> {
                    val ok = withContext(Dispatchers.IO) { runCatching { savePdfToDownloads(ctx, src, name) }.isSuccess }
                    report(ok, tr("Đã lưu vào thư mục Tải xuống (Download): $name", "Saved to Downloads: $name"))
                }
                else -> {
                    pending = src.absolutePath
                    runCatching { picker.launch(name) }.onFailure { pending = null; report(false, "") }
                }
            }
            busy = false
        }
    }

    asking?.let { d ->
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text(tr("Tải PDF về máy", "Download PDF")) },
            text = {
                Text(
                    tr(
                        "Kèm ghi chú: có mọi nét vẽ, tô sáng, ghi chú; các trang được lưu thành ảnh nên không còn mục lục và không chọn được chữ.\n\nFile gốc: giữ nguyên như lúc mở, không có ghi chú.",
                        "With notes: includes all drawings, highlights and notes; pages become images, so contents and text selection are lost.\n\nOriginal: the file as you opened it, without notes.",
                    ),
                )
            },
            confirmButton = { TextButton(onClick = { asking = null; save(d, true) }) { Text(tr("Kèm ghi chú", "With notes")) } },
            dismissButton = { TextButton(onClick = { asking = null; save(d, false) }) { Text(tr("File gốc", "Original")) } },
        )
    }
    if (busy) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                    Spacer(Modifier.width(16.dp))
                    Text(tr("Đang lưu PDF…", "Saving PDF…"))
                }
            },
        )
    }
    return { d -> if (store.annotationCount(d.id) > 0) asking = d else save(d, false) }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
    )
}

@Composable
private fun OptionRow(
    colors: List<Long>,
    color: Int,
    onColor: (Int) -> Unit,
    sizes: List<Float> = emptyList(),
    size: Float = 0f,
    onSize: (Float) -> Unit = {},
    sizeLabels: List<String> = emptyList(),
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        colors.forEach { c ->
            val selected = c.toInt() == color
            Box(
                Modifier.size(28.dp)
                    .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                    .padding(4.dp)
                    .background(Color(c), CircleShape)
                    .clickable { onColor(c.toInt()) },
            )
        }
        if (sizes.isNotEmpty()) Spacer(Modifier.width(8.dp))
        sizes.forEachIndexed { i, s ->
            FilterChip(selected = s == size, onClick = { onSize(s) }, label = { Text(sizeLabels.getOrElse(i) { "$i" }) })
        }
    }
}

@Composable
private fun PdfPageView(
    pages: PdfPages,
    index: Int,
    widthPx: Int,
    anns: List<PdfAnn>,
    tool: Tool,
    penColor: Int,
    penWidth: Float,
    hlColor: Int,
    onAdd: (PdfAnn) -> Unit,
    onErase: (Set<Long>) -> Unit,
    onTapPoint: (Float, Float) -> Unit,
) {
    val aspect = pages.aspect(index)
    var pageFailed by remember(index, widthPx) { mutableStateOf<String?>(null) }
    val bmp by produceState<ImageBitmap?>(null, index, widthPx) {
        val r = pages.render(index, widthPx)
        value = r.getOrNull()
        if (r.isFailure) pageFailed = r.exceptionOrNull()?.let { "${it.javaClass.simpleName}: ${it.message.orEmpty().take(160)}" } ?: "?"
    }
    val current = remember { mutableStateListOf<Float>() }
    val density = LocalDensity.current

    // Dùng giá trị mới nhất bên trong pointerInput mà không phải khởi động lại cử chỉ
    val latestAnns by androidx.compose.runtime.rememberUpdatedState(anns)
    val latestAdd by androidx.compose.runtime.rememberUpdatedState(onAdd)
    val latestErase by androidx.compose.runtime.rememberUpdatedState(onErase)
    val latestTap by androidx.compose.runtime.rememberUpdatedState(onTapPoint)

    Box(
        Modifier.fillMaxWidth().aspectRatio(1f / aspect).background(Color.White)
            .pointerInput(tool, penColor, penWidth, hlColor) {
                val w = size.width.toFloat()
                val h = size.height.toFloat()
                when (tool) {
                    Tool.PEN, Tool.HIGHLIGHT -> detectDragGestures(
                        onDragStart = { o -> current.clear(); current.add(o.x / w); current.add(o.y / h) },
                        onDrag = { change, _ ->
                            change.consume()
                            current.add((change.position.x / w).coerceIn(0f, 1f))
                            current.add((change.position.y / h).coerceIn(0f, 1f))
                        },
                        onDragEnd = {
                            val pts = if (tool == Tool.HIGHLIGHT) straighten(current.toList(), HL_WIDTH / aspect) else current.toList()
                            if (pts.size >= 4) {
                                latestAdd(
                                    PdfAnn(
                                        id = System.nanoTime(), page = index,
                                        kind = if (tool == Tool.PEN) AnnKind.PEN else AnnKind.HIGHLIGHT,
                                        color = if (tool == Tool.PEN) penColor else hlColor,
                                        width = if (tool == Tool.PEN) penWidth else HL_WIDTH,
                                        points = simplify(pts),
                                    ),
                                )
                            }
                            current.clear()
                        },
                        onDragCancel = { current.clear() },
                    )
                    Tool.ERASER -> awaitEachGesture {
                        val down = awaitFirstDown()
                        val removed = mutableSetOf<Long>()
                        fun hitAt(o: Offset) {
                            latestAnns.filter { it.id !in removed && it.distanceTo(o.x / w, o.y / h, aspect) < 0.012f }
                                .forEach { removed += it.id }
                        }
                        hitAt(down.position)
                        down.consume()
                        while (true) {
                            val ev = awaitPointerEvent()
                            val c = ev.changes.firstOrNull() ?: break
                            if (!c.pressed) break
                            hitAt(c.position)
                            c.consume()
                        }
                        latestErase(removed)
                    }
                    Tool.TEXT, Tool.SCROLL -> detectTapGestures { o -> latestTap(o.x / w, o.y / h) }
                }
            },
    ) {
        val b = bmp
        if (b != null) {
            Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        } else if (pageFailed != null) {
            Column(Modifier.align(Alignment.Center).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr("⚠️ Không hiển thị được trang ${index + 1}", "⚠️ Couldn't render page ${index + 1}"), color = Color.Gray)
                // Chi tiết lỗi kỹ thuật: chụp màn hình gửi lại để biết nguyên nhân
                Text(pageFailed.orEmpty(), color = Color.Gray, fontSize = 11.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        } else {
            CircularProgressIndicator(Modifier.align(Alignment.Center).size(32.dp))
        }
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            anns.forEach { a ->
                when (a.kind) {
                    AnnKind.HIGHLIGHT -> drawPath(
                        pathOf(a.points, w, h), Color(a.color).copy(alpha = 0.4f),
                        style = Stroke(a.width * w, cap = StrokeCap.Square, join = StrokeJoin.Round),
                        blendMode = BlendMode.Multiply,
                    )
                    AnnKind.PEN -> drawPath(
                        pathOf(a.points, w, h), Color(a.color),
                        style = Stroke(a.width * w, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    AnnKind.TEXT -> {}
                }
            }
            if (current.size >= 2) {
                val pts = current.toList()
                if (tool == Tool.HIGHLIGHT) {
                    drawPath(
                        pathOf(pts, w, h), Color(hlColor).copy(alpha = 0.4f),
                        style = Stroke(HL_WIDTH * w, cap = StrokeCap.Square, join = StrokeJoin.Round),
                        blendMode = BlendMode.Multiply,
                    )
                } else {
                    drawPath(
                        pathOf(pts, w, h), Color(penColor),
                        style = Stroke(penWidth * w, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }
        // Ghi chú gõ chữ
        anns.filter { it.kind == AnnKind.TEXT }.forEach { a ->
            val fs = with(density) { (a.width * widthPx).toSp() }
            val pad = with(density) { (a.width * widthPx * 0.25f).toDp() }
            Text(
                a.text,
                color = Color(a.color),
                fontSize = fs,
                lineHeight = fs * 1.2f,
                modifier = Modifier
                    .offset { IntOffset((a.x * widthPx).roundToInt(), (a.y * widthPx * aspect).roundToInt()) }
                    .widthIn(max = with(density) { ((1f - a.x) * widthPx).toDp() })
                    .background(Color(0xC8FFF9C4), RoundedCornerShape(pad))
                    .padding(horizontal = pad),
            )
        }
        Text(
            "${index + 1}",
            fontSize = 11.sp,
            color = Color.Gray,
            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
        )
    }
}

@Composable
private fun TextNoteDialog(initial: PdfAnn, isNew: Boolean, onDismiss: () -> Unit, onSave: (PdfAnn) -> Unit, onDelete: () -> Unit) {
    var text by remember(initial.id) { mutableStateOf(initial.text) }
    var color by remember(initial.id) { mutableIntStateOf(initial.color) }
    var size by remember(initial.id) { mutableFloatStateOf(initial.width) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Thêm ghi chú (trang ${initial.page + 1})" else "Sửa ghi chú") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), placeholder = { Text("Gõ ghi chú…") }, minLines = 2)
                OptionRow(TEXT_COLORS, color, { color = it }, TEXT_SIZES, size, { size = it }, listOf("Nhỏ", "Vừa", "To"))
            }
        },
        confirmButton = {
            TextButton(
                enabled = text.isNotBlank(),
                onClick = { onSave(initial.copy(text = text.trimEnd(), color = color, width = size)) },
            ) { Text("Lưu") }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = onDelete) { Text("Xoá", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Huỷ") }
            }
        },
    )
}

private fun pathOf(pts: List<Float>, w: Float, h: Float) = Path().apply {
    if (pts.size < 2) return@apply
    moveTo(pts[0] * w, pts[1] * h)
    if (pts.size == 2) lineTo(pts[0] * w + 0.1f, pts[1] * h)
    var i = 2
    while (i + 1 < pts.size) {
        lineTo(pts[i] * w, pts[i + 1] * h)
        i += 2
    }
}

/** Nét tô gần như nằm ngang → kéo thẳng thành một đường ngang (dễ tô đúng dòng chữ). */
private fun straighten(pts: List<Float>, maxDy: Float): List<Float> {
    if (pts.size < 4) return pts
    val xs = pts.filterIndexed { i, _ -> i % 2 == 0 }
    val ys = pts.filterIndexed { i, _ -> i % 2 == 1 }
    if ((ys.max() - ys.min()) > maxDy * 1.5f) return pts
    val y = ys.average().toFloat()
    return listOf(xs.min(), y, xs.max(), y)
}

/** Bỏ bớt điểm quá sát nhau để file ghi chú gọn. */
private fun simplify(pts: List<Float>): List<Float> {
    if (pts.size <= 4) return pts
    val out = mutableListOf(pts[0], pts[1])
    var i = 2
    while (i + 1 < pts.size) {
        val dx = pts[i] - out[out.size - 2]
        val dy = pts[i + 1] - out[out.size - 1]
        if (abs(dx) + abs(dy) > 0.002f || i + 2 >= pts.size) {
            out += pts[i]; out += pts[i + 1]
        }
        i += 2
    }
    return out
}

/** Trang PDF cho trình đọc: mở qua [PdfEngine] (PDFium kèm app, dự phòng PdfRenderer của Android). */
private class PdfPages(file: File, password: String?) : Closeable {
    private val lock = Any()
    private val src: PdfSource = PdfEngine.open(file, password)
    private var closed = false
    val count = src.count
    // Một trang lỗi không làm hỏng cả file: trang nào không đọc được kích thước thì coi như khổ A4
    private val aspects = FloatArray(count) { i ->
        runCatching { src.pageSize(i).let { (w, h) -> if (w > 0 && h > 0) h.toFloat() / w else 1.414f } }.getOrDefault(1.414f)
    }
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 6).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Cao / rộng của trang. */
    fun aspect(i: Int): Float = aspects.getOrElse(i) { 1.414f }

    /** Mục lục có sẵn trong file; lỗi thì coi như không có. */
    fun outline(): List<PdfOutlineItem> = synchronized(lock) {
        if (closed) emptyList()
        else runCatching { src.outline() }
            .onFailure { android.util.Log.w("PdfReader", "outline failed", it) }
            .getOrDefault(emptyList())
    }

    /** Vẽ trang [i] rộng [widthPx]; thất bại thì trả lỗi để hiện ra cho dễ biết nguyên nhân. */
    suspend fun render(i: Int, widthPx: Int): Result<ImageBitmap> = withContext(Dispatchers.IO) {
        val w = widthPx.coerceIn(200, 1600)
        val key = "$i:$w"
        synchronized(lock) {
            if (closed) return@withContext Result.failure(IllegalStateException("document closed"))
            cache.get(key)?.let { return@withContext Result.success(it.asImageBitmap()) }
            var lastError: Throwable? = null
            // Thiếu bộ nhớ thì thử lại với ảnh nhỏ hơn
            for (scale in listOf(1f, 0.6f, 0.35f)) {
                try {
                    // Trang rất dài/hẹp: giới hạn kích thước ảnh để không hết bộ nhớ (văng app)
                    var bw = (w * scale).roundToInt().coerceAtLeast(100)
                    var h = (bw * aspect(i)).roundToInt().coerceAtLeast(1)
                    if (h > 4096) {
                        bw = (bw * 4096f / h).roundToInt().coerceAtLeast(50)
                        h = 4096
                    }
                    val bmp = Bitmap.createBitmap(bw, h, Bitmap.Config.ARGB_8888)
                    src.render(i, bmp)
                    cache.put(key, bmp)
                    return@withContext Result.success(bmp.asImageBitmap())
                } catch (e: OutOfMemoryError) {
                    lastError = e
                    cache.evictAll()
                } catch (e: Throwable) {
                    lastError = e
                    break
                }
            }
            android.util.Log.w("PdfReader", "render page $i failed", lastError)
            Result.failure(lastError ?: IllegalStateException("render"))
        }
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            cache.evictAll()
            src.close()
        }
    }
}
