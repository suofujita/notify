package vn.nhacnho

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Ngôn ngữ trong app (Tiếng Việt / English), chọn trong menu ☰.
 *
 * Chuỗi viết thẳng trong code dưới dạng cặp: `tr("Lưu", "Save")`. [code] là state của Compose,
 * nên đổi ngôn ngữ thì giao diện vẽ lại ngay; thông báo / báo thức cũng dùng [tr].
 */
object Lang {
    const val VI = "vi"
    const val EN = "en"
    private const val KEY = "app_lang"

    var code by mutableStateOf(VI)
        private set
    private var loaded = false

    /** Đọc ngôn ngữ đã lưu (mặc định tiếng Việt). Gọi được nhiều lần. */
    fun init(ctx: Context) {
        if (loaded) return
        loaded = true
        code = prefs(ctx).getString(KEY, VI) ?: VI
    }

    fun set(ctx: Context, c: String) {
        loaded = true
        code = c
        prefs(ctx).edit().putString(KEY, c).apply()
    }

    val isEn: Boolean get() = code == EN

    /** Locale cho định dạng ngày/thứ. */
    val locale: Locale get() = if (isEn) Locale.ENGLISH else Locale.forLanguageTag("vi")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
}

/** Chọn chuỗi theo ngôn ngữ đang dùng. */
fun tr(vi: String, en: String): String = if (Lang.isEn) en else vi
