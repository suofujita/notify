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

/** Gói Facebook dùng để gom: 4 app trên + gói Facebook khác (trừ dịch vụ hệ thống của Facebook). */
fun isFacebookPkg(pkg: String): Boolean =
    pkg in FACEBOOK_PKGS || pkg in MESSENGER_PKGS ||
        (pkg.startsWith("com.facebook.") && pkg !in setOf("com.facebook.services", "com.facebook.appmanager", "com.facebook.system"))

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

    // ---- Chẩn đoán: dịch vụ đọc thông báo có đang chạy và thấy thông báo không ----
    fun setConnected(ctx: Context, on: Boolean) =
        prefs(ctx).edit().putLong(if (on) "connected_at" else "disconnected_at", System.currentTimeMillis()).apply()

    fun connectedAt(ctx: Context) = prefs(ctx).getLong("connected_at", 0L)
    fun disconnectedAt(ctx: Context) = prefs(ctx).getLong("disconnected_at", 0L)

    /** Ghi nhận app vừa gửi thông báo (để xem dịch vụ có nhận được thông báo nào không). */
    fun noteSeen(ctx: Context, pkg: String) {
        val p = prefs(ctx)
        val recent = (listOf(pkg) + p.getString("seen_pkgs", "").orEmpty().split(",").filter { it.isNotBlank() && it != pkg }).take(8)
        p.edit().putString("seen_pkgs", recent.joinToString(",")).putLong("seen_at", System.currentTimeMillis())
            .putInt("seen_count", p.getInt("seen_count", 0) + 1).apply()
    }

    fun seenPkgs(ctx: Context): List<String> = prefs(ctx).getString("seen_pkgs", "").orEmpty().split(",").filter { it.isNotBlank() }
    fun seenAt(ctx: Context) = prefs(ctx).getLong("seen_at", 0L)
    fun seenCount(ctx: Context) = prefs(ctx).getInt("seen_count", 0)

    /**
     * Nhờ hệ thống kết nối lại dịch vụ (khi đã cấp quyền mà dịch vụ bị tắt, hay gặp trên Xiaomi/Oppo…).
     * Tắt rồi bật lại component để hệ thống bind lại, kèm requestRebind.
     */
    fun rebind(ctx: Context) {
        val pm = ctx.packageManager
        val c = component(ctx)
        runCatching {
            pm.setComponentEnabledSetting(c, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, android.content.pm.PackageManager.DONT_KILL_APP)
            pm.setComponentEnabledSetting(c, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED, android.content.pm.PackageManager.DONT_KILL_APP)
        }
        runCatching { NotificationListenerService.requestRebind(c) }
    }

    /** Thông báo Facebook đang hiện trên máy (lấy từ dịch vụ khi đang kết nối). */
    fun importActive(ctx: Context): Int = FbListenerService.instance?.importActive() ?: -1
}

/**
 * Đọc thông báo đến từ app Facebook / Messenger (cần bật "Quyền truy cập thông báo" cho app Nhắc nhở)
 * và lưu lại để xem gom một chỗ trong mục "Thông báo Facebook". Thông báo của app khác bị bỏ qua.
 */
class FbListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        instance = this
        FbStore.setConnected(applicationContext, true)
        // Lấy luôn các thông báo Facebook đang hiện trên máy
        importActive()
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        FbStore.setConnected(applicationContext, false)
        // Bị hệ thống ngắt (tiết kiệm pin…) → xin kết nối lại
        runCatching { requestRebind(FbStore.component(applicationContext)) }
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        FbStore.noteSeen(applicationContext, sbn.packageName)
        handle(sbn)
    }

    /** Nhập các thông báo Facebook đang hiện; trả về số thông báo Facebook đang hiện. */
    fun importActive(): Int {
        val list = runCatching { activeNotifications }.getOrNull() ?: return 0
        var n = 0
        list.forEach { if (isFacebookPkg(it.packageName)) { n++; handle(it) } }
        return n
    }

    private fun handle(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (!isFacebookPkg(pkg)) return
        val n = sbn.notification ?: return
        // Thông báo đang chạy (gọi video, tải lên…) thì bỏ
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        val ex = n.extras ?: return
        val isSummary = n.flags and Notification.FLAG_GROUP_SUMMARY != 0

        // Tin nhắn Messenger thường dùng MessagingStyle: lấy tin mới nhất (người gửi + nội dung)
        val msgs = messagesOf(ex)
        if (msgs.isNotEmpty()) {
            val conv = ex.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString().orEmpty()
            msgs.takeLast(3).forEach { (sender, text, time) ->
                val title = when {
                    conv.isNotBlank() && sender.isNotBlank() && sender != conv -> "$sender · $conv"
                    sender.isNotBlank() -> sender
                    else -> conv.ifBlank { ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty() }
                }
                FbStore.add(applicationContext, pkg, title.trim(), text.trim(), if (time > 0) time else sbn.postTime)
            }
            return
        }

        val title = (ex.getCharSequence(Notification.EXTRA_TITLE)
            ?: ex.getCharSequence(Notification.EXTRA_TITLE_BIG)
            ?: ex.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE))?.toString().orEmpty()
        val lines = ex.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.map { it.toString() }.orEmpty()
        val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString().orEmpty()
        // Thông báo tóm tắt nhóm ("3 tin nhắn mới") chỉ lấy khi có nội dung từng dòng
        if (isSummary) {
            lines.takeLast(3).forEach { FbStore.add(applicationContext, pkg, title.trim(), it.trim(), sbn.postTime) }
            return
        }
        val body = text.ifBlank { lines.joinToString("\n") }
        if (title.isBlank() && body.isBlank()) return
        FbStore.add(applicationContext, pkg, title.trim(), body.trim(), sbn.postTime)
    }

    /** (người gửi, nội dung, thời gian) từ EXTRA_MESSAGES của MessagingStyle. */
    private fun messagesOf(ex: android.os.Bundle): List<Triple<String, String, Long>> {
        @Suppress("DEPRECATION")
        val arr = ex.getParcelableArray(Notification.EXTRA_MESSAGES) ?: return emptyList()
        return arr.mapNotNull { p ->
            val b = p as? android.os.Bundle ?: return@mapNotNull null
            val text = b.getCharSequence("text")?.toString().orEmpty()
            if (text.isBlank()) return@mapNotNull null
            @Suppress("DEPRECATION")
            val sender = b.getCharSequence("sender")?.toString()
                ?: (if (android.os.Build.VERSION.SDK_INT >= 28) (b.getParcelable("sender_person") as? android.app.Person)?.name?.toString() else null)
                ?: ""
            Triple(sender, text, b.getLong("time"))
        }
    }

    companion object {
        @Volatile var instance: FbListenerService? = null
    }
}
