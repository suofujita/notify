package vn.nhacnho

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import io.legere.pdfiumandroid.PdfPasswordException
import io.legere.pdfiumandroid.PdfiumCore
import java.io.Closeable
import java.io.File

/** File PDF cần mật khẩu. [wrong] = đã nhập mật khẩu nhưng sai. */
class PdfPasswordNeeded(val wrong: Boolean) : Exception("password")

/**
 * Một file PDF đang mở, dùng chung cho trình đọc, kiểm tra khi nhập file và xuất PDF.
 * Không an toàn đa luồng: người gọi tự khoá (mỗi lần chỉ mở một trang).
 */
interface PdfSource : Closeable {
    val count: Int

    /** Kích thước trang (đơn vị point, đã tính xoay trang): rộng to cao. */
    fun pageSize(i: Int): Pair<Int, Int>

    /** Vẽ cả trang [i] vừa khít vào [bmp] (ARGB_8888, đã tô nền trắng). */
    fun render(i: Int, bmp: Bitmap)
}

/**
 * Mở PDF: ưu tiên PDFium bản mới đóng gói kèm app (đọc được nhiều loại PDF hơn, hỗ trợ mật khẩu),
 * không được thì dùng PdfRenderer có sẵn của Android.
 */
object PdfEngine {
    private val core: PdfiumCore? by lazy {
        try {
            // Tự nạp thư viện trước: nếu máy không có bản phù hợp thì PdfiumCore() sẽ chờ mãi, nên phải chặn ở đây
            System.loadLibrary("pdfium")
            System.loadLibrary("pdfiumandroid")
            PdfiumCore()
        } catch (t: Throwable) {
            null
        }
    }

    /** Các cách mở PDF, theo thứ tự ưu tiên. */
    private fun engines(): List<(File, String?) -> PdfSource> = buildList {
        core?.let { c -> add { f: File, pw: String? -> openPdfium(c, f, pw) } }
        add { f: File, _: String? -> RendererPages(f) }
    }

    private fun openPdfium(c: PdfiumCore, file: File, pw: String?): PdfSource {
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            return PdfiumPages(c.newDocument(fd, pw))
        } catch (e: PdfPasswordException) {
            runCatching { fd.close() }
            throw PdfPasswordNeeded(pw != null)
        } catch (t: Throwable) {
            runCatching { fd.close() }
            throw t
        }
    }

    /**
     * Mở PDF. Trang nào cách mở thứ nhất không vẽ được thì tự thử cách còn lại.
     * @throws PdfPasswordNeeded nếu file có mật khẩu mà [password] trống hoặc sai.
     */
    fun open(file: File, password: String? = null): PdfSource =
        FallbackSource(file, password?.takeIf { it.isNotEmpty() }, engines())

    /** Chữ trong cả file PDF (cần PDFium); ném lỗi nếu máy không chạy được PDFium hoặc file hỏng. */
    fun text(file: File): String {
        val c = core ?: throw IllegalStateException("no pdfium")
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return try {
            c.newDocument(fd, null).use { doc ->
                (0 until doc.getPageCount()).joinToString("\n") { i ->
                    doc.openPage(i).use { p ->
                        p.openTextPage().use { t ->
                            val n = t.textPageCountChars()
                            if (n > 0) t.textPageGetText(0, n).orEmpty() else ""
                        }
                    }
                }
            }
        } finally {
            runCatching { fd.close() }
        }
    }
}

/** Dùng cách mở đầu tiên được; khi một trang lỗi thì thử các cách còn lại cho trang đó. */
private class FallbackSource(
    private val file: File,
    private val password: String?,
    private val engines: List<(File, String?) -> PdfSource>,
) : PdfSource {
    private val opened = arrayOfNulls<PdfSource>(engines.size)
    private val failed = BooleanArray(engines.size)
    private val primary: Int

    init {
        var firstError: Throwable? = null
        var needPw: PdfPasswordNeeded? = null
        var p = -1
        for (k in engines.indices) {
            try {
                opened[k] = engines[k](file, password)
                p = k
                break
            } catch (e: PdfPasswordNeeded) {
                failed[k] = true
                if (needPw == null) needPw = e
            } catch (e: SecurityException) {
                // PdfRenderer báo file có mật khẩu bằng SecurityException
                failed[k] = true
                if (needPw == null) needPw = PdfPasswordNeeded(password != null)
            } catch (t: Throwable) {
                failed[k] = true
                if (firstError == null) firstError = t
            }
        }
        if (p < 0) throw needPw ?: firstError ?: IllegalStateException("no PDF engine")
        primary = p
    }

    override val count: Int = opened[primary]!!.count

    private fun <T> each(block: (PdfSource) -> T): T {
        var firstError: Throwable? = null
        for (k in listOf(primary) + engines.indices.filter { it != primary }) {
            val src = opened[k] ?: if (failed[k]) null else try {
                engines[k](file, password).also { opened[k] = it }
            } catch (t: Throwable) {
                failed[k] = true
                null
            }
            if (src == null) continue
            try {
                return block(src)
            } catch (t: Throwable) {
                if (firstError == null) firstError = t
            }
        }
        throw firstError ?: IllegalStateException("no PDF engine")
    }

    override fun pageSize(i: Int): Pair<Int, Int> = each { it.pageSize(i) }

    override fun render(i: Int, bmp: Bitmap) = each {
        bmp.eraseColor(Color.WHITE)
        it.render(i, bmp)
    }

    override fun close() {
        opened.forEach { runCatching { it?.close() } }
    }
}

private class PdfiumPages(private val doc: io.legere.pdfiumandroid.PdfDocument) : PdfSource {
    override val count: Int = doc.getPageCount()

    override fun pageSize(i: Int): Pair<Int, Int> = doc.openPage(i).use { p ->
        p.getPageWidthPoint() to p.getPageHeightPoint()
    }

    override fun render(i: Int, bmp: Bitmap) {
        doc.openPage(i).use { p ->
            p.renderPageBitmap(bmp, 0, 0, bmp.width, bmp.height, true, false, Color.WHITE, Color.WHITE)
        }
    }

    override fun close() {
        runCatching { doc.close() }
    }
}

private class RendererPages(file: File) : PdfSource {
    private val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = try {
        PdfRenderer(fd)
    } catch (t: Throwable) {
        runCatching { fd.close() }
        throw t
    }
    override val count: Int = renderer.pageCount

    override fun pageSize(i: Int): Pair<Int, Int> = renderer.openPage(i).use { it.width to it.height }

    override fun render(i: Int, bmp: Bitmap) {
        renderer.openPage(i).use { it.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }
    }

    override fun close() {
        runCatching { renderer.close() }
        runCatching { fd.close() }
    }
}
