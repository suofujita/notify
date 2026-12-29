package vn.nhacnho

import org.json.JSONObject

/** Tín chỉ tích lũy theo chương trình đào tạo (tab "Tích lũy" trong Kết quả học tập). Danh sách môn: [PROGRAM]. */
data class ProgramCourse(val code: String, val name: String, val term: String, val credits: Int)

enum class GroupKind {
    /** Bắt buộc đủ tín chỉ để tốt nghiệp. */
    CORE,

    /** Chọn 1 trong 6 mô đun. */
    MODULE,

    /** Học phần 0 tín chỉ (GDTC, GDQP, ngoại ngữ): chỉ đếm số môn đã qua. */
    ZERO,

    /** Không cộng vào tổng tốt nghiệp cử nhân. */
    EXTRA,
}

/** [required] = số tín chỉ cần đạt của nhóm. */
class ProgramGroup(
    val id: String,
    private val vi: String,
    private val en: String,
    val kind: GroupKind,
    val required: Int,
    rows: String,
) {
    val name: String get() = tr(vi, en)
    val courses: List<ProgramCourse> = rows.lines().map { it.trim() }.filter { it.isNotEmpty() }.map {
        val (code, name, term, credits) = it.split('|')
        ProgramCourse(code, name, term, credits.toInt())
    }
}

/**
 * Những gì người dùng ghi cho một học phần. Đủ điểm QT + CK thì điểm chữ tính từ điểm;
 * chưa đủ thì dùng [letter] chọn tay. [passed] = đã qua nhưng chưa biết điểm (vd nhập từ PDF).
 */
data class ProgramEntry(
    val passed: Boolean = false,
    val letter: String = "",
    val process: Double? = null,
    val final: Double? = null,
    val weight: Double = 0.7,
) {
    val isEmpty: Boolean get() = !passed && letter.isEmpty() && process == null && final == null

    fun toJson(): JSONObject = JSONObject().put("passed", passed).put("letter", letter).put("weight", weight).apply {
        process?.let { put("process", it) }
        final?.let { put("final", it) }
    }

    companion object {
        fun fromJson(o: JSONObject) = ProgramEntry(
            passed = o.optBoolean("passed"),
            letter = o.optString("letter"),
            process = if (o.has("process")) o.getDouble("process") else null,
            final = if (o.has("final")) o.getDouble("final") else null,
            weight = o.optDouble("weight", 0.7),
        )
    }
}

/** [entries]: mã HP → điểm. [module]: id mô đun đã chọn, "" = tự lấy mô đun đạt nhiều tín chỉ nhất. */
data class ProgramState(val module: String = "", val entries: Map<String, ProgramEntry> = emptyMap()) {
    fun with(code: String, e: ProgramEntry): ProgramState =
        copy(entries = if (e.isEmpty) entries - code else entries + (code to e))

    fun toJson(): JSONObject = JSONObject().put("module", module)
        .put("entries", JSONObject().apply { entries.forEach { (k, v) -> put(k, v.toJson()) } })

    companion object {
        fun fromJson(raw: String?): ProgramState = try {
            val o = JSONObject(raw.orEmpty())
            val e = o.optJSONObject("entries") ?: JSONObject()
            ProgramState(o.optString("module"), e.keys().asSequence().associateWith { ProgramEntry.fromJson(e.getJSONObject(it)) })
        } catch (e: Exception) {
            ProgramState()
        }
    }
}

/** Kết quả một học phần sau khi gộp điểm ghi ở tab Tích lũy với môn cùng tên ở tab Điểm chính thức. */
data class ProgramResult(
    val course: ProgramCourse,
    val process: Double?,
    val final: Double?,
    val weight: Double,
    val score: Double?,
    val grade: Grade?,
    val earned: Boolean,
    /** Môn cùng tên trong Điểm chính thức; có thì điểm QT/CK lưu ở đó, hai tab luôn khớp nhau. */
    val study: Course?,
)

/** Tên môn để so khớp: "Giải tích II" = "giải tích 2". */
fun courseKey(name: String): String = java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFC)
    .lowercase().replace(Regex("[^\\p{L}\\p{N}+]+"), " ").trim()
    .replace(Regex(" iii$"), " 3").replace(Regex(" ii$"), " 2").replace(Regex(" i$"), " 1")

/** Tính lại mọi thứ của tab Tích lũy từ điểm hiện có. */
class ProgramSummary(state: ProgramState, active: List<Course>) {
    private val studyByKey: Map<String, Course> = active.groupBy { courseKey(it.name) }.mapValues { (_, list) ->
        // Học lại: lấy lần điểm cao nhất, chưa lần nào có điểm thì lấy lần mới nhất
        list.filter { it.grade != null }.maxByOrNull { it.grade!!.point * 100 + (it.score ?: 0.0) }
            ?: list.maxBy { it.createdAt }
    }

    val results: Map<String, ProgramResult> = PROGRAM.flatMap { it.courses }.distinctBy { it.code }.associate { c ->
        val e = state.entries[c.code] ?: ProgramEntry()
        val own = Course(0, "", c.name, c.credits, e.weight, e.process, e.final)
        val study = studyByKey[courseKey(c.name)]
        val src = if (study != null && (study.process != null || study.final != null || own.grade == null)) study else own
        val grade = src.grade ?: gradeByLetter(e.letter)
        c.code to ProgramResult(
            c, src.process, src.final, src.weight, src.score, grade,
            earned = if (grade != null) grade.letter != "F" else e.passed,
            study = study,
        )
    }

    fun of(g: ProgramGroup): List<ProgramResult> = g.courses.map { results.getValue(it.code) }
    fun earnedIn(g: ProgramGroup): Int = of(g).filter { it.earned }.sumOf { it.course.credits }

    val module: ProgramGroup = PROGRAM.filter { it.kind == GroupKind.MODULE }.let { mods ->
        mods.firstOrNull { it.id == state.module } ?: mods.maxBy { earnedIn(it) }
    }

    /** Các nhóm cộng vào tổng tốt nghiệp: nhóm bắt buộc + mô đun đã chọn. */
    val counted: List<ProgramGroup> = PROGRAM.filter { it.kind == GroupKind.CORE || it === module }
    val required: Int = counted.sumOf { it.required }

    /** Tín chỉ tính vào tốt nghiệp: học dư một nhóm cũng chỉ tính tới mức cần của nhóm đó. */
    val towardDegree: Int = counted.sumOf { minOf(earnedIn(it), it.required) }

    /** Môn ở Điểm chính thức không có trong chương trình (tự chọn ngoài, nhập tên khác...). */
    private val extra: List<Course> = PROGRAM.flatMap { it.courses }.map { courseKey(it.name) }.toSet().let { known ->
        bestAttempts(active).filter { courseKey(it.name) !in known }
    }

    /** Tổng tín chỉ đã tích lũy, mỗi môn tính một lần. */
    val earnedCredits: Int = results.values.filter { it.earned }.sumOf { it.course.credits } +
        extra.filter { it.grade!!.letter != "F" }.sumOf { it.credits }

    private val graded = results.values.filter { it.grade != null && it.course.credits > 0 && it.study?.inGpa != false }
    private val pairs = graded.map { it.course.credits to it.grade!!.point } + extra.map { it.credits to it.grade!!.point }
    val cpa: Double? = weightedGpa(pairs)
    val cpaCredits: Int = pairs.sumOf { it.first }

    /** Số môn đã qua, có tín chỉ, nhưng chưa có điểm chữ nên chưa vào CPA. */
    val missingGrades: Int = results.values.count { it.earned && it.grade == null && it.course.credits > 0 }
}

/** Đọc trang "Chương trình đào tạo" của CTTBK (PDF in từ trình duyệt): môn đã qua có "TC ĐT, TC học, Mã HP học". */
object ProgramImport {
    private val ROW = Regex("(?<![\\d,/])(\\d{1,2}) (\\d{1,2}) ([A-Z]{2,4}\\d{4}[A-Z]?)(?![A-Za-z0-9])")

    fun passedCodes(text: String): Set<String> =
        ROW.findAll(text.replace(Regex("\\s+"), " ")).map { it.groupValues[3] }.toSet()

    /** Đánh dấu [codes] là đã qua; điểm và chữ đã điền giữ nguyên. Mã không có trong chương trình thì bỏ qua. */
    fun apply(state: ProgramState, codes: Set<String>): ProgramState {
        val known = PROGRAM.flatMap { it.courses }.map { it.code }.toSet()
        return codes.filter { it in known }.fold(state) { s, code ->
            s.with(code, (s.entries[code] ?: ProgramEntry()).copy(passed = true))
        }
    }
}
