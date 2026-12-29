package vn.nhacnho

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Một file PDF đã mở trong mục "Đọc PDF" (bản sao nằm trong bộ nhớ riêng của app). */
data class PdfDoc(
    val id: String,
    val name: String,
    val path: String,
    val pages: Int,
    val lastPage: Int = 0,
    val openedAt: Long = System.currentTimeMillis(),
    /** Mật khẩu mở file (nếu PDF có đặt mật khẩu), chỉ lưu trong máy. */
    val password: String? = null,
    /** Vị trí cuộn chính xác: trang nằm trên cùng màn hình và phần (0..1) của trang đó đã cuộn qua. */
    val topPage: Int = lastPage,
    val topFrac: Float = 0f,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("path", path).put("pages", pages)
        .put("lastPage", lastPage).put("openedAt", openedAt)
        .put("topPage", topPage).put("topFrac", topFrac.toDouble())
        .apply { if (password != null) put("pw", password) }

    companion object {
        fun fromJson(o: JSONObject) = PdfDoc(
            o.getString("id"), o.optString("name", "PDF"), o.getString("path"),
            o.optInt("pages", 0), o.optInt("lastPage", 0), o.optLong("openedAt", 0),
            if (o.has("pw")) o.optString("pw") else null,
            o.optInt("topPage", o.optInt("lastPage", 0)), o.optDouble("topFrac", 0.0).toFloat(),
        )
    }
}

enum class AnnKind { PEN, HIGHLIGHT, TEXT }

/**
 * Một chú thích trên trang. Toạ độ chuẩn hoá theo trang (0..1) để không phụ thuộc mức phóng to.
 * - PEN / HIGHLIGHT: [points] = x0,y0,x1,y1,... ; [width] = độ dày nét / chiều rộng trang.
 * - TEXT: ghi chú gõ chữ, đặt tại ([x], [y]) (góc trên trái); [width] = cỡ chữ / chiều rộng trang.
 */
data class PdfAnn(
    val id: Long,
    val page: Int,
    val kind: AnnKind,
    val color: Int,
    val width: Float,
    val points: List<Float> = emptyList(),
    val text: String = "",
    val x: Float = 0f,
    val y: Float = 0f,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("page", page).put("kind", kind.name).put("color", color)
        .put("width", width.toDouble()).put("text", text).put("x", x.toDouble()).put("y", y.toDouble())
        .put("pts", JSONArray().apply { points.forEach { put(Math.round(it * 10000) / 10000.0) } })

    /** Khoảng cách (chuẩn hoá, theo chiều rộng trang) từ điểm (px, py) tới chú thích; [aspect] = cao / rộng. */
    fun distanceTo(px: Float, py: Float, aspect: Float): Float {
        if (kind == AnnKind.TEXT) {
            val lines = text.lines()
            val w = (lines.maxOfOrNull { it.length } ?: 1) * width * 0.6f + 0.02f
            val h = (lines.size * width * 1.3f + 0.02f) / aspect
            val dx = maxOf(x - px, 0f, px - (x + w))
            val dy = maxOf(y - py, 0f, py - (y + h)) * aspect
            return kotlin.math.hypot(dx, dy)
        }
        var best = Float.MAX_VALUE
        var i = 0
        while (i + 1 < points.size) {
            val dx = points[i] - px
            val dy = (points[i + 1] - py) * aspect
            best = minOf(best, kotlin.math.hypot(dx, dy))
            i += 2
        }
        return (best - width / 2).coerceAtLeast(0f)
    }

    companion object {
        fun fromJson(o: JSONObject): PdfAnn {
            val arr = o.optJSONArray("pts") ?: JSONArray()
            return PdfAnn(
                o.getLong("id"), o.getInt("page"),
                runCatching { AnnKind.valueOf(o.getString("kind")) }.getOrDefault(AnnKind.PEN),
                o.optInt("color", Color.RED), o.optDouble("width", 0.005).toFloat(),
                List(arr.length()) { arr.getDouble(it).toFloat() },
                o.optString("text", ""), o.optDouble("x", 0.0).toFloat(), o.optDouble("y", 0.0).toFloat(),
            )
        }
    }
}

/** Kết quả mở một file PDF. */
sealed class PdfImport {
    data class Ok(val doc: PdfDoc) : PdfImport()
    data class Failed(val reason: String) : PdfImport()

    /** File có mật khẩu: hỏi người dùng rồi gọi [PdfStore.unlock]. [wrong] = vừa nhập sai. */
    data class NeedPassword(val path: String, val name: String, val wrong: Boolean) : PdfImport()
}

/** Lưu danh sách PDF + chú thích của từng file (SharedPreferences riêng "pdf_notes"). */
class PdfStore private constructor(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("pdf_notes", Context.MODE_PRIVATE)

    private val _docs = MutableStateFlow(load())
    val docs: StateFlow<List<PdfDoc>> = _docs

    private fun load(): List<PdfDoc> {
        val arr = runCatching { JSONArray(prefs.getString("docs", "[]")) }.getOrDefault(JSONArray())
        return List(arr.length()) { PdfDoc.fromJson(arr.getJSONObject(it)) }.filter { File(it.path).exists() }
    }

    private fun saveDocs(list: List<PdfDoc>) {
        _docs.value = list
        prefs.edit().putString("docs", JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()).apply()
    }

    /**
     * Chép PDF người dùng chọn (hoặc app khác gửi sang) vào app.
     * Trả về file đã mở, hoặc lý do không mở được để báo rõ cho người dùng.
     */
    fun import(uri: Uri, nameHint: String? = null): PdfImport {
        val doc = Media.importDoc(app, uri)
            ?: return PdfImport.Failed(tr(
                "Không đọc được file. Nếu file nằm trên Drive / Zalo / Messenger, hãy tải về máy trước rồi mở lại.",
                "Couldn't read the file. If it's on Drive / Zalo / Messenger, download it to the phone first.",
            ))
        val f = File(doc.path)
        // Mở lại đúng file đã có (vd bấm lại file trong Zalo): dùng bản cũ để giữ ghi chú và trang đang đọc
        _docs.value.firstOrNull { sameContent(File(it.path), f) }?.let { old ->
            f.delete()
            return PdfImport.Ok(old)
        }
        val name = (nameHint ?: doc.name).let { if (it.endsWith(".pdf", true)) it else "$it.pdf" }
        return add(f, name, null)
    }

    /** Thử mở lại file có mật khẩu với [password] người dùng vừa nhập. */
    fun unlock(path: String, name: String, password: String): PdfImport = add(File(path), name, password)

    /** Bỏ file đang chờ nhập mật khẩu (người dùng bấm Huỷ). */
    fun discardPending(path: String) {
        if (_docs.value.none { it.path == path }) File(path).delete()
    }

    private fun add(f: File, name: String, password: String?): PdfImport {
        when (val r = check(f, password)) {
            is CheckResult.Ok -> {
                val d = PdfDoc(System.currentTimeMillis().toString(36), name, f.absolutePath, r.pages, password = password)
                saveDocs(listOf(d) + _docs.value)
                return PdfImport.Ok(d)
            }
            is CheckResult.Password -> return PdfImport.NeedPassword(f.absolutePath, name, r.wrong)
            is CheckResult.Bad -> {
                f.delete()
                return PdfImport.Failed(r.reason)
            }
        }
    }

    /** Thêm một file PDF đã nằm sẵn trong bộ nhớ app (vd bản scan). */
    fun addLocal(file: File, name: String): PdfImport = add(file, name, null)

    private sealed class CheckResult {
        data class Ok(val pages: Int) : CheckResult()
        data class Password(val wrong: Boolean) : CheckResult()
        data class Bad(val reason: String) : CheckResult()
    }

    private fun check(f: File, password: String?): CheckResult {
        if (f.length() == 0L) return CheckResult.Bad(tr("File rỗng (0 byte). Hãy tải lại file.", "The file is empty (0 bytes). Download it again."))
        val head = runCatching { f.inputStream().use { inp -> ByteArray(1024).let { b -> String(b, 0, inp.read(b).coerceAtLeast(0), Charsets.ISO_8859_1) } } }.getOrDefault("")
        if (!head.contains("%PDF")) {
            return CheckResult.Bad(
                if (head.startsWith("PK")) tr("Đây là file Word/Excel/PowerPoint (hoặc file nén), không phải PDF.", "This is a Word/Excel/PowerPoint (or zip) file, not a PDF.")
                else tr("File này không phải PDF (hoặc chưa tải xong).", "This file isn't a PDF (or hasn't finished downloading).")
            )
        }
        return try {
            PdfEngine.open(f, password).use {
                if (it.count <= 0) CheckResult.Bad(tr("File PDF không có trang nào.", "The PDF has no pages."))
                else CheckResult.Ok(it.count)
            }
        } catch (e: PdfPasswordNeeded) {
            CheckResult.Password(e.wrong)
        } catch (e: Throwable) {
            CheckResult.Bad(
                tr("File PDF bị hỏng nên không đọc được. Thử \"Mở bằng app khác\" hoặc tải lại file.", "The PDF is damaged and can't be read. Try another app or download it again.") +
                    "\n\n(${e.javaClass.simpleName}: ${e.message.orEmpty().take(120)})"
            )
        }
    }

    /** Nhớ chỗ đang đọc: [page] = trang đang xem, [topPage] + [topFrac] = vị trí cuộn. */
    fun touch(id: String, page: Int, topPage: Int, topFrac: Float) {
        saveDocs(_docs.value.map {
            if (it.id == id) it.copy(lastPage = page, topPage = topPage, topFrac = topFrac, openedAt = System.currentTimeMillis()) else it
        })
    }

    fun rename(id: String, name: String) {
        saveDocs(_docs.value.map { if (it.id == id) it.copy(name = name) else it })
    }

    fun delete(id: String) {
        _docs.value.firstOrNull { it.id == id }?.let { File(it.path).delete() }
        prefs.edit().remove("ann_$id").apply()
        saveDocs(_docs.value.filter { it.id != id })
    }

    fun annotations(id: String): List<PdfAnn> {
        val arr = runCatching { JSONArray(prefs.getString("ann_$id", "[]")) }.getOrDefault(JSONArray())
        return List(arr.length()) { PdfAnn.fromJson(arr.getJSONObject(it)) }
    }

    fun saveAnnotations(id: String, list: List<PdfAnn>) {
        prefs.edit().putString("ann_$id", JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()).apply()
    }

    fun annotationCount(id: String): Int =
        runCatching { JSONArray(prefs.getString("ann_$id", "[]")).length() }.getOrDefault(0)

    companion object {
        @Volatile private var instance: PdfStore? = null
        fun get(ctx: Context): PdfStore = instance ?: synchronized(this) {
            instance ?: PdfStore(ctx).also { instance = it }
        }

        fun pageCount(file: File, password: String? = null): Int = try {
            PdfEngine.open(file, password).use { it.count }
        } catch (e: Throwable) {
            -1
        }
    }
}

private fun sameContent(a: File, b: File): Boolean {
    if (!a.exists() || a.length() != b.length()) return false
    return runCatching {
        a.inputStream().buffered().use { x ->
            b.inputStream().buffered().use { y ->
                while (true) {
                    val c = x.read()
                    if (c != y.read()) return false
                    if (c < 0) break
                }
                true
            }
        }
    }.getOrDefault(false)
}

/** Tên file an toàn để lưu ra máy, luôn có đuôi .pdf. */
fun pdfFileName(name: String, suffix: String = ""): String {
    val base = (if (name.endsWith(".pdf", true)) name.dropLast(4) else name).replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim()
    return base.take(100).ifEmpty { "PDF" } + suffix + ".pdf"
}

/** Lưu [src] vào thư mục Tải xuống (Download) của máy, không cần xin quyền. Ném lỗi nếu không ghi được. */
@androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.Q)
fun savePdfToDownloads(ctx: Context, src: File, name: String) {
    val cr = ctx.contentResolver
    val values = android.content.ContentValues().apply {
        put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
        put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
        put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val uri = cr.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("insert")
    try {
        copyPdfTo(ctx, src, uri)
        values.clear()
        values.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0)
        cr.update(uri, values, null, null)
    } catch (t: Throwable) {
        runCatching { cr.delete(uri, null, null) }
        throw t
    }
}

fun copyPdfTo(ctx: Context, src: File, uri: Uri) {
    ctx.contentResolver.openOutputStream(uri)?.use { os -> src.inputStream().use { it.copyTo(os) } } ?: error("open")
}

/** Vẽ chú thích lên Canvas Android (dùng khi xuất PDF). [w], [h] = kích thước trang theo pixel của canvas. */
fun drawAnnotations(c: Canvas, anns: List<PdfAnn>, w: Float, h: Float) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    anns.filter { it.kind == AnnKind.HIGHLIGHT }.forEach { a ->
        paint.color = a.color
        paint.alpha = 90
        paint.strokeWidth = a.width * w
        paint.strokeCap = Paint.Cap.SQUARE
        c.drawPath(pathOf(a.points, w, h), paint)
    }
    anns.filter { it.kind == AnnKind.PEN }.forEach { a ->
        paint.color = a.color
        paint.strokeWidth = a.width * w
        paint.strokeCap = Paint.Cap.ROUND
        c.drawPath(pathOf(a.points, w, h), paint)
    }
    anns.filter { it.kind == AnnKind.TEXT }.forEach { a ->
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = a.color; textSize = a.width * w }
        val maxW = ((1f - a.x) * w - 4f).toInt().coerceAtLeast(40)
        val layout = StaticLayout.Builder.obtain(a.text, 0, a.text.length, tp, maxW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
        var lw = 0f
        for (i in 0 until layout.lineCount) lw = maxOf(lw, layout.getLineWidth(i))
        val pad = a.width * w * 0.25f
        val bg = Paint().apply { color = Color.argb(200, 255, 249, 196) }
        c.save()
        c.translate(a.x * w, a.y * h)
        c.drawRoundRect(RectF(-pad, -pad, lw + pad, layout.height + pad), pad, pad, bg)
        layout.draw(c)
        c.restore()
    }
}

private fun pathOf(pts: List<Float>, w: Float, h: Float): Path = Path().apply {
    if (pts.size < 2) return@apply
    moveTo(pts[0] * w, pts[1] * h)
    if (pts.size == 2) lineTo(pts[0] * w + 0.1f, pts[1] * h)
    var i = 2
    while (i + 1 < pts.size) {
        lineTo(pts[i] * w, pts[i + 1] * h)
        i += 2
    }
}

/**
 * Xuất PDF kèm chú thích: mỗi trang được vẽ lại thành ảnh (độ nét x2) rồi phủ chú thích lên.
 * Trả về file trong bộ nhớ app (thư mục pdf_export) để chia sẻ.
 */
fun exportAnnotatedPdf(ctx: Context, doc: PdfDoc, anns: List<PdfAnn>): File {
    val outDir = File(ctx.filesDir, "pdf_export").apply { mkdirs() }
    outDir.listFiles()?.forEach { it.delete() }
    val base = doc.name.removeSuffix(".pdf").removeSuffix(".PDF").replace(Regex("[^\\p{L}\\p{N}._ -]"), "_")
    val out = File(outDir, "${base}_ghichu.pdf")
    val pdf = PdfDocument()
    try {
        PdfEngine.open(File(doc.path), doc.password).use { r ->
            for (i in 0 until r.count) {
                val (pw0, ph0) = r.pageSize(i)
                val pw = pw0.coerceAtLeast(1)
                val ph = ph0.coerceAtLeast(1)
                // Độ nét x2, nhưng không quá ~16 triệu điểm ảnh/trang để khỏi hết bộ nhớ
                val scale = minOf(2f, kotlin.math.sqrt(16_000_000f / (pw.toFloat() * ph)))
                val bmp = Bitmap.createBitmap((pw * scale).toInt().coerceAtLeast(1), (ph * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                r.render(i, bmp)
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(pw, ph, i + 1).create())
                val c = page.canvas
                c.drawBitmap(bmp, null, RectF(0f, 0f, pw.toFloat(), ph.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                bmp.recycle()
                drawAnnotations(c, anns.filter { it.page == i }, pw.toFloat(), ph.toFloat())
                pdf.finishPage(page)
            }
        }
        out.outputStream().use { pdf.writeTo(it) }
    } finally {
        pdf.close()
    }
    return out
}
