package vn.nhacnho

import org.json.JSONObject

/** Một điều ước trong mục 🪷 Điều ước. [doneAt] > 0 = đã thành hiện thực. */
data class Wish(
    val id: Int,
    val text: String,
    val note: String = "",
    /** Ngày mong đạt được "yyyy-MM-dd", "" = không đặt. */
    val targetDay: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val doneAt: Long = 0L,
) {
    val done: Boolean get() = doneAt > 0

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("text", text).put("note", note).put("targetDay", targetDay)
        .put("createdAt", createdAt).put("doneAt", doneAt)

    companion object {
        fun fromJson(o: JSONObject) = Wish(
            id = o.getInt("id"),
            text = o.optString("text"),
            note = o.optString("note"),
            targetDay = o.optString("targetDay"),
            createdAt = o.optLong("createdAt"),
            doneAt = o.optLong("doneAt"),
        )
    }
}
