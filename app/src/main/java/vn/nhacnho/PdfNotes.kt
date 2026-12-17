package vn.nhacnho

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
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
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("path", path).put("pages", pages)
        .put("lastPage", lastPage).put("openedAt", openedAt)

    companion object {
        fun fromJson(o: JSONObject) = PdfDoc(
            o.getString("id"), o.optString("name", "PDF"), o.getString("path"),
            o.optInt("pages", 0), o.optInt("lastPage", 0), o.optLong("openedAt", 0),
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
        val name = (nameHint ?: doc.name).let { if (it.endsWith(".pdf", true)) it else "$it.pdf" }
        val err = check(f)
        if (err != null) {
            f.delete()
            return PdfImport.Failed(err)
        }
        val d = PdfDoc(System.currentTimeMillis().toString(36), name, doc.path, pageCount(f))
        saveDocs(listOf(d) + _docs.value)
        return PdfImport.Ok(d)
    }

    /** Thêm một file PDF đã nằm sẵn trong bộ nhớ app (vd bản scan). */
    fun addLocal(file: File, name: String): PdfImport {
        val err = check(file)
        if (err != null) return PdfImport.Failed(err)
        val d = PdfDoc(System.currentTimeMillis().toString(36), name, file.absolutePath, pageCount(file))
        saveDocs(listOf(d) + _docs.value)
        return PdfImport.Ok(d)
    }

    /** null = mở được; khác null = lý do không mở được. */
    private fun check(f: File): String? {
        if (f.length() == 0L) return tr("File rỗng (0 byte). Hãy tải lại file.", "The file is empty (0 bytes). Download it again.")
        val head = runCatching { f.inputStream().use { inp -> ByteArray(1024).let { b -> String(b, 0, inp.read(b).coerceAtLeast(0), Charsets.ISO_8859_1) } } }.getOrDefault("")
        if (!head.contains("%PDF")) {
            return if (head.startsWith("PK")) tr("Đây là file Word/Excel/PowerPoint (hoặc file nén), không phải PDF.", "This is a Word/Excel/PowerPoint (or zip) file, not a PDF.")
            else tr("File này không phải PDF (hoặc chưa tải xong).", "This file isn't a PDF (or hasn't finished downloading).")
        }
        return try {
            ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { if (it.pageCount <= 0) tr("File PDF không có trang nào.", "The PDF has no pages.") else null }
            }
        } catch (e: SecurityException) {
            tr("File PDF có mật khẩu nên trình đọc của Android không mở được. Hãy bỏ mật khẩu rồi mở lại, hoặc dùng \"Mở bằng app khác\".",
                "The PDF is password-protected, which Android's reader can't open. Remove the password, or use \"Open with another app\".")
        } catch (e: Throwable) {
            tr("File PDF bị hỏng hoặc dùng định dạng mà trình đọc của Android không hỗ trợ.", "The PDF is damaged or uses a format Android's reader doesn't support.")
        }
    }

    fun touch(id: String, lastPage: Int) {
        saveDocs(_docs.value.map { if (it.id == id) it.copy(lastPage = lastPage, openedAt = System.currentTimeMillis()) else it })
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

        fun pageCount(file: File): Int = try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { it.pageCount }
            }
        } catch (e: Exception) {
            -1
        }
    }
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
        ParcelFileDescriptor.open(File(doc.path), ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { r ->
                for (i in 0 until r.pageCount) {
                    r.openPage(i).use { p ->
                        val pw = p.width
                        val ph = p.height
                        val scale = 2
                        val bmp = Bitmap.createBitmap(pw * scale, ph * scale, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pw, ph, i + 1).create())
                        val c = page.canvas
                        c.drawBitmap(bmp, null, RectF(0f, 0f, pw.toFloat(), ph.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                        bmp.recycle()
                        drawAnnotations(c, anns.filter { it.page == i }, pw.toFloat(), ph.toFloat())
                        pdf.finishPage(page)
                    }
                }
            }
        }
        out.outputStream().use { pdf.writeTo(it) }
    } finally {
        pdf.close()
    }
    return out
}
