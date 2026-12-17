package vn.nhacnho

import org.json.JSONArray
import org.json.JSONObject

/**
 * Buổi học bù / đổi buổi / nghỉ do người dùng tự thêm hoặc sửa trong app
 * (bổ sung cho phần "Thay đổi" đọc được từ thời khoá biểu đã dán).
 *
 * - [fromDay] rỗng, [toDay] có  → học bù thêm một buổi vào ngày [toDay]
 * - [fromDay] có,  [toDay] có  → buổi ngày [fromDay] chuyển sang [toDay] (cùng ngày = đổi giờ / phòng)
 * - [fromDay] có,  [toDay] null → buổi ngày [fromDay] được nghỉ
 */
data class ManualChange(
    val id: Long,
    val classCode: String,
    val fromDay: String,
    val toDay: String?,
    val startMin: Int = -1,
    val endMin: Int = -1,
    val room: String = "",
    val note: String = "",
) {
    val kind: Int get() = when {
        fromDay.isEmpty() -> EXTRA
        toDay == null -> CANCEL
        else -> MOVE
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("classCode", classCode).put("fromDay", fromDay).put("toDay", toDay ?: "")
        .put("startMin", startMin).put("endMin", endMin).put("room", room).put("note", note)

    fun describe(): String {
        val time = if (startMin >= 0) " ${hhmm(startMin)}–${hhmm(endMin)}" else ""
        val where = if (room.isNotEmpty()) " · 📍 $room" else ""
        val base = when (kind) {
            EXTRA -> tr("Học bù ngày ${dayShort(toDay.orEmpty())}", "Make-up class on ${dayShort(toDay.orEmpty())}") + time + where
            CANCEL -> tr("Nghỉ buổi ngày ${dayShort(fromDay)}", "No class on ${dayShort(fromDay)}")
            else -> tr("Buổi ngày ${dayShort(fromDay)} chuyển sang ${dayShort(toDay.orEmpty())}", "Class on ${dayShort(fromDay)} moved to ${dayShort(toDay.orEmpty())}") + time + where
        }
        return base + if (note.isNotBlank()) " · ${note.trim()}" else ""
    }

    fun toClassChange() = ClassChange(
        fromDay = fromDay, toDay = toDay, startMin = startMin, endMin = endMin, room = room,
        text = "✏️ " + describe(), manualId = id,
    )

    companion object {
        const val EXTRA = 0
        const val MOVE = 1
        const val CANCEL = 2

        fun fromJson(o: JSONObject) = ManualChange(
            o.getLong("id"), o.optString("classCode"), o.optString("fromDay"),
            o.optString("toDay").ifEmpty { null },
            o.optInt("startMin", -1), o.optInt("endMin", -1), o.optString("room"), o.optString("note"),
        )

        fun listToJson(list: List<ManualChange>): String = JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()
        fun listFromJson(s: String?): List<ManualChange> = runCatching {
            val a = JSONArray(s ?: "[]")
            List(a.length()) { fromJson(a.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }
}

/** Khoá để ẩn một thay đổi đọc từ thời khoá biểu (khi người dùng sửa / xoá nó). */
fun changeKey(classCode: String, ch: ClassChange) = "$classCode|${ch.fromDay}|${ch.toDay ?: ""}"

/** Gộp thay đổi tự thêm vào thời khoá biểu, bỏ các thay đổi gốc đã bị ẩn. */
fun Timetable.withManual(manual: List<ManualChange>, hidden: Set<String>): Timetable {
    if (manual.isEmpty() && hidden.isEmpty()) return this
    return Timetable(
        courses.map { c ->
            c.copy(
                changes = c.changes.filter { changeKey(c.classCode, it) !in hidden } +
                    manual.filter { it.classCode == c.classCode }.map { it.toClassChange() },
            )
        },
    )
}
