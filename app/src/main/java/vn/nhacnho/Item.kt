package vn.nhacnho

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

enum class ItemType(private val vi: String, private val en: String) {
    REMINDER("Nhắc nhở", "Reminder"),
    EVENT("Sự kiện", "Event"),
    ALARM("Báo thức", "Alarm"),
    ;

    val label: String get() = tr(vi, en)
}

/**
 * Một mục duy nhất cho cả 3 loại:
 *  - REMINDER: nhắc 1 lần đúng [timeMillis]
 *  - EVENT:    sự kiện lúc [timeMillis], báo trước [remindBeforeMin] phút
 *  - ALARM:    báo thức [hour]:[minute], lặp theo [repeatDays] (rỗng = 1 lần)
 */
data class Item(
    val id: Int,
    val type: ItemType,
    val title: String,
    val timeMillis: Long = 0L,
    val hour: Int = 7,
    val minute: Int = 0,
    val repeatDays: Set<Int> = emptySet(), // Calendar.MONDAY..Calendar.SUNDAY
    val location: String = "",
    val note: String = "",
    val remindBeforeMin: Int = 15,
    val enabled: Boolean = true,
    val audioPath: String = "",            // file ghi âm (.m4a) trong bộ nhớ app
    val images: List<String> = emptyList(), // ảnh đính kèm (.jpg) trong bộ nhớ app
    val docs: List<Doc> = emptyList(),      // file đính kèm bất kỳ (pdf, docx, ...)
    val deletedAt: Long = 0L,               // > 0: đang nằm trong thùng rác
) {
    val inTrash: Boolean get() = deletedAt > 0

    /** Mọi file đính kèm của mục này. */
    val allPaths: Set<String>
        get() = (images + audioPath + docs.map { it.path }).filter { it.isNotEmpty() }.toSet()

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("type", type.name)
        .put("title", title)
        .put("time", timeMillis)
        .put("hour", hour)
        .put("minute", minute)
        .put("days", JSONArray(repeatDays.toList()))
        .put("location", location)
        .put("note", note)
        .put("before", remindBeforeMin)
        .put("enabled", enabled)
        .put("audio", audioPath)
        .put("images", JSONArray(images))
        .put("docs", JSONArray().apply { docs.forEach { put(it.toJson()) } })
        .put("deletedAt", deletedAt)

    companion object {
        fun fromJson(o: JSONObject): Item {
            val daysArr = o.optJSONArray("days") ?: JSONArray()
            val imgArr = o.optJSONArray("images") ?: JSONArray()
            val docArr = o.optJSONArray("docs") ?: JSONArray()
            return Item(
                id = o.getInt("id"),
                type = ItemType.valueOf(o.getString("type")),
                title = o.optString("title"),
                timeMillis = o.optLong("time"),
                hour = o.optInt("hour", 7),
                minute = o.optInt("minute", 0),
                repeatDays = (0 until daysArr.length()).map { daysArr.getInt(it) }.toSet(),
                location = o.optString("location"),
                note = o.optString("note"),
                remindBeforeMin = o.optInt("before", 15),
                enabled = o.optBoolean("enabled", true),
                audioPath = o.optString("audio"),
                images = (0 until imgArr.length()).map { imgArr.getString(it) },
                docs = (0 until docArr.length()).map { Doc.fromJson(docArr.getJSONObject(it)) },
                deletedAt = o.optLong("deletedAt", 0L),
            )
        }

        /** Mục trống (id = 0 nghĩa là chưa lưu). */
        fun blank(type: ItemType): Item {
            val c = Calendar.getInstance().apply {
                add(Calendar.HOUR_OF_DAY, 1)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return when (type) {
                ItemType.ALARM -> Item(0, type, tr("Báo thức", "Alarm"), hour = 6, minute = 30)
                else -> Item(0, type, "", timeMillis = c.timeInMillis)
            }
        }
    }
}

/** File đính kèm: đường dẫn trong app + tên gốc để hiển thị. */
data class Doc(val path: String, val name: String, val mime: String, val size: Long) {
    fun toJson(): JSONObject = JSONObject()
        .put("path", path).put("name", name).put("mime", mime).put("size", size)

    companion object {
        fun fromJson(o: JSONObject) = Doc(
            o.getString("path"), o.optString("name"),
            o.optString("mime", "*/*"), o.optLong("size"),
        )
    }
}

/** Bản ghi âm độc lập (tab Ghi âm). */
data class Recording(
    val id: Int,
    val name: String,
    val path: String,
    val createdAt: Long,
    val durationMs: Long,
    val deletedAt: Long = 0L,
    val category: String = "",
) {
    val inTrash: Boolean get() = deletedAt > 0

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("path", path)
        .put("createdAt", createdAt).put("duration", durationMs).put("deletedAt", deletedAt)
        .put("category", category)

    companion object {
        fun fromJson(o: JSONObject) = Recording(
            id = o.getInt("id"),
            name = o.optString("name"),
            path = o.getString("path"),
            createdAt = o.optLong("createdAt"),
            durationMs = o.optLong("duration"),
            deletedAt = o.optLong("deletedAt", 0L),
            category = o.optString("category"),
        )
    }
}

/** Việc cần làm: tích = xong (gạch ngang). */
data class Task(
    val id: Int,
    val title: String,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val doneAt: Long = 0L,
    val deletedAt: Long = 0L,
) {
    val inTrash: Boolean get() = deletedAt > 0

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("title", title).put("done", done)
        .put("createdAt", createdAt).put("doneAt", doneAt).put("deletedAt", deletedAt)

    companion object {
        fun fromJson(o: JSONObject) = Task(
            id = o.getInt("id"),
            title = o.optString("title"),
            done = o.optBoolean("done"),
            createdAt = o.optLong("createdAt"),
            doneAt = o.optLong("doneAt"),
            deletedAt = o.optLong("deletedAt", 0L),
        )
    }
}

/** Ghi chú theo ngày: điều khó hiểu / cần nhớ trong ngày, kèm ảnh và file. */
data class Note(
    val id: Int,
    val day: String, // "yyyy-MM-dd"
    val text: String,
    val images: List<String> = emptyList(),
    val docs: List<Doc> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val deletedAt: Long = 0L,
    val category: String = "",
    val ink: String = "", // file nét viết tay (Ink.kt), rỗng = không có
) {
    val inTrash: Boolean get() = deletedAt > 0
    val allPaths: Set<String> get() = (images + docs.map { it.path } + ink).filter { it.isNotEmpty() }.toSet()

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("day", day).put("text", text)
        .put("images", JSONArray(images))
        .put("docs", JSONArray().apply { docs.forEach { put(it.toJson()) } })
        .put("createdAt", createdAt).put("deletedAt", deletedAt)
        .put("category", category).put("ink", ink)

    companion object {
        fun fromJson(o: JSONObject): Note {
            val img = o.optJSONArray("images") ?: JSONArray()
            val doc = o.optJSONArray("docs") ?: JSONArray()
            return Note(
                id = o.getInt("id"),
                day = o.getString("day"),
                text = o.optString("text"),
                images = (0 until img.length()).map { img.getString(it) },
                docs = (0 until doc.length()).map { Doc.fromJson(doc.getJSONObject(it)) },
                createdAt = o.optLong("createdAt"),
                deletedAt = o.optLong("deletedAt", 0L),
                category = o.optString("category"),
                ink = o.optString("ink"),
            )
        }
    }
}

/** Một khoản chi tiêu (VNĐ). */
data class Expense(
    val id: Int,
    val day: String, // "yyyy-MM-dd"
    val amount: Long,
    val category: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val deletedAt: Long = 0L,
) {
    val inTrash: Boolean get() = deletedAt > 0

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("day", day).put("amount", amount).put("category", category)
        .put("note", note).put("createdAt", createdAt).put("deletedAt", deletedAt)

    companion object {
        fun fromJson(o: JSONObject) = Expense(
            id = o.getInt("id"),
            day = o.getString("day"),
            amount = o.optLong("amount"),
            category = o.optString("category", "Khác"),
            note = o.optString("note"),
            createdAt = o.optLong("createdAt"),
            deletedAt = o.optLong("deletedAt", 0L),
        )
    }
}

val EXPENSE_CATEGORIES = listOf("🍜 Ăn uống", "🛵 Đi lại", "📚 Học tập", "🛒 Mua sắm", "🐱 Thú cưng", "💡 Hoá đơn", "🎮 Giải trí", "📦 Khác")

private val EXPENSE_CATEGORIES_EN = listOf("🍜 Food", "🛵 Transport", "📚 Study", "🛒 Shopping", "🐱 Pets", "💡 Bills", "🎮 Fun", "📦 Other")

/**
 * Loại chi tiêu tự thêm (vd "☕ Cà phê", "🎁 Quà"). Lưu trong máy; loại mặc định ở [EXPENSE_CATEGORIES]
 * không xoá được. Xoá một loại tự thêm không đổi các khoản chi cũ (vẫn giữ tên loại đó).
 */
object ExpenseCats {
    private const val KEY = "expense_custom_cats"
    private val _custom = kotlinx.coroutines.flow.MutableStateFlow<List<String>?>(null)

    private fun prefs(ctx: android.content.Context) =
        ctx.applicationContext.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)

    fun custom(ctx: android.content.Context): kotlinx.coroutines.flow.StateFlow<List<String>?> {
        if (_custom.value == null) {
            val arr = runCatching { JSONArray(prefs(ctx).getString(KEY, "[]")) }.getOrElse { JSONArray() }
            _custom.value = (0 until arr.length()).map { arr.getString(it) }
        }
        return _custom
    }

    private fun save(ctx: android.content.Context, list: List<String>) {
        _custom.value = list
        prefs(ctx).edit().putString(KEY, JSONArray(list).toString()).apply()
    }

    /** Thêm loại mới; trả về tên đã chuẩn hoá (thêm emoji 🏷 nếu chưa có). */
    fun add(ctx: android.content.Context, emoji: String, name: String): String? {
        val n = name.trim()
        if (n.isEmpty()) return null
        val e = emoji.trim().ifEmpty { "🏷" }
        val full = "$e $n"
        val cur = custom(ctx).value.orEmpty()
        if (full !in cur && full !in EXPENSE_CATEGORIES) save(ctx, cur + full)
        return full
    }

    fun remove(ctx: android.content.Context, c: String) = save(ctx, custom(ctx).value.orEmpty() - c)

    /** Mặc định (trừ "Khác") + tự thêm + "Khác" ở cuối. */
    fun all(custom: List<String>): List<String> = EXPENSE_CATEGORIES.dropLast(1) + custom + EXPENSE_CATEGORIES.last()
}

/** Tên danh mục chi tiêu để hiển thị (dữ liệu vẫn lưu bằng tên tiếng Việt). */
fun categoryLabel(c: String): String {
    if (!Lang.isEn) return c
    val i = EXPENSE_CATEGORIES.indexOf(c)
    return if (i >= 0) EXPENSE_CATEGORIES_EN[i] else if (c == "Khác") "Other" else c
}

/** "yyyy-MM-dd" cho một thời điểm. */
fun dayKey(ms: Long): String =
    java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(ms))

fun dayToMillis(day: String): Long =
    java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(day)?.time ?: 0L

/** 1234567 → "1.234.567 ₫" */
fun vnd(amount: Long): String = String.format(java.util.Locale.US, "%,d ₫", amount).replace(',', '.')

/** Mục trong thùng rác bị xoá hẳn sau ngần này ngày. */
const val TRASH_DAYS = 30

const val EXTRA_ID = "item_id"
const val EXTRA_SNOOZE = "snooze"
const val ACTION_DISMISS = "vn.nhacnho.DISMISS"
const val ACTION_SNOOZE = "vn.nhacnho.SNOOZE"
const val SNOOZE_MINUTES = 5

/** Thông báo lịch học / lịch thi: mở mục Lịch học (1 = tab Lịch thi). */
const val EXTRA_OPEN_CLASSES = "open_classes"

/** Thứ tự hiển thị T2 → CN */
val WEEK_DAYS = listOf(
    Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY,
    Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY,
)

fun dayLabel(day: Int): String = when (day) {
    Calendar.SUNDAY -> tr("CN", "Sun")
    else -> if (Lang.isEn) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat")[day - 2]
    else "T$day" // Calendar.MONDAY = 2 → "T2" ... SATURDAY = 7 → "T7"
}

fun repeatText(days: Set<Int>): String = when {
    days.isEmpty() -> tr("Một lần", "Once")
    days.size == 7 -> tr("Hằng ngày", "Every day")
    days == WEEK_DAYS.take(5).toSet() -> tr("Thứ 2 – Thứ 6", "Mon – Fri")
    days == setOf(Calendar.SATURDAY, Calendar.SUNDAY) -> tr("Cuối tuần", "Weekends")
    else -> WEEK_DAYS.filter { it in days }.joinToString(", ") { dayLabel(it) }
}
