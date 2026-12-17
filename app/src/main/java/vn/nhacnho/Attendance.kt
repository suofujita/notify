package vn.nhacnho

import org.json.JSONObject

/** Thời khoá biểu đang dùng: văn bản gốc + thứ 2 của tuần 1. Đọc lại mỗi lần đổi. */
data class TimetableState(
    val term: String,
    val week1: String,
    val raw: String,
    val manual: List<ManualChange> = emptyList(), // buổi học bù / đổi / nghỉ tự thêm
    val hidden: Set<String> = emptySet(),         // thay đổi gốc đã bị sửa / xoá (xem [changeKey])
) {
    /** Thời khoá biểu đã đọc, chưa gộp phần tự thêm. */
    val base: Timetable by lazy { TimetableParser.parse(raw) }
    val parsed: Timetable by lazy { base.withManual(manual, hidden) }
}

/** Điểm danh một buổi học (khoá = mã lớp|ngày). */
data class Attend(
    val key: String,
    val status: Int = 0,          // 0 = chưa đánh dấu, 1 = đi học, 2 = vắng
    val boards: Int = 0,          // số lần lên bảng
    val madeUp: Boolean = false,  // thí nghiệm: đã làm bù
    val madeUpDay: String = "",   // ngày làm bù "yyyy-MM-dd"
    val note: String = "",
) {
    val present: Boolean get() = status == PRESENT
    val absent: Boolean get() = status == ABSENT
    val isEmpty: Boolean get() = status == 0 && boards == 0 && !madeUp && note.isBlank()

    fun toJson(): JSONObject = JSONObject()
        .put("key", key).put("status", status).put("boards", boards)
        .put("madeUp", madeUp).put("madeUpDay", madeUpDay).put("note", note)

    companion object {
        const val PRESENT = 1
        const val ABSENT = 2

        fun fromJson(o: JSONObject) = Attend(
            key = o.getString("key"),
            status = o.optInt("status"),
            boards = o.optInt("boards"),
            madeUp = o.optBoolean("madeUp"),
            madeUpDay = o.optString("madeUpDay"),
            note = o.optString("note"),
        )
    }
}
