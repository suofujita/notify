package vn.nhacnho

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Một link trong lịch sử truy cập.
 * - [at]: lần quét / mở gần nhất.
 * - [opens]: số lần đã mở từ app (0 = mới quét, chưa mở).
 */
data class LinkVisit(val url: String, val at: Long, val opens: Int = 0, val scanned: Boolean = false) {
    fun toJson(): JSONObject = JSONObject().put("url", url).put("at", at).put("opens", opens).put("scanned", scanned)

    companion object {
        fun fromJson(o: JSONObject) =
            LinkVisit(o.getString("url"), o.optLong("at", 0), o.optInt("opens", 0), o.optBoolean("scanned", false))
    }
}

/** Lịch sử link đã quét / đã mở, mới nhất trước, mỗi link một dòng. Lưu trong SharedPreferences "link_history". */
object LinkHistory {
    private const val PREFS = "link_history"
    private const val KEY = "list"
    private const val MAX = 500

    private val _visits = MutableStateFlow<List<LinkVisit>>(emptyList())
    val visits: StateFlow<List<LinkVisit>> = _visits
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val raw = prefs(ctx).getString(KEY, null) ?: return
        _visits.value = try {
            val arr = JSONArray(raw)
            List(arr.length()) { LinkVisit.fromJson(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** Vừa quét được [url] từ mã QR (ghi lại ngay, kể cả khi chưa bấm mở). */
    fun scanned(ctx: Context, url: String) = put(ctx, url) { it.copy(scanned = true) }

    /** Vừa mở [url]. */
    fun opened(ctx: Context, url: String) = put(ctx, url) { it.copy(opens = it.opens + 1) }

    fun delete(ctx: Context, url: String) {
        load(ctx)
        set(ctx, _visits.value.filter { it.url != url })
    }

    fun clear(ctx: Context) {
        load(ctx)
        set(ctx, emptyList())
    }

    private fun put(ctx: Context, url: String, change: (LinkVisit) -> LinkVisit) {
        load(ctx)
        val now = System.currentTimeMillis()
        val old = _visits.value.find { it.url == url } ?: LinkVisit(url, now)
        set(ctx, (listOf(change(old).copy(at = now)) + _visits.value.filter { it.url != url }).take(MAX))
    }

    private fun set(ctx: Context, list: List<LinkVisit>) {
        _visits.value = list
        val arr = JSONArray().apply { list.forEach { put(it.toJson()) } }
        prefs(ctx).edit().putString(KEY, arr.toString()).apply()
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
