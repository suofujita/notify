package vn.nhacnho

import java.util.Calendar

/**
 * Thời khoá biểu dán từ trang đăng ký học (dạng bảng "Học phần · Lịch học").
 *
 * Ví dụ một ô "Lịch học":
 *   Chiều T2, Tuần: 2-9,11-18
 *   Tiết 4 - 6 [15:05 - 17:30]
 *   D3-405  Kỳ AB
 *   Thay đổi:
 *   1. Buổi học ngày 23-11-2026, từ tiết 4 đến 6 tại D3-405 chuyển sang ngày 30-11-2026 ...
 *
 * App lưu nguyên văn bản đã dán và đọc lại mỗi lần mở, nên sửa bộ đọc thì lịch cũ cũng được đọc lại.
 */
data class ClassSlot(
    val weekday: Int,          // Calendar.MONDAY..Calendar.SUNDAY
    val weeks: Set<Int>,       // các tuần học
    val part: String,          // "Sáng" / "Chiều" / "Tối"
    val startMin: Int = -1,    // phút trong ngày, -1 = chưa rõ
    val endMin: Int = -1,
    val periods: String = "",  // "Tiết 4 - 6"
    val room: String = "",
)

/** Một thay đổi lẻ: buổi ngày [fromDay] nghỉ, hoặc chuyển sang [toDay] (cùng ngày = đổi giờ / phòng). */
data class ClassChange(
    val fromDay: String,       // "yyyy-MM-dd"
    val toDay: String?,        // null = nghỉ
    val startMin: Int = -1,
    val endMin: Int = -1,
    val room: String = "",
    val text: String,          // nguyên văn để hiển thị
    val manualId: Long = 0,    // khác 0: buổi tự thêm / sửa trong app (xem [ManualChange])
)

data class ClassCourse(
    val name: String,
    val classCode: String,     // mã lớp, vd 771674
    val courseCode: String,    // mã HP, vd ET3300
    val kind: String,          // "TN", "LT+BT", ...
    val slots: List<ClassSlot>,
    val changes: List<ClassChange>,
) {
    /** Học phần thí nghiệm (TN). */
    val isLab: Boolean get() = kind.split('+', ' ').any { it.trim().equals("TN", true) }
    val title: String get() = if (kind.isNotEmpty()) "$name ($kind)" else name
}

/** Một buổi học cụ thể trên lịch. */
data class ClassSession(
    val course: ClassCourse,
    val day: String,
    val startMin: Int,
    val endMin: Int,
    val room: String,
    val week: Int,
    val periods: String,
    val changeNote: String = "", // khác rỗng: buổi này đã bị đổi
) {
    /** Khoá để lưu điểm danh của buổi này. */
    val key: String get() = "${course.classCode}|$day"
    val timeText: String get() = "${hhmm(startMin)}–${hhmm(endMin)}"
}

data class Timetable(val courses: List<ClassCourse>) {
    val isEmpty: Boolean get() = courses.isEmpty()

    /** Các buổi học trong ngày [day], biết thứ 2 của tuần 1 là [week1]. */
    fun sessionsOn(day: String, week1: String): List<ClassSession> {
        if (week1.isEmpty() || courses.isEmpty()) return emptyList()
        val week = weekOf(day, week1)
        val weekday = Calendar.getInstance().apply { timeInMillis = dayToMillis(day) }.get(Calendar.DAY_OF_WEEK)
        val out = ArrayList<ClassSession>()
        for (c in courses) {
            for (s in c.slots) {
                if (s.weekday != weekday || week !in s.weeks) continue
                // Buổi này có bị đổi không?
                if (c.changes.any { it.fromDay == day }) continue
                out += ClassSession(c, day, s.startMin, s.endMin, s.room, week, s.periods)
            }
            for (ch in c.changes) {
                if (ch.toDay != day) continue
                val base = c.slots.firstOrNull {
                    ch.fromDay.isNotEmpty() &&
                        it.weekday == Calendar.getInstance().apply { timeInMillis = dayToMillis(ch.fromDay) }
                            .get(Calendar.DAY_OF_WEEK)
                } ?: c.slots.firstOrNull()
                out += ClassSession(
                    c, day,
                    if (ch.startMin >= 0) ch.startMin else base?.startMin ?: -1,
                    if (ch.endMin >= 0) ch.endMin else base?.endMin ?: -1,
                    ch.room.ifEmpty { base?.room.orEmpty() },
                    week, "",
                    changeNote = when {
                        ch.fromDay.isEmpty() -> tr("Học bù", "Make-up class")
                        ch.fromDay == day -> tr("Đổi giờ/phòng", "Time/room changed")
                        else -> tr("Học bù (từ ${dayShort(ch.fromDay)})", "Make-up (from ${dayShort(ch.fromDay)})")
                    },
                )
            }
        }
        return out.sortedBy { it.startMin }
    }

    /** Buổi bị nghỉ / chuyển đi trong ngày [day] (để báo trên lịch). */
    fun movedAwayOn(day: String): List<Pair<ClassCourse, ClassChange>> =
        courses.flatMap { c -> c.changes.filter { it.fromDay == day && it.toDay != day }.map { c to it } }

    /** Mọi buổi học trong kỳ (theo thứ tự ngày, giờ). */
    fun allSessions(week1: String): List<ClassSession> {
        if (week1.isEmpty() || courses.isEmpty()) return emptyList()
        val start = java.time.LocalDate.parse(week1)
        val days = sortedSetOf<String>()
        for (i in 0 until maxWeek * 7) days += start.plusDays(i.toLong()).toString()
        days += changeDays
        return days.flatMap { sessionsOn(it, week1) }
    }

    /** Tuần lớn nhất có học (để biết lịch kéo dài tới đâu). */
    val maxWeek: Int get() = courses.flatMap { c -> c.slots.flatMap { it.weeks } }.maxOrNull() ?: 0

    /** Mọi ngày có thay đổi (để chấm lên lịch cả khi ngoài các tuần học). */
    val changeDays: Set<String>
        get() = courses.flatMap { c -> c.changes.flatMap { listOfNotNull(it.fromDay, it.toDay) } }.filter { it.length == 10 }.toSet()
}

/** Tuần thứ mấy (tuần 1 bắt đầu từ thứ 2 [week1]); trước tuần 1 thì ≤ 0. */
fun weekOf(day: String, week1: String): Int {
    val days = Math.floorDiv(daysBetween(week1, day), 7)
    return days + 1
}

/** Số ngày từ [a] tới [b] ("yyyy-MM-dd"), không bị lệch giờ. */
fun daysBetween(a: String, b: String): Int {
    fun epochDay(s: String): Long {
        val (y, m, d) = s.split("-").map { it.toInt() }
        return java.time.LocalDate.of(y, m, d).toEpochDay()
    }
    return (epochDay(b) - epochDay(a)).toInt()
}

/** Thứ 2 của tuần 1, khi biết hôm nay ([today]) là tuần [weekNow]. */
fun week1FromCurrent(today: String, weekNow: Int): String {
    val (y, m, d) = today.split("-").map { it.toInt() }
    val t = java.time.LocalDate.of(y, m, d)
    val monday = t.minusDays((t.dayOfWeek.value - 1).toLong())
    return monday.minusWeeks((weekNow - 1).toLong()).toString()
}

fun dayShort(day: String): String = day.split("-").let { if (it.size == 3) "${it[2]}/${it[1]}" else day }

fun hhmm(min: Int): String = if (min < 0) "--:--" else "%02d:%02d".format(min / 60, min % 60)

object TimetableParser {
    private val COURSE = Regex("""(\d{4,8})\s*-\s*([A-Z]{2,4}\d{3,5}[A-Z]?)(?:\s*\(([^)\n]{1,20})\))?""")
    private val SLOT = Regex("""(Sáng|Chiều|Tối)\s*(T\s?[2-7]|CN|Thứ\s*[2-7]|Chủ\s*nhật)\s*,?\s*Tuần\s*:?\s*(\d+(?:\s*[-–]\s*\d+)?(?:\s*,\s*\d+(?:\s*[-–]\s*\d+)?)*)""", RegexOption.IGNORE_CASE)
    private val TIME = Regex("""(\d{1,2})\s*[:h]\s*(\d{2})\s*(?:[-–]|đến)\s*(\d{1,2})\s*[:h]\s*(\d{2})""")
    private val PERIOD = Regex("""[Tt]iết\s*(\d{1,2})\s*(?:[-–]|đến)\s*(\d{1,2})""")
    private val ROOM = Regex("""(?<![\w-])([A-Z][A-Z0-9]{0,4}-[A-Z0-9][A-Z0-9.]{1,6}|SVĐ?\d*|SVD\d*|Online)(?![\w-])""")
    private val CHANGE = Regex("""Buổi\s+học\s+ngày\s*(\d{1,2})[-/.](\d{1,2})[-/.](\d{4})""", RegexOption.IGNORE_CASE)
    private val DATE = Regex("""(\d{1,2})[-/.](\d{1,2})[-/.](\d{4})""")
    private val CANCEL = Regex("""nghỉ|hủy|huỷ|không\s+học|tạm\s+dừng""", RegexOption.IGNORE_CASE)

    private enum class K { COURSE, SLOT, TIME, PERIOD, ROOM, CHANGE }
    private class Tok(val k: K, val m: MatchResult)

    fun parse(text: String): Timetable {
        val t = text.replace(' ', ' ').replace("\r", "")
        // Đoạn "Buổi học ngày …" chạy tới đoạn thay đổi tiếp theo, hoặc học phần / lịch học tiếp theo.
        val changeStarts = CHANGE.findAll(t).toList()
        val hardStops = (COURSE.findAll(t) + SLOT.findAll(t)).map { it.range.first }.toList()
        val changeRanges = changeStarts.mapIndexed { i, m ->
            val nextChange = changeStarts.getOrNull(i + 1)?.range?.first ?: t.length
            val nextHard = hardStops.filter { it > m.range.first }.minOrNull() ?: t.length
            var end = minOf(nextChange, nextHard)
            // Một thay đổi thường nằm trên một dòng; chỉ nối dòng sau khi câu chưa có "chuyển"/"nghỉ" (tối đa 3 dòng).
            val tab = t.indexOf('\t', m.range.first).let { if (it < 0) t.length else it }
            end = minOf(end, tab)
            var p = m.range.first
            for (line in 0 until 3) {
                val nl = t.indexOf('\n', p)
                if (nl < 0 || nl >= end) break
                val seg = t.substring(m.range.first, nl)
                if (line == 2 || seg.contains("chuyển", true) || CANCEL.containsMatchIn(seg)) { end = nl; break }
                p = nl + 1
            }
            // bỏ số thứ tự "2." của thay đổi kế tiếp
            val tail = t.substring(m.range.first, end)
            val numbered = Regex("""\s\d{1,2}\.\s*$""").find(tail)
            if (numbered != null) end = m.range.first + numbered.range.first
            m.range.first until end
        }
        fun inChange(i: Int) = changeRanges.any { i in it }

        val toks = ArrayList<Tok>()
        changeStarts.forEach { toks += Tok(K.CHANGE, it) }
        fun add(k: K, r: Regex) = r.findAll(t).filter { !inChange(it.range.first) }.forEach { toks += Tok(k, it) }
        add(K.COURSE, COURSE); add(K.SLOT, SLOT); add(K.TIME, TIME); add(K.PERIOD, PERIOD); add(K.ROOM, ROOM)
        toks.sortBy { it.m.range.first }

        class Draft(val name: String, val cls: String, val code: String, val kind: String) {
            val slots = ArrayList<ClassSlot>()
            val changes = ArrayList<ClassChange>()
        }
        val drafts = ArrayList<Draft>()
        var lastEnd = 0
        var skipUntil = -1
        for ((i, tok) in toks.withIndex()) {
            val m = tok.m
            if (m.range.first < skipUntil) continue
            val cur = drafts.lastOrNull()
            when (tok.k) {
                K.COURSE -> {
                    val before = t.substring(lastEnd, m.range.first)
                    val name = before.split('\n', '\t').map { it.trim() }.lastOrNull { it.isNotEmpty() }.orEmpty()
                        .trimEnd('-', '–', ' ')
                    drafts += Draft(name.ifEmpty { m.groupValues[2] }, m.groupValues[1], m.groupValues[2], m.groupValues[3].trim())
                }
                K.SLOT -> if (cur != null) {
                    cur.slots += ClassSlot(
                        weekday = weekdayOf(m.groupValues[2]),
                        weeks = parseWeeks(m.groupValues[3]),
                        part = m.groupValues[1].replaceFirstChar { it.uppercase() },
                    )
                }
                K.TIME -> {
                    val s = cur?.slots?.lastOrNull()
                    if (s != null && s.startMin < 0) {
                        val g = m.groupValues
                        cur.slots[cur.slots.size - 1] = s.copy(
                            startMin = g[1].toInt() * 60 + g[2].toInt(),
                            endMin = g[3].toInt() * 60 + g[4].toInt(),
                        )
                    }
                }
                K.PERIOD -> {
                    val s = cur?.slots?.lastOrNull()
                    if (s != null && s.periods.isEmpty()) {
                        val a = m.groupValues[1].toInt()
                        val b = m.groupValues[2].toInt()
                        var ns = s.copy(periods = "Tiết $a - $b")
                        // Chưa có giờ cụ thể → tạm tính theo tiết (giờ trong [..] phía sau sẽ không ghi đè vì đã có)
                        val next = toks.getOrNull(i + 1)
                        val timeFollows = next?.k == K.TIME && next.m.range.first - m.range.last < 6
                        if (s.startMin < 0 && !timeFollows) {
                            periodTime(s.part, a, b)?.let { (st, en) -> ns = ns.copy(startMin = st, endMin = en) }
                        }
                        cur.slots[cur.slots.size - 1] = ns
                    }
                }
                K.ROOM -> {
                    val s = cur?.slots?.lastOrNull()
                    if (s != null && s.room.isEmpty()) cur.slots[cur.slots.size - 1] = s.copy(room = m.groupValues[1])
                }
                K.CHANGE -> if (cur != null) {
                    val range = changeRanges.first { m.range.first in it }
                    cur.changes += parseChange(t.substring(range.first, range.last + 1), cur.slots.lastOrNull())
                    skipUntil = range.last + 1
                }
            }
            lastEnd = maxOf(lastEnd, if (tok.k == K.CHANGE) skipUntil else m.range.last + 1)
        }
        return Timetable(
            drafts.map { ClassCourse(it.name, it.cls, it.code, it.kind, it.slots.toList(), it.changes.toList()) },
        )
    }

    private fun parseChange(raw: String, slot: ClassSlot?): ClassChange {
        val text = raw.trim().replace(Regex("""\s+"""), " ")
        val from = CHANGE.find(text)!!
        val fromDay = dateKey(from.groupValues[1], from.groupValues[2], from.groupValues[3])
        val idx = text.indexOf("chuyển", ignoreCase = true)
        val before = if (idx >= 0) text.substring(0, idx) else text
        val after = if (idx >= 0) text.substring(idx) else ""
        val movesSomewhere = DATE.containsMatchIn(after) || TIME.containsMatchIn(after) ||
            PERIOD.containsMatchIn(after) || ROOM.containsMatchIn(after)
        // Không nói chuyển đi đâu, hoặc ghi "nghỉ" → buổi đó nghỉ
        if (!movesSomewhere) return ClassChange(fromDay, null, text = text)
        val toDay = DATE.find(after)?.let { dateKey(it.groupValues[1], it.groupValues[2], it.groupValues[3]) } ?: fromDay
        var st = -1
        var en = -1
        TIME.find(after)?.let {
            val g = it.groupValues
            st = g[1].toInt() * 60 + g[2].toInt(); en = g[3].toInt() * 60 + g[4].toInt()
        } ?: PERIOD.find(after)?.let {
            // Phần thay đổi đánh số tiết 1–12 cả ngày (1–6 sáng, 7–12 chiều)
            periodTime("Sáng", it.groupValues[1].toInt(), it.groupValues[2].toInt())?.let { (a, b) -> st = a; en = b }
        }
        val room = ROOM.find(after)?.groupValues?.get(1).orEmpty()
        return ClassChange(fromDay, toDay, st, en, room, text)
    }

    private fun dateKey(d: String, m: String, y: String) = "%04d-%02d-%02d".format(y.toInt(), m.toInt(), d.toInt())

    private fun weekdayOf(s: String): Int {
        val digit = s.firstOrNull { it.isDigit() }
        return if (digit == null) Calendar.SUNDAY else digit.digitToInt() // "T2" → 2 = Calendar.MONDAY
    }

    fun parseWeeks(s: String): Set<Int> = s.split(',').flatMap { part ->
        val p = part.trim().split('-', '–').mapNotNull { it.trim().toIntOrNull() }
        when (p.size) {
            1 -> listOf(p[0])
            2 -> (p[0]..p[1]).toList()
            else -> emptyList()
        }
    }.toSet()

    // Giờ tiết học (ĐHBK Hà Nội): mỗi buổi 6 tiết; tiết 7–12 = tiết 1–6 buổi chiều.
    private val MORNING = listOf(6 * 60 + 45, 7 * 60 + 30, 8 * 60 + 25, 9 * 60 + 20, 10 * 60 + 15, 11 * 60)
    private val AFTERNOON = listOf(12 * 60 + 30, 13 * 60 + 15, 14 * 60 + 10, 15 * 60 + 5, 16 * 60, 16 * 60 + 45)
    private val EVENING = listOf(18 * 60, 18 * 60 + 45, 19 * 60 + 30, 20 * 60 + 15)

    /** (bắt đầu, kết thúc) của tiết [a]..[b], mỗi tiết 45 phút. */
    fun periodTime(part: String, a: Int, b: Int): Pair<Int, Int>? {
        var p = part.lowercase()
        var x = a
        var y = b
        if (x > 6 && p != "tối") { p = "chiều"; x -= 6; y -= 6 }
        val table = when (p) {
            "chiều" -> AFTERNOON
            "tối" -> EVENING
            else -> MORNING
        }
        if (x < 1 || y < x || y > table.size) return null
        return table[x - 1] to table[y - 1] + 45
    }
}
