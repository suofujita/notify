package vn.nhacnho

import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.ceil

/**
 * Kết quả học tập theo Quy chế đào tạo ĐHBK Hà Nội (QĐ 4600/QĐ-ĐHBK, 2023):
 *  - Điểm học phần = QT × (1 − w) + CK × w, làm tròn 1 chữ số thập phân (w = trọng số cuối kỳ, 0.5–0.8).
 *  - Điểm thành phần < 3 là điểm liệt → học phần bị F.
 *  - Quy đổi chữ / thang 4 theo bảng [GRADES]; GPA, CPA tính trung bình theo tín chỉ, làm tròn 2 chữ số.
 */
data class Grade(val letter: String, val min: Double, val point: Double)

val GRADES = listOf(
    Grade("A+", 9.5, 4.0),
    Grade("A", 8.5, 4.0),
    Grade("B+", 8.0, 3.5),
    Grade("B", 7.0, 3.0),
    Grade("C+", 6.5, 2.5),
    Grade("C", 5.5, 2.0),
    Grade("D+", 5.0, 1.5),
    Grade("D", 4.0, 1.0),
    Grade("F", 0.0, 0.0),
)

fun gradeOf(score: Double): Grade = GRADES.first { score >= it.min }
fun gradeByLetter(letter: String): Grade? = GRADES.firstOrNull { it.letter == letter }

fun round1(x: Double): Double = BigDecimal(x.toString()).setScale(1, RoundingMode.HALF_UP).toDouble()
fun round2(x: Double): Double = BigDecimal(x.toString()).setScale(2, RoundingMode.HALF_UP).toDouble()

/** 7.0 → "7", 7.5 → "7.5" */
fun fmtScore(x: Double): String = if (x == Math.floor(x)) x.toInt().toString() else x.toString()

data class Course(
    val id: Int,
    val term: String,          // "2026.1"
    val name: String,
    val credits: Int = 3,
    val weight: Double = 0.7,  // trọng số cuối kỳ; 1.0 = chỉ có điểm cuối kỳ
    val process: Double? = null,
    val final: Double? = null,
    val target: String = "",   // điểm chữ mục tiêu, "" = chưa đặt
    val targetProcess: Double? = null, // điểm QT mục tiêu
    val targetFinal: Double? = null,   // điểm CK mục tiêu
    val inGpa: Boolean = true, // GDTC, GDQP… không tính GPA
    val hasLab: Boolean = false,   // môn có thí nghiệm
    val labDone: Int = 0,          // bitmask 3 buổi thí nghiệm đã làm (bit 0 = buổi 1)
    val labPassed: Boolean = false, // đã qua thí nghiệm
    val createdAt: Long = System.currentTimeMillis(),
    val deletedAt: Long = 0L,
) {
    val inTrash: Boolean get() = deletedAt > 0
    private val onlyFinal: Boolean get() = weight >= 1.0

    fun labSession(i: Int): Boolean = (labDone and (1 shl i)) != 0
    fun withLabSession(i: Int, done: Boolean): Course =
        copy(labDone = if (done) labDone or (1 shl i) else labDone and (1 shl i).inv())

    /** Có điểm liệt (thành phần < 3). */
    val failedComponent: Boolean
        get() = (!onlyFinal && process != null && process < 3.0) || (final != null && final < 3.0)

    /** Điểm học phần thang 10 (null nếu chưa đủ điểm). */
    val score: Double?
        get() = when {
            final == null -> null
            onlyFinal -> round1(final)
            process == null -> null
            else -> round1(process * (1 - weight) + final * weight)
        }

    /** Điểm thực tế quy đổi chữ (null nếu chưa có). */
    val grade: Grade?
        get() = score?.let { if (failedComponent) GRADES.last() else gradeOf(it) }

    /** Điểm học phần mục tiêu tính từ QT/CK mục tiêu (null nếu chưa nhập đủ). */
    val targetScore: Double?
        get() = when {
            targetFinal == null -> null
            onlyFinal -> round1(targetFinal)
            targetProcess == null -> null
            else -> round1(targetProcess * (1 - weight) + targetFinal * weight)
        }

    /** Điểm chữ mục tiêu: chọn trực tiếp, hoặc quy đổi từ QT/CK mục tiêu. */
    val targetGrade: Grade?
        get() = gradeByLetter(target) ?: targetScore?.let {
            val liet = (!onlyFinal && (targetProcess ?: 10.0) < 3.0) || (targetFinal ?: 10.0) < 3.0
            if (liet) GRADES.last() else gradeOf(it)
        }

    /**
     * Điểm cuối kỳ tối thiểu cần để đạt mục tiêu (bước 0.5, không dưới 3 để khỏi liệt).
     * null nếu chưa có điểm quá trình / chưa đặt mục tiêu. > 10 nghĩa là không thể đạt.
     */
    fun neededFinal(): Double? {
        val t = targetGrade ?: return null
        if (onlyFinal) return maxOf(3.0, t.min)
        val p = process ?: return null
        if (p < 3.0) return Double.POSITIVE_INFINITY // QT đã liệt
        val raw = ((t.min - 0.05) - p * (1 - weight)) / weight // làm tròn 1 chữ số → chỉ cần ≥ min − 0.05
        val step = ceil(raw * 2 - 1e-9) / 2.0
        return maxOf(3.0, step)
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("term", term).put("name", name).put("credits", credits)
        .put("weight", weight).put("target", target).put("inGpa", inGpa)
        .put("hasLab", hasLab).put("labDone", labDone).put("labPassed", labPassed)
        .put("createdAt", createdAt).put("deletedAt", deletedAt)
        .apply {
            process?.let { put("process", it) }
            final?.let { put("final", it) }
            targetProcess?.let { put("tProcess", it) }
            targetFinal?.let { put("tFinal", it) }
        }

    companion object {
        fun fromJson(o: JSONObject) = Course(
            id = o.getInt("id"),
            term = o.optString("term"),
            name = o.optString("name"),
            credits = o.optInt("credits", 3),
            weight = o.optDouble("weight", 0.7),
            process = if (o.has("process")) o.getDouble("process") else null,
            final = if (o.has("final")) o.getDouble("final") else null,
            target = o.optString("target"),
            targetProcess = if (o.has("tProcess")) o.getDouble("tProcess") else null,
            targetFinal = if (o.has("tFinal")) o.getDouble("tFinal") else null,
            inGpa = o.optBoolean("inGpa", true),
            hasLab = o.optBoolean("hasLab", false),
            labDone = o.optInt("labDone", 0),
            labPassed = o.optBoolean("labPassed", false),
            createdAt = o.optLong("createdAt"),
            deletedAt = o.optLong("deletedAt", 0L),
        )
    }
}

const val LAB_SESSIONS = 3

/** Trung bình theo tín chỉ của điểm hệ 4, làm tròn 2 chữ số; null nếu chưa có môn nào có điểm. */
fun weightedGpa(pairs: List<Pair<Int, Double>>): Double? {
    val credits = pairs.sumOf { it.first }
    if (credits == 0) return null
    return round2(pairs.sumOf { it.first * it.second } / credits)
}

/** GPA của một kỳ từ điểm thực tế. */
fun termGpa(courses: List<Course>): Double? =
    weightedGpa(courses.filter { it.inGpa && it.grade != null }.map { it.credits to it.grade!!.point })

/** GPA mục tiêu của kỳ: tính hoàn toàn theo điểm chữ mục tiêu (môn chưa đặt mục tiêu thì bỏ qua). */
fun targetGpa(courses: List<Course>): Double? =
    weightedGpa(courses.filter { it.inGpa && it.targetGrade != null }.map { it.credits to it.targetGrade!!.point })

/** GPA dự kiến: môn đã có điểm dùng điểm thực tế, môn chưa có dùng mục tiêu. */
fun projectedGpa(courses: List<Course>): Double? =
    weightedGpa(
        courses.filter { it.inGpa }.mapNotNull { c ->
            val g = c.grade ?: c.targetGrade
            g?.let { c.credits to it.point }
        },
    )

/** Mỗi môn chỉ tính lần học có điểm cao nhất (học lại / cải thiện). */
private fun bestAttempts(courses: List<Course>): List<Course> =
    courses.filter { it.inGpa && it.grade != null }
        .groupBy { it.name.trim().lowercase() }
        .map { (_, list) -> list.maxBy { it.grade!!.point * 100 + (it.score ?: 0.0) } }

fun cpa(courses: List<Course>): Double? = weightedGpa(bestAttempts(courses).map { it.credits to it.grade!!.point })

fun accumulatedCredits(courses: List<Course>): Int =
    bestAttempts(courses).filter { it.grade!!.letter != "F" }.sumOf { it.credits }

/** Xếp loại học lực theo điểm trung bình thang 4. */
fun academicRank(gpa: Double): String = when {
    gpa >= 3.6 -> tr("Xuất sắc", "Excellent")
    gpa >= 3.2 -> tr("Giỏi", "Very good")
    gpa >= 2.5 -> tr("Khá", "Good")
    gpa >= 2.0 -> tr("Trung bình", "Average")
    gpa >= 1.0 -> tr("Yếu", "Weak")
    else -> tr("Kém", "Poor")
}
