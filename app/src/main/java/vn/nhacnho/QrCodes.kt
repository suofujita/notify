package vn.nhacnho

import android.content.Context
import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Một mã QR đã lưu trong mục "Mã QR" (QR sinh viên, QR chuyển khoản...).
 * - [path]: ảnh gốc (ảnh chụp màn hình / ảnh chụp) trong bộ nhớ riêng của app, có thể rỗng.
 * - [content]: nội dung đọc được từ mã, rỗng nếu không đọc được. Có nội dung thì app vẽ lại mã cho nét.
 */
data class QrCode(
    val id: Long,
    val name: String,
    val group: String,
    val path: String = "",
    val content: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val link: Boolean = false, // true = mục trong tab "Đường dẫn" (lưu link, mở / sao chép / hiện thành QR)
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("group", group)
        .put("path", path).put("content", content).put("createdAt", createdAt).put("link", link)

    /** Nội dung là đường link web. */
    val isUrl: Boolean get() = QrStore.urlOf(content) != null

    /** Số tài khoản nếu là mã VietQR chuyển khoản. */
    val account: String? get() = QrStore.vietQrAccount(content)

    companion object {
        fun fromJson(o: JSONObject) = QrCode(
            o.getLong("id"), o.optString("name", "QR"), o.optString("group", ""),
            o.optString("path", ""), o.optString("content", ""), o.optLong("createdAt", 0),
            o.optBoolean("link", false),
        )
    }
}

/** Danh sách mã QR, lưu trong SharedPreferences "qr_codes". */
object QrStore {
    private const val PREFS = "qr_codes"
    private const val KEY = "list"

    private val _codes = MutableStateFlow<List<QrCode>>(emptyList())
    val codes: StateFlow<List<QrCode>> = _codes
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val raw = prefs(ctx).getString(KEY, null) ?: return
        _codes.value = try {
            val arr = JSONArray(raw)
            List(arr.length()) { QrCode.fromJson(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(ctx: Context, code: QrCode) {
        load(ctx)
        val list = _codes.value
        _codes.value = if (list.any { it.id == code.id }) list.map { if (it.id == code.id) code else it } else list + code
        persist(ctx)
    }

    fun delete(ctx: Context, code: QrCode) {
        load(ctx)
        _codes.value = _codes.value.filter { it.id != code.id }
        if (code.path.isNotEmpty()) File(code.path).delete()
        persist(ctx)
    }

    /** Đưa mã lên đầu / xuống cuối danh sách ([dir] = -1 / +1 một bậc). */
    fun move(ctx: Context, code: QrCode, dir: Int) {
        val list = _codes.value.toMutableList()
        val i = list.indexOfFirst { it.id == code.id }
        val j = i + dir
        if (i < 0 || j !in list.indices) return
        list[i] = list[j].also { list[j] = list[i] }
        _codes.value = list
        persist(ctx)
    }

    private fun persist(ctx: Context) {
        val arr = JSONArray().apply { _codes.value.forEach { put(it.toJson()) } }
        prefs(ctx).edit().putString(KEY, arr.toString()).apply()
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------- Đọc / vẽ mã QR (thư viện ZXing) ----------

    /** Đọc nội dung mã QR trong ảnh (ảnh chụp màn hình có nhiều thứ xung quanh vẫn đọc được). Null nếu không thấy. */
    fun decode(bmp: Bitmap): String? {
        // Thử ảnh gốc trước, rồi ảnh thu nhỏ (ảnh chụp to quá đôi khi khó đọc hơn)
        val tries = buildList {
            add(bmp)
            val max = maxOf(bmp.width, bmp.height)
            if (max > 1000) {
                val s = 1000f / max
                add(Bitmap.createScaledBitmap(bmp, (bmp.width * s).toInt(), (bmp.height * s).toInt(), true))
            }
        }
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
            DecodeHintType.ALSO_INVERTED to true,
            DecodeHintType.CHARACTER_SET to "UTF-8",
        )
        for (b in tries) {
            try {
                val px = IntArray(b.width * b.height)
                b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
                val src = RGBLuminanceSource(b.width, b.height, px)
                val r = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(src)), hints)
                if (!r.text.isNullOrEmpty()) return r.text
            } catch (e: Exception) {
                // không thấy mã ở lần thử này
            }
        }
        return null
    }

    /** Ma trận ô của mã QR cho [text] (viền 1 ô), null nếu nội dung quá dài. */
    fun encode(text: String): BitMatrix? = try {
        QRCodeWriter().encode(
            text, BarcodeFormat.QR_CODE, 0, 0,
            mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            ),
        )
    } catch (e: Exception) {
        null
    }

    /**
     * Mã VietQR (chuẩn EMVCo của NAPAS) → số tài khoản / số thẻ người nhận.
     * Cấu trúc: tag 38 → tag 01 → tag 01 = số tài khoản (tag 00 = mã BIN ngân hàng).
     */
    fun vietQrAccount(content: String): String? {
        if (!content.startsWith("000201") || !content.contains("A000000727")) return null
        val t38 = tlv(content)["38"] ?: return null
        val t01 = tlv(t38)["01"] ?: return null
        return tlv(t01)["01"]?.takeIf { it.isNotBlank() }
    }

    fun isBankQr(content: String) = content.startsWith("000201")

    /** Link web trong đoạn chữ (vd chữ chia sẻ từ Facebook "Xem bài này https://..."), chuẩn hoá thêm https:// nếu thiếu. */
    fun urlOf(text: String): String? {
        val t = text.trim()
        Regex("""https?://\S+""", RegexOption.IGNORE_CASE).find(t)?.let { return it.value.trimEnd('.', ',', ')', '"', '\'') }
        if (!t.contains(' ') && Regex("""^[\w-]+(\.[\w-]+)+(/\S*)?$""").matches(t)) return "https://$t"
        return null
    }

    /** Link trong mã QR vừa quét: mã chỉ chứa đúng một link thì giữ nguyên từng ký tự, còn lại tìm như [urlOf]. */
    fun scannedUrl(content: String): String? {
        val t = content.trim()
        return if (Regex("""https?://\S+""", RegexOption.IGNORE_CASE).matches(t)) t else urlOf(t)
    }

    private fun tlv(s: String): Map<String, String> {
        val out = HashMap<String, String>()
        var i = 0
        while (i + 4 <= s.length) {
            val tag = s.substring(i, i + 2)
            val len = s.substring(i + 2, i + 4).toIntOrNull() ?: break
            if (i + 4 + len > s.length) break
            out[tag] = s.substring(i + 4, i + 4 + len)
            i += 4 + len
        }
        return out
    }
}
