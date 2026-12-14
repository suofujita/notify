package vn.nhacnho

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Một thông báo Facebook / Messenger đã gom lại. */
data class FbNotif(
    val id: Long,
    val pkg: String,
    val title: String,
    val text: String,
    val time: Long,
    val read: Boolean = false,
) {
    val app: FbApp get() = FbApp.of(pkg)

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("pkg", pkg).put("title", title).put("text", text).put("time", time).put("read", read)

    companion object {
        fun fromJson(o: JSONObject) = FbNotif(
            o.optLong("id"), o.optString("pkg"), o.optString("title"), o.optString("text"),
            o.optLong("time"), o.optBoolean("read"),
        )
    }
}

enum class FbApp(val emoji: String, val label: String) {
    FACEBOOK("📘", "Facebook"),
    MESSENGER("💬", "Messenger");

    companion object {
        fun of(pkg: String) = if (pkg in MESSENGER_PKGS) MESSENGER else FACEBOOK
    }
}

/** Gói app Facebook / Messenger (cả bản Lite). */
val FACEBOOK_PKGS = setOf("com.facebook.katana", "com.facebook.lite")
val MESSENGER_PKGS = setOf("com.facebook.orca", "com.facebook.mlite")

/** Lưu các thông báo Facebook đã gom (tối đa [MAX]) trong SharedPreferences. */
object FbStore {
    private const val PREFS = "fb_notifs"
    private const val MAX = 500

    private val _list = MutableStateFlow<List<FbNotif>>(emptyList())
    val list: StateFlow<List<FbNotif>> = _list
    private var loaded = false

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val arr = runCatching { JSONArray(prefs(ctx).getString("list", "[]")) }.getOrElse { JSONArray() }
        _list.value = (0 until arr.length()).map { FbNotif.fromJson(arr.getJSONObject(it)) }
    }

    @Synchronized
    private fun save(ctx: Context, next: List<FbNotif>) {
        val trimmed = next.sortedByDescending { it.time }.take(MAX)
        _list.value = trimmed
        prefs(ctx).edit().putString("list", JSONArray().apply { trimmed.forEach { put(it.toJson()) } }.toString()).apply()
    }

    @Synchronized
    fun add(ctx: Context, pkg: String, title: String, text: String, time: Long) {
        load(ctx)
        val cur = _list.value
        // Facebook hay cập nhật lại cùng một thông báo → bỏ bản trùng trong 10 phút gần nhất
        if (cur.any { it.pkg == pkg && it.title == title && it.text == text && kotlin.math.abs(it.time - time) < 10 * 60_000L }) return
        save(ctx, cur + FbNotif(time * 1000 + (cur.size % 1000), pkg, title, text, time))
    }

    fun markAllRead(ctx: Context) {
        load(ctx)
        if (_list.value.any { !it.read }) save(ctx, _list.value.map { it.copy(read = true) })
    }

    fun delete(ctx: Context, id: Long) = save(ctx, _list.value.filter { it.id != id })

    fun clear(ctx: Context, app: FbApp? = null) =
        save(ctx, if (app == null) emptyList() else _list.value.filter { it.app != app })

    /** Người dùng đã cho app đọc thông báo chưa. */
    fun hasAccess(ctx: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    fun component(ctx: Context) = ComponentName(ctx, FbListenerService::class.java)
}

/**
 * Đọc thông báo đến từ app Facebook / Messenger (cần bật "Quyền truy cập thông báo" cho app Nhắc nhở)
 * và lưu lại để xem gom một chỗ trong mục "Thông báo Facebook". Thông báo của app khác bị bỏ qua.
 */
class FbListenerService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (pkg !in FACEBOOK_PKGS && pkg !in MESSENGER_PKGS) return
        val n = sbn.notification ?: return
        // Bỏ thông báo tóm tắt nhóm, thông báo đang chạy (gọi video, tải lên…)
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        val ex = n.extras ?: return
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            .ifBlank { ex.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString().orEmpty() }
        val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return
        FbStore.add(applicationContext, pkg, title.trim(), text.trim(), sbn.postTime)
    }
}
