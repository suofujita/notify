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

    /** @throws PdfPasswordNeeded nếu file có mật khẩu mà [password] trống hoặc sai. */
    fun open(file: File, password: String? = null): PdfSource {
        val pw = password?.takeIf { it.isNotEmpty() }
        var pdfiumError: Throwable? = null
        val c = core
        if (c != null) {
            val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                val doc = c.newDocument(fd, pw)
                return PdfiumPages(doc)
            } catch (e: PdfPasswordException) {
                runCatching { fd.close() }
                throw PdfPasswordNeeded(pw != null)
            } catch (t: Throwable) {
                runCatching { fd.close() }
                pdfiumError = t
            }
        }
        if (pw != null && pdfiumError == null) throw PdfPasswordNeeded(true)
        try {
            return RendererPages(file)
        } catch (e: SecurityException) {
            throw PdfPasswordNeeded(pw != null)
        } catch (t: Throwable) {
            throw pdfiumError ?: t
        }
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
