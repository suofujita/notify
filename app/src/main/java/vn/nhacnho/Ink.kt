package vn.nhacnho

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Một nét viết tay trong ghi chú.
 * [points] = x0,y0,p0,x1,y1,p1,... Toạ độ x và y đều chia cho CHIỀU RỘNG trang viết, nên xoay máy
 * hay mở trên máy khác thì chữ vẫn đúng hình; p = lực ấn bút 0..1. [width] = độ dày / chiều rộng trang.
 */
class InkStroke(
    val color: Int,
    val width: Float,
    val highlight: Boolean,
    val points: List<Float>,
) {
    val size: Int get() = points.size / 3
    fun x(i: Int) = points[i * 3]
    fun y(i: Int) = points[i * 3 + 1]
    fun p(i: Int) = points[i * 3 + 2]

    /** Mép dưới của nét (tính theo chiều rộng trang). */
    val bottom: Float by lazy { (0 until size).maxOfOrNull { y(it) } ?: 0f }

    /** Khoảng cách từ (px, py) tới nét, tính cả đoạn thẳng nối giữa các điểm (để tẩy không bị lọt). */
    fun distanceTo(px: Float, py: Float): Float {
        if (size == 0) return Float.MAX_VALUE
        var best = hypot(x(0) - px, y(0) - py)
        for (i in 1 until size) {
            val ax = x(i - 1); val ay = y(i - 1)
            val dx = x(i) - ax; val dy = y(i) - ay
            val len2 = dx * dx + dy * dy
            val t = if (len2 == 0f) 0f else (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0f, 1f)
            best = minOf(best, hypot(ax + t * dx - px, ay + t * dy - py))
        }
        return (best - width / 2).coerceAtLeast(0f)
    }

    // Lưu dạng số nguyên cho gọn: toạ độ x10000, lực ấn x100
    fun toJson(): JSONObject = JSONObject()
        .put("c", color).put("w", (width * 100_000).roundToInt()).put("h", highlight)
        .put("pts", JSONArray().apply {
            points.forEachIndexed { i, v -> put((v * if (i % 3 == 2) 100 else 10_000).roundToInt()) }
        })

    companion object {
        fun fromJson(o: JSONObject): InkStroke {
            val a = o.getJSONArray("pts")
            return InkStroke(
                o.getInt("c"), o.getInt("w") / 100_000f, o.optBoolean("h"),
                List(a.length() / 3 * 3) { a.getInt(it) / if (it % 3 == 2) 100f else 10_000f },
            )
        }
    }
}

/** Đọc / ghi nét viết tay: mỗi ghi chú một file .json trong files/ink (có trong bản sao lưu như ảnh). */
object Ink {
    fun encode(strokes: List<InkStroke>): String =
        JSONObject().put("v", 1).put("strokes", JSONArray().apply { strokes.forEach { put(it.toJson()) } }).toString()

    fun decode(s: String): List<InkStroke> {
        val a = JSONObject(s).getJSONArray("strokes")
        return List(a.length()) { InkStroke.fromJson(a.getJSONObject(it)) }
    }

    /** Ghi ra file MỚI (file cũ giữ nguyên tới khi ghi chú lưu xong). Trả về đường dẫn, null nếu lỗi. */
    fun save(ctx: Context, strokes: List<InkStroke>): String? = try {
        val f = File(File(ctx.filesDir, "ink").apply { mkdirs() }, "ink_${UUID.randomUUID()}.json")
        f.writeText(encode(strokes))
        f.absolutePath
    } catch (e: Exception) {
        null
    }

    /** null nếu file mất hoặc hỏng. */
    fun load(path: String): List<InkStroke>? = try {
        decode(File(path).readText())
    } catch (e: Exception) {
        null
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("ink", Context.MODE_PRIVATE)

    /**
     * Ngón tay (và bút cảm ứng loại thường, máy nhận như ngón tay) có viết được không.
     * Mặc định có; lần đầu máy nhận ra bút thật (S Pen...) thì tự tắt để tì tay không ra nét.
     */
    fun fingerDraws(ctx: Context): Boolean = prefs(ctx).getBoolean("finger", true)
    fun setFingerDraws(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("finger", on).apply()

    fun penSeen(ctx: Context): Boolean = prefs(ctx).getBoolean("pen_seen", false)
    fun setPenSeen(ctx: Context) = prefs(ctx).edit().putBoolean("pen_seen", true).apply()
}
