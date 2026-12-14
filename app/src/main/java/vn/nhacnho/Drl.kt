package vn.nhacnho

import org.json.JSONArray
import org.json.JSONObject

/**
 * Điểm rèn luyện (ĐRL) theo khung chấm của ĐH Bách khoa Hà Nội (iCTSV).
 * Cây tiêu chí: Phần → Nhóm → Mục. Điểm của nhóm/phần = tổng điểm con, nhưng không vượt "Tối đa".
 */
class DrlNode(val code: String, val title: String, val max: Int, val children: List<DrlNode> = emptyList()) {
    val isLeaf: Boolean get() = children.isEmpty()

    fun score(scores: Map<String, Int>): Int =
        if (isLeaf) (scores[code] ?: 0).coerceIn(0, max)
        else children.sumOf { it.score(scores) }.coerceAtMost(max)

    /** Mọi mục lá bên dưới. */
    fun leaves(): List<DrlNode> = if (isLeaf) listOf(this) else children.flatMap { it.leaves() }
}

private fun n(code: String, title: String, max: Int, vararg ch: DrlNode) = DrlNode(code, title, max, ch.toList())

val DRL_TEMPLATE: List<DrlNode> = listOf(
    n("1", "Chấp hành pháp luật và nội quy, quy chế của nhà trường", 25,
        n("1.1", "Chấp hành các quy định của pháp luật đối với công dân", 15,
            n("1.1.1", "Hiểu biết và chấp hành pháp luật của Nhà nước, quy định của nhà trường và nơi cư trú", 6),
            n("1.1.2", "Tham gia Sinh hoạt công dân do nhà trường tổ chức", 6),
            n("1.1.3", "Khai báo thông tin liên lạc và nơi cư trú theo yêu cầu của Đại học", 4),
        ),
        n("1.2", "Chấp hành nội quy, quy chế và các quy định của Đại học", 15,
            n("1.2.1", "Tham gia Họp lớp thường kỳ do Trường/Khoa tổ chức", 6),
            n("1.2.2", "Nắm vững quy định và quy chế của nhà trường", 6),
            n("1.2.3", "Hoàn thành mục tiêu cam kết học tập và rèn luyện (GPA và ĐRL cuối kỳ đạt từ mức đăng ký đầu kỳ trở lên)", 6),
        ),
    ),
    n("2", "Trách nhiệm, tinh thần và thái độ trong học tập", 20,
        n("2.1", "Trách nhiệm và thái độ tham gia các hoạt động học tập", 15,
            n("2.1.1", "Có kế hoạch học tập và rèn luyện phù hợp được thầy cô ghi nhận", 3),
            n("2.1.2", "Tham gia hoạt động, sự kiện liên quan đến NCKH, học thuật, chuyên môn", 3),
            n("2.1.3", "Tham gia các buổi tư vấn xây dựng kế hoạch, động lực học tập phù hợp", 3),
            n("2.1.4", "Tham gia hoạt động hướng nghiệp, tìm kiếm thông tin việc làm", 3),
            n("2.1.5", "Tham gia khóa đào tạo kỹ năng nghề nghiệp, kỹ năng bổ trợ chuyên môn", 6),
            n("2.1.6", "Chủ động xây dựng, hoàn thiện và cập nhật Portfolio cá nhân theo từng học kỳ", 3),
        ),
        n("2.2", "Trách nhiệm và tinh thần tham gia các kỳ thi, cuộc thi", 12,
            n("2.2.1", "Tham gia công bố khoa học tại Hội nghị hoặc tạp chí khoa học chuyên ngành", 6),
            n("2.2.2", "Tham gia các cuộc thi Olympic cấp Đại học, cấp quốc gia, quốc tế", 6),
            n("2.2.3", "Thành viên CLB học thuật, Lab nghiên cứu, nhóm nghiên cứu, nhóm khởi nghiệp", 6),
        ),
        n("2.3", "Tinh thần vượt khó, phấn đấu vươn lên trong học tập", 8,
            n("2.3.1", "Có nỗ lực trong học tập (GPA kỳ này cao hơn kỳ trước, giảm mức cảnh báo, hoặc duy trì GPA trên 3.2)", 6),
            n("2.3.2", "Tham gia các hoạt động tăng cường kỹ năng sử dụng ngoại ngữ được nhà trường ghi nhận", 6),
            n("2.3.3", "Có chứng chỉ ngoại ngữ quốc tế hoặc tương đương TOEIC 600 trở lên (còn hạn)", 6),
            n("2.3.4", "Được doanh nghiệp tuyển thực tập sinh, thời gian thực tập hơn 30 ngày", 6),
        ),
    ),
    n("3", "Tham gia hoạt động chính trị - xã hội, văn hoá, văn nghệ, thể thao, phòng chống tội phạm, tệ nạn xã hội", 20,
        n("3.1", "Trách nhiệm và hiệu quả tham gia các hoạt động chính trị, xã hội, văn hóa, văn nghệ, thể thao", 15,
            n("3.1.1", "Tham gia sự kiện chính trị - xã hội (Đại hội, Hội nghị, cuộc họp của Đảng, Đoàn - Hội từ cấp Chi trở lên…)", 3),
            n("3.1.2", "Tham gia cổ vũ các hoạt động phong trào văn hóa, thể thao", 3),
            n("3.1.3", "Tham gia các hoạt động thể dục nâng cao sức khỏe do đơn vị hợp pháp tổ chức", 4),
            n("3.1.4", "Tham gia các cuộc thi văn hóa, văn nghệ (hát, múa, nhảy, nhạc cụ, hội họa…)", 6),
            n("3.1.5", "Tham gia các giải thể thao (chạy, bóng đá, cờ vua, bóng chuyền…)", 6),
            n("3.1.6", "Tham gia các khóa đào tạo kỹ năng mềm do đơn vị được Nhà trường công nhận tổ chức", 6),
            n("3.1.7", "Thành viên CLB/Tổ/Đội/Nhóm SV về văn nghệ, thể thao, tình nguyện, sở thích", 6),
        ),
        n("3.2", "Tham gia các hoạt động công ích, tình nguyện, công tác xã hội", 12,
            n("3.2.1", "Tham gia hoạt động khảo sát thông tin do Đại học thực hiện", 3),
            n("3.2.2", "Tham gia hoạt động tình nguyện (hỗ trợ địa phương, ATGT cổng trường, hỗ trợ sự kiện của ĐH/Trường/Khoa)", 3),
            n("3.2.3", "Tham gia phong trào \"Cốc trà đá vì cộng đồng\", \"Tuổi trẻ Bách khoa Nhân ái\"", 3),
            n("3.2.4", "Tham gia hiến máu nhân đạo", 6),
            n("3.2.5", "Tham gia hoạt động phổ biến, tìm hiểu bản sắc văn hóa dân tộc, địa phương, trường học", 3),
            n("3.2.6", "Tham gia đội hình/chiến dịch tình nguyện (Mùa hè xanh, Tình nguyện mùa đông, Tiếp sức mùa thi…)", 6),
        ),
        n("3.3", "Tham gia tuyên truyền, phòng chống tội phạm và tệ nạn xã hội", 6,
            n("3.3.1", "Tham gia bảo vệ cảnh quan, môi trường, nếp sống văn minh nơi công cộng", 4),
            n("3.3.2", "Tham gia các hoạt động đảm bảo an ninh, trật tự và an toàn trường học", 4),
            n("3.3.3", "Tham gia diễn đàn sinh viên, tọa đàm xây dựng quy định, quy chế và pháp luật", 4),
        ),
    ),
    n("4", "Ý thức công dân trong quan hệ cộng đồng", 15,
        n("4.1", "Tham gia tuyên truyền các chủ trương của Đảng, chính sách, pháp luật của Nhà nước trong cộng đồng", 12,
            n("4.1.1", "Có hành động tích cực trên không gian mạng, phù hợp với chủ trương của Đại học và chính sách của Nhà nước", 3),
            n("4.1.2", "Tham gia tuyên truyền đường lối, pháp luật, quy chế… được cấp có thẩm quyền xác nhận", 3),
            n("4.1.3", "Tham gia các hoạt động phổ biến chủ trương của Đảng, chính sách, pháp luật của Nhà nước", 4),
            n("4.1.4", "Tham gia các cuộc thi tìm hiểu lịch sử, văn hóa, truyền thống dân tộc", 4),
            n("4.1.5", "Góp phần xây dựng tốt hình ảnh sinh viên Bách khoa, được Đại học ghi nhận", 4),
        ),
        n("4.2", "Tham gia các hoạt động xã hội được ghi nhận, biểu dương khen thưởng", 12,
            n("4.2.1", "Được giấy khen, bằng khen của Đoàn, Hội, Đại học hoặc chính quyền địa phương", 6),
            n("4.2.2", "Đạt loại Khá trở lên khi học \"Lớp bồi dưỡng nhận thức về Đảng\"", 6),
            n("4.2.3", "Được kết nạp Đảng hoặc chuyển Đảng chính thức", 6),
            n("4.2.4", "Được nơi thực tập đánh giá hoàn thành tốt nhiệm vụ trở lên", 6),
        ),
    ),
    n("5", "Công tác cán bộ lớp, đoàn thể hoặc thành tích xuất sắc được khen thưởng", 20,
        n("5.1", "Tham gia công tác cán bộ tại Lớp, Đoàn - Hội, Tổ/Đội/CLB", 6,
            n("5.1.1", "Cán bộ hoàn thành xuất sắc nhiệm vụ trong kỳ", 6),
            n("5.1.2", "Cán bộ hoàn thành tốt nhiệm vụ trong kỳ", 4),
            n("5.1.3", "Cán bộ hoàn thành nhiệm vụ trong kỳ", 3),
        ),
        n("5.2", "Hỗ trợ và tham gia tích cực vào các hoạt động chung của Đại học/Trường/Khoa/Lớp", 10,
            n("5.2.1", "Thành viên tích cực Tổ/Đội/CLB, nhóm NCKH hỗ trợ triển khai hoạt động", 6),
            n("5.2.2", "Hỗ trợ triển khai hoạt động và hoàn thành tốt nhiệm vụ được giao", 4),
            n("5.2.3", "Hỗ trợ triển khai hoạt động và hoàn thành nhiệm vụ được giao", 3),
        ),
        n("5.3", "Thành tích NCKH, cuộc thi KHKT, khởi nghiệp… được khen thưởng", 15,
            n("5.3.1", "Đạt giải cuộc thi chính thức cấp Quốc gia, Quốc tế", 15),
            n("5.3.2", "Đạt giải cuộc thi chính thức cấp Thành phố", 12),
            n("5.3.3", "Đạt giải cuộc thi chính thức cấp Đại học", 10),
            n("5.3.4", "Được bằng khen, huy chương tương đương cấp Bộ trở lên", 10),
            n("5.3.5", "Thành tích NCKH SV, cuộc thi KHKT, sáng kiến, khởi nghiệp do ĐH/Trường/Khoa tổ chức", 8),
            n("5.3.6", "Đạt danh hiệu \"Sinh viên 5 tốt\" từ cấp Đại học trở lên", 8),
            n("5.3.7", "Kết quả kỳ trước mức Xuất sắc (GPA ≥ 3.6, RL ≥ 90)", 6),
            n("5.3.8", "Kết quả kỳ trước mức Giỏi (GPA ≥ 3.2, RL ≥ 80)", 4),
        ),
    ),
)

/** Một tiêu chí (mục lá) cố định của khung chấm. */
data class DrlItem(val code: String, val group: String, val title: String, val max: Int) {
    fun toJson(): JSONObject = JSONObject().put("code", code).put("group", group).put("title", title).put("max", max)

    companion object {
        fun fromJson(o: JSONObject) = DrlItem(o.getString("code"), o.getString("group"), o.optString("title"), o.optInt("max"))
    }
}

/** Bộ tiêu chí mặc định lấy từ khung iCTSV. */
val DRL_DEFAULT_ITEMS: List<DrlItem> = DRL_TEMPLATE.flatMap { s ->
    s.children.flatMap { g -> g.children.map { DrlItem(it.code, g.code, it.title, it.max) } }
}

/** Xếp loại rèn luyện theo thang 100. */
fun drlRank(total: Int): String = when {
    total >= 90 -> tr("Xuất sắc", "Excellent")
    total >= 80 -> tr("Tốt", "Very good")
    total >= 65 -> tr("Khá", "Good")
    total >= 50 -> tr("Trung bình", "Average")
    total >= 35 -> tr("Yếu", "Weak")
    else -> tr("Kém", "Poor")
}

/** Minh chứng cho một mục: mô tả + ảnh + file. */
data class DrlProof(val text: String = "", val images: List<String> = emptyList(), val docs: List<Doc> = emptyList()) {
    val isEmpty: Boolean get() = text.isBlank() && images.isEmpty() && docs.isEmpty()

    fun toJson(): JSONObject = JSONObject()
        .put("text", text)
        .put("images", JSONArray(images))
        .put("docs", JSONArray().apply { docs.forEach { put(it.toJson()) } })

    companion object {
        fun fromJson(o: JSONObject): DrlProof {
            val img = o.optJSONArray("images") ?: JSONArray()
            val doc = o.optJSONArray("docs") ?: JSONArray()
            return DrlProof(
                o.optString("text"),
                (0 until img.length()).map { img.getString(it) },
                (0 until doc.length()).map { Doc.fromJson(doc.getJSONObject(it)) },
            )
        }
    }
}

/** Một học kỳ ĐRL. */
data class DrlTerm(
    val id: Int,
    val name: String, // vd "2026.1"
    val scores: Map<String, Int> = emptyMap(),
    val proofs: Map<String, DrlProof> = emptyMap(),
    val target: Int = 80,
    val createdAt: Long = System.currentTimeMillis(),
    val deletedAt: Long = 0L,
    val items: List<DrlItem>? = null, // giữ để đọc dữ liệu cũ; tiêu chí luôn là bộ cố định
) {
    val inTrash: Boolean get() = deletedAt > 0

    /** Tiêu chí chấm cố định theo khung iCTSV – không thêm/xoá/sửa được. */
    val criteria: List<DrlItem> get() = DRL_DEFAULT_ITEMS

    fun itemsIn(groupCode: String) = criteria.filter { it.group == groupCode }
    fun itemScore(it: DrlItem) = (scores[it.code] ?: 0).coerceIn(0, it.max)
    fun groupScore(g: DrlNode) = itemsIn(g.code).sumOf { itemScore(it) }.coerceAtMost(g.max)
    fun sectionScore(s: DrlNode) = s.children.sumOf { groupScore(it) }.coerceAtMost(s.max)
    val total: Int get() = DRL_TEMPLATE.sumOf { sectionScore(it) }.coerceAtMost(100)
    val allPaths: Set<String>
        get() = proofs.values.flatMap { p -> p.images + p.docs.map { it.path } }.toSet()

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("target", target)
        .put("createdAt", createdAt).put("deletedAt", deletedAt)
        .put("scores", JSONObject().apply { scores.forEach { (k, v) -> put(k, v) } })
        .put("proofs", JSONObject().apply { proofs.forEach { (k, v) -> put(k, v.toJson()) } })
        .apply { items?.let { l -> put("items", JSONArray().apply { l.forEach { put(it.toJson()) } }) } }

    companion object {
        fun fromJson(o: JSONObject): DrlTerm {
            val s = o.optJSONObject("scores") ?: JSONObject()
            val p = o.optJSONObject("proofs") ?: JSONObject()
            val its = o.optJSONArray("items")
            return DrlTerm(
                items = its?.let { a -> (0 until a.length()).map { DrlItem.fromJson(a.getJSONObject(it)) } },
                id = o.getInt("id"),
                name = o.optString("name"),
                scores = s.keys().asSequence().associateWith { s.getInt(it) },
                proofs = p.keys().asSequence().associateWith { DrlProof.fromJson(p.getJSONObject(it)) },
                target = o.optInt("target", 80),
                createdAt = o.optLong("createdAt"),
                deletedAt = o.optLong("deletedAt", 0L),
            )
        }

        /** Kỳ 2026.1 điền sẵn theo bảng điểm iCTSV (48 điểm). */
        fun seed2026_1(id: Int) = DrlTerm(
            id = id,
            name = "2026.1",
            scores = mapOf(
                "1.1.1" to 6, "1.1.3" to 4, "1.2.1" to 6, "1.2.2" to 6,
                "2.1.1" to 3, "2.1.3" to 3, "2.1.6" to 3,
                "3.1.1" to 3,
                "4.1.1" to 3, "4.1.2" to 3, "4.1.5" to 4,
                "5.3.8" to 4,
            ),
            proofs = mapOf(
                "1.1.1" to "Cuộc thi tìm hiểu pháp luật kỳ 2026.1",
                "1.1.3" to "Khai báo nơi tạm trú/thường trú và giới thiệu thông tin nhà trọ kỳ 2026.1",
                "1.2.1" to "2026.1 Họp lớp dành cho sinh viên Trường Điện - Điện tử",
                "1.2.2" to "Kiểm tra quy chế K71 và kỳ 2026.1",
                "2.1.1" to "Xây dựng kế hoạch học tập phù hợp kỳ 2026.1",
                "2.1.3" to "2026.1 Hoạt động thảo luận xây dựng động lực học tập",
                "2.1.6" to "[2026.1] Chủ động xây dựng Lộ trình học tập và Portfolio cá nhân",
                "3.1.1" to "2026.1 Tham dự Đại hội thành lập Chi đoàn - Chi hội K71 & Đại hội Chi đoàn - Chi hội các khóa nhiệm kỳ 2026-2027 Trường Điện - Điện tử",
                "4.1.1" to "Tham gia khảo sát phục vụ Tọa đàm Phương pháp Học tập 2026",
                "4.1.2" to "Hoàn thành 2 cuộc thi: Kiểm tra, đánh giá kết quả học tập Nghị quyết Đại hội XIV của Đảng và Nghị quyết Đại hội Đoàn toàn quốc lần thứ XIII",
                "4.1.5" to "Ngày hội hướng nghiệp Career Day 2026",
                "5.3.8" to "Sinh viên đạt kết quả học tập Giỏi, rèn luyện Tốt trở lên trong học kỳ 2025.2",
            ).mapValues { DrlProof(it.value) },
        )
    }
}

/**
 * Sự kiện / hoạt động sắp tham gia để lấy điểm rèn luyện.
 * Có nhắc nhở (tạo kèm một mục Sự kiện, [itemId]); tích "đã tham gia" → cộng [points] vào tiêu chí [criterion].
 * [endMillis] (> 0) là thời gian kết thúc: quá giờ này không gửi được minh chứng nữa, nên app nhắc trước
 * [proofRemindBeforeMin] phút (mục nhắc riêng [deadlineItemId]) cho tới khi tích "đã nộp minh chứng".
 */
data class DrlEvent(
    val id: Int,
    val termId: Int,
    val title: String,
    val criterion: String, // mã tiêu chí, vd "3.1.1"
    val points: Int,
    val timeMillis: Long,
    val location: String = "",
    val note: String = "",
    val remindBeforeMin: Int = 60,
    val attended: Boolean = false,
    val itemId: Int = 0, // mục Sự kiện dùng để nhắc
    val endMillis: Long = 0L, // 0 = chưa đặt thời gian kết thúc
    val proofRemindBeforeMin: Int = 1440,
    val proofSubmitted: Boolean = false,
    val deadlineItemId: Int = 0, // mục nhắc hạn nộp minh chứng
    val createdAt: Long = System.currentTimeMillis(),
    val deletedAt: Long = 0L,
) {
    val inTrash: Boolean get() = deletedAt > 0
    val hasEnd: Boolean get() = endMillis > 0

    /** Còn phải nhắc nộp minh chứng: có giờ kết thúc, chưa nộp, chưa quá hạn. */
    fun needsProof(now: Long): Boolean = hasEnd && !proofSubmitted && endMillis > now

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("termId", termId).put("title", title).put("criterion", criterion)
        .put("points", points).put("time", timeMillis).put("location", location).put("note", note)
        .put("before", remindBeforeMin).put("attended", attended).put("itemId", itemId)
        .put("end", endMillis).put("proofBefore", proofRemindBeforeMin)
        .put("proofDone", proofSubmitted).put("deadlineItemId", deadlineItemId)
        .put("createdAt", createdAt).put("deletedAt", deletedAt)

    companion object {
        fun fromJson(o: JSONObject) = DrlEvent(
            id = o.getInt("id"),
            termId = o.optInt("termId"),
            title = o.optString("title"),
            criterion = o.optString("criterion"),
            points = o.optInt("points"),
            timeMillis = o.optLong("time"),
            location = o.optString("location"),
            note = o.optString("note"),
            remindBeforeMin = o.optInt("before", 60),
            attended = o.optBoolean("attended"),
            itemId = o.optInt("itemId"),
            endMillis = o.optLong("end", 0L),
            proofRemindBeforeMin = o.optInt("proofBefore", 1440),
            proofSubmitted = o.optBoolean("proofDone"),
            deadlineItemId = o.optInt("deadlineItemId"),
            createdAt = o.optLong("createdAt"),
            deletedAt = o.optLong("deletedAt", 0L),
        )
    }
}

/** Tiền tố tiêu đề của mục nhắc hạn nộp minh chứng. */
const val DRL_DEADLINE_PREFIX = "⏳ Nộp minh chứng: "

fun drlItemByCode(code: String): DrlItem? = DRL_DEFAULT_ITEMS.firstOrNull { it.code == code }
