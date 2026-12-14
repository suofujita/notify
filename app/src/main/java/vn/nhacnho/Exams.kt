package vn.nhacnho

/**
 * Lịch thi cuối kỳ (ĐHBK Hà Nội), dán từ file lịch thi toàn trường. Mỗi dòng có dạng:
 *   Trường Điện - Điện tử 173832 ET3250 Thông tin số ĐTVT-K69C TC AB T19 Thứ tư 06.01.2027 Kíp 3 67 D7-403 210482
 *   (trường · mã lớp · mã HP · tên HP + ghi chú · nhóm · đợt · tuần · thứ · ngày thi · kíp · SL · phòng · mã lớp thi)
 *
 * File toàn trường rất dài nên app chỉ giữ các dòng thuộc lớp có trong thời khoá biểu (khớp theo mã lớp).
 */
data class Exam(
    val classCode: String,     // mã lớp học, vd 173832
    val courseCode: String,    // mã HP, vd ET3250
    val nameRaw: String,       // tên học phần + ghi chú (nguyên văn)
    val group: String,         // "TC" / "Nhóm 1" / "" (không rõ)
    val week: Int,             // tuần thi, vd 19
    val day: String,           // "yyyy-MM-dd"
    val kip: Int,              // kíp thi 1..5 (kíp đầu nếu thi nhiều kíp)
    val kipLabel: String,      // "3" hoặc "1-4"
    val room: String,
    val examCode: String,      // mã lớp thi
) {
    val startMin: Int get() = KIP_START[kip] ?: -1
    val timeText: String get() = tr("Kíp", "Slot") + " $kipLabel · ${hhmm(startMin)}"

    /** Thời điểm bắt đầu thi (theo giờ máy). */
    val startMillis: Long get() = dayToMillis(day) + startMin.coerceAtLeast(0) * 60_000L
}

/** Một môn thi: các nhóm của cùng một lớp thi chung ngày/kíp được gộp lại. */
data class ExamEntry(
    val name: String,
    val classCode: String,
    val courseCode: String,
    val day: String,
    val kip: Int,
    val week: Int,
    val rows: List<Exam>,
) {
    val startMin: Int get() = KIP_START[kip] ?: -1
    val startMillis: Long get() = rows.first().startMillis
    val rooms: String get() = rows.map { it.room }.distinct().joinToString(", ")
    val timeText: String get() = rows.first().timeText

    /** "Nhóm 1: D3-301 (mã 210545) · Nhóm 2: ..." hoặc "mã 210482". */
    val detail: String
        get() = if (rows.size == 1) rows[0].examCode.takeIf { it.isNotEmpty() }?.let { tr("mã lớp thi $it", "exam code $it") }.orEmpty()
        else rows.sortedBy { it.examCode }.joinToString(" · ") { "${it.group.ifEmpty { tr("Mã", "Code") }.replace("Nhóm", tr("Nhóm", "Group"))}: ${it.room} (" + tr("mã", "code") + " ${it.examCode})" }

    /** Khoá ổn định để làm id thông báo. */
    val key: String get() = "$classCode|$day|$kip"
}

/** Giờ bắt đầu các kíp thi (phút trong ngày), theo đầu file lịch thi. */
val KIP_START = mapOf(1 to 7 * 60, 2 to 9 * 60 + 30, 3 to 12 * 60 + 30, 4 to 15 * 60, 5 to 17 * 60 + 30)

data class ExamState(val term: String, val raw: String) {
    val exams: List<Exam> by lazy { ExamParser.parse(raw) }

    /** Lịch thi của các lớp trong thời khoá biểu, gộp nhóm, xếp theo giờ thi. */
    fun entries(tkb: Timetable): List<ExamEntry> {
        val byClass = tkb.courses.associateBy { it.classCode }
        val byCode = tkb.courses.groupBy { it.courseCode }
        val mine = if (tkb.isEmpty) exams else exams.filter { it.classCode in byClass }
        return mine.groupBy { Triple(it.classCode, it.day, it.kip) }.map { (k, rows) ->
            val c = byClass[k.first] ?: byCode[rows[0].courseCode]?.firstOrNull()
            ExamEntry(
                name = c?.name ?: rows[0].nameRaw,
                classCode = k.first,
                courseCode = rows[0].courseCode,
                day = k.second,
                kip = k.third,
                week = rows[0].week,
                rows = rows,
            )
        }.sortedWith(compareBy({ it.day }, { it.kip }))
    }

    /** Môn (mã HP) trong thời khoá biểu, có lịch học, mà không thấy trong lịch thi. */
    fun missing(tkb: Timetable): List<ClassCourse> {
        val examCodes = entries(tkb).map { it.courseCode }.toSet()
        return tkb.courses.filter { !it.isLab && it.kind != "DA" && it.courseCode !in examCodes }
            .distinctBy { it.courseCode }
    }
}

object ExamParser {
    private val ROW = Regex(
        """(?<!\d)(\d{5,7})\s+([A-Z]{2,4}\d{3,5}[A-Z]?)\s+(.+?)\s+(A|B|AB)\s+T(\d{1,2})\s+""" +
            """(?:Thứ\s+\S+|Chủ\s+nhật|CN)\s+(\d{1,2})[./-](\d{1,2})[./-](\d{4})\s+Kíp\s*(\d(?:\s*-\s*\d)?)\s+\d+\s+(.+?)\s+(\d{5,7}|NULL)\s*$""",
    )

    private val GROUP = Regex("""(?<=\s)(TC|Nhóm\s*\d+)$""")

    fun parse(text: String): List<Exam> = text.replace(' ', ' ').lineSequence().mapNotNull { line ->
        val m = ROW.find(line) ?: return@mapNotNull null
        val g = m.groupValues
        val head = g[3].trim()
        val grp = GROUP.find(head)
        Exam(
            classCode = g[1],
            courseCode = g[2],
            nameRaw = grp?.let { head.substring(0, it.range.first).trim() } ?: head,
            group = grp?.value?.replace(Regex("""\s+"""), " ") ?: "",
            week = g[5].toInt(),
            day = "%04d-%02d-%02d".format(g[8].toInt(), g[7].toInt(), g[6].toInt()),
            kip = g[9].first().digitToInt(),
            kipLabel = g[9].replace(" ", ""),
            room = g[10],
            examCode = g[11].takeIf { it != "NULL" }.orEmpty(),
        )
    }.distinct().toList()

    /** Chỉ giữ các dòng của lớp có trong [tkb] (để không phải lưu cả file toàn trường). */
    fun filterFor(text: String, tkb: Timetable): String {
        val codes = tkb.courses.map { it.classCode }.toSet()
        return text.lineSequence().filter { line ->
            ROW.find(line)?.let { it.groupValues[1] in codes } ?: false
        }.joinToString("\n")
    }
}

/** Lịch thi cuối kỳ 20261, lọc từ LTCK-20261-14122026 theo các lớp trong thời khoá biểu. */
const val SEED_EXAM_TERM = "20261"

val SEED_EXAMS = """
Trường Điện - Điện tử 176464 ET2080 Cơ sở kỹ thuật đo lường ĐTVT-K68S Nhóm 2 AB T19 Thứ sáu 08.01.2027 Kíp 4 35 TC-402 210391
Trường Điện - Điện tử 176464 ET2080 Cơ sở kỹ thuật đo lường ĐTVT-K68S Nhóm 1 AB T19 Thứ sáu 08.01.2027 Kíp 4 36 TC-402 210390
Trường Điện - Điện tử 173855 ET3241 Điện tử tương tự II ĐTVT-K68S TC AB T20 Thứ ba 12.01.2027 Kíp 4 55 D9-205 210473
Trường Điện - Điện tử 173832 ET3250 Thông tin số ĐTVT-K69C TC AB T19 Thứ tư 06.01.2027 Kíp 3 67 D7-403 210482
Trường Điện - Điện tử 173835 ET3300 Kỹ thuật vi xử lý ĐTVT-K69C Nhóm 1 AB T20 Thứ hai 11.01.2027 Kíp 3 40 D3-301 210545
Trường Điện - Điện tử 173835 ET3300 Kỹ thuật vi xử lý ĐTVT-K69C Nhóm 2 AB T20 Thứ hai 11.01.2027 Kíp 3 40 D3-301 210546
Trường Điện - Điện tử 173799 ET4020 Xử lý tín hiệu số ĐTVT-K69S Nhóm 1 AB T20 Thứ sáu 15.01.2027 Kíp 3 48 D3-101 210581
Trường Điện - Điện tử 173799 ET4020 Xử lý tín hiệu số ĐTVT-K69S Nhóm 2 AB T20 Thứ sáu 15.01.2027 Kíp 3 48 D3-101 210582
Trường Điện - Điện tử 173873 ET4070 Cơ sở truyền số liệu ĐTVT-K68C TC AB T19 Thứ năm 07.01.2027 Kíp 4 61 D7-203 210609
"""
