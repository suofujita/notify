package vn.nhacnho

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Cài đặt nhắc lịch học / lịch thi. Số phút < 0 hoặc số ngày = 0 nghĩa là tắt. */
data class SchedulePrefs(
    val classBeforeMins: Set<Int> = setOf(15), // nhắc trước mỗi buổi học (chọn được nhiều mốc: 15, 30, 60 phút...); rỗng = tắt
    val dailyDigest: Boolean = true, // 21:00 tối hôm trước: mai học gì (kể cả buổi đổi / nghỉ)
    val examBeforeMin: Int = 60,    // nhắc trước giờ thi
    val examEvening: Boolean = true, // 20:00 tối hôm trước ngày thi
    val examDaysBefore: Int = 3,    // 20:00, N ngày trước ngày thi
)

/** Một lần nhắc lịch học / lịch thi. [start] = giờ bắt đầu buổi học / giờ thi. */
data class SchedReminder(
    val at: Long,
    val key: String,
    val title: String,
    val text: String,
    val exam: Boolean,
    val start: Long,
) {
    /** Id thông báo: tránh trùng với id các mục nhắc nhở (số nhỏ). */
    val notifyId: Int get() = (key.hashCode() and 0x3FFFFFFF) or 0x40000000
}

/**
 * Nhắc lịch học và lịch thi. Không tạo mục Nhắc nhở cho từng buổi mà tính từ thời khoá biểu + lịch thi:
 * chỉ hẹn MỘT báo thức cho lần nhắc gần nhất; khi kêu thì hiện thông báo rồi hẹn lần tiếp theo.
 * Nhờ vậy đổi thời khoá biểu / lịch thi / cài đặt là lịch nhắc tự đúng theo.
 *
 * Nếu máy tắt (hoặc app bị dừng) đúng lúc tới giờ nhắc thì lần mở app / khởi động máy kế tiếp sẽ nhắc bù,
 * miễn là buổi học / giờ thi chưa bắt đầu.
 */
object ScheduleNotifier {
    private const val REQ = 2_000_001
    private const val DIGEST_MIN = 21 * 60
    private const val EXAM_EVENING_MIN = 20 * 60

    /** Mọi lần nhắc có giờ nhắc trong (from, to]. */
    fun reminders(ctx: Context, from: Long, to: Long): List<SchedReminder> {
        val repo = Repo.get(ctx)
        val p = repo.schedPrefs.value
        val tkb = repo.timetable.value
        val tt = tkb.parsed
        val out = ArrayList<SchedReminder>()
        fun add(r: SchedReminder) { if (r.at > from && r.at <= to) out += r }

        // ---- Buổi học ----
        val sessions = tt.allSessions(tkb.week1).filter { it.startMin >= 0 }
        for (m in p.classBeforeMins) {
            for (s in sessions) {
                val start = dayToMillis(s.day) + s.startMin * 60_000L
                add(
                    SchedReminder(
                        at = start - m * 60_000L,
                        key = "class|${s.key}|${s.startMin}|$m",
                        title = "📚 ${s.course.title} · ${hhmm(s.startMin)}",
                        text = listOfNotNull(
                            when {
                                m == 0 -> tr("Vào học ngay bây giờ", "Class starts now")
                                m >= 60 && m % 60 == 0 -> tr("Còn ${m / 60} tiếng", "In ${m / 60} h")
                                else -> tr("Còn $m phút", "In $m min")
                            },
                            s.room.takeIf { it.isNotEmpty() }?.let { "📍 $it" },
                            s.periods.takeIf { it.isNotEmpty() },
                            tr("Tuần ${s.week}", "Week ${s.week}"),
                            s.changeNote.takeIf { it.isNotEmpty() }?.let { "🔁 $it" },
                        ).joinToString(" · "),
                        exam = false,
                        start = start,
                    ),
                )
            }
        }
        if (p.dailyDigest) {
            // Tối hôm trước: mai học gì (và buổi nào bị nghỉ / chuyển)
            val days = (sessions.map { it.day } + tt.changeDays).toSortedSet()
            for (day in days) {
                val list = tt.sessionsOn(day, tkb.week1)
                val moved = tt.movedAwayOn(day)
                if (list.isEmpty() && moved.isEmpty()) continue
                val eve = dayToMillis(java.time.LocalDate.parse(day).minusDays(1).toString()) + DIGEST_MIN * 60_000L
                val firstStart = list.firstOrNull { it.startMin >= 0 }?.let { dayToMillis(day) + it.startMin * 60_000L }
                    ?: dayToMillis(day)
                add(
                    SchedReminder(
                        at = eve,
                        key = "digest|$day",
                        title = if (list.isEmpty()) tr("📚 Mai (${weekdayDay(day)}) không có buổi học", "📚 No classes tomorrow (${weekdayDay(day)})")
                        else tr("📚 Mai (${weekdayDay(day)}) học ${list.size} buổi", "📚 Tomorrow (${weekdayDay(day)}): ${list.size} classes"),
                        text = (
                            list.map {
                                "${it.timeText} · ${it.course.title}" +
                                    (if (it.room.isNotEmpty()) " · ${it.room}" else "") +
                                    (if (it.changeNote.isNotEmpty()) " (🔁 ${it.changeNote})" else "")
                            } + moved.map { (c, ch) ->
                                "🚫 ${c.title}: " + (ch.toDay?.let { tr("chuyển sang ${dayShort(it)}", "moved to ${dayShort(it)}") } ?: tr("nghỉ", "cancelled"))
                            }
                            ).joinToString("\n"),
                        exam = false,
                        start = firstStart,
                    ),
                )
            }
        }

        // ---- Lịch thi ----
        for (e in repo.exams.value.entries(tt)) {
            val start = e.startMillis
            val where = listOfNotNull(e.timeText, "📍 ${e.rooms}", e.detail.takeIf { it.isNotEmpty() }).joinToString(" · ")
            val dayStart = dayToMillis(e.day)
            if (p.examDaysBefore > 1) {
                add(
                    SchedReminder(
                        at = dayStart - p.examDaysBefore * 86_400_000L + EXAM_EVENING_MIN * 60_000L,
                        key = "examD|${e.key}",
                        title = tr("📝 Còn ${p.examDaysBefore} ngày: thi ${e.name}", "📝 ${p.examDaysBefore} days to exam: ${e.name}"),
                        text = "${weekdayDay(e.day)} · $where",
                        exam = true,
                        start = start,
                    ),
                )
            }
            if (p.examEvening || p.examDaysBefore == 1) {
                add(
                    SchedReminder(
                        at = dayStart - 86_400_000L + EXAM_EVENING_MIN * 60_000L,
                        key = "examE|${e.key}",
                        title = tr("📝 Mai thi ${e.name}", "📝 Exam tomorrow: ${e.name}"),
                        text = "${weekdayDay(e.day)} · $where\n" + tr("Nhớ mang thẻ sinh viên, đi sớm 15 phút.", "Bring your student ID, arrive 15 min early."),
                        exam = true,
                        start = start,
                    ),
                )
            }
            if (p.examBeforeMin >= 0) {
                add(
                    SchedReminder(
                        at = start - p.examBeforeMin * 60_000L,
                        key = "examS|${e.key}",
                        title = tr("📝 Thi ${e.name} lúc ${hhmm(e.startMin)}", "📝 Exam ${e.name} at ${hhmm(e.startMin)}"),
                        text = tr("Còn ${p.examBeforeMin} phút", "In ${p.examBeforeMin} min") + " · $where",
                        exam = true,
                        start = start,
                    ),
                )
            }
        }
        return out.sortedBy { it.at }
    }

    /**
     * Nhắc bù những lần lẽ ra đã nhắc từ lần trước tới giờ (máy tắt / app bị dừng), rồi hẹn lần nhắc kế tiếp.
     * Gọi khi mở app, khởi động máy, đổi giờ, đổi lịch / cài đặt, và mỗi lần báo thức nhắc lịch kêu.
     */
    @Synchronized
    fun reschedule(ctx: Context) {
        val repo = Repo.get(ctx)
        val now = System.currentTimeMillis()
        val last = repo.schedLastFired.takeIf { it in 1..now } ?: now
        // Các lần nhắc tới hạn từ lần trước tới giờ (tối đa 3 ngày trước để không dồn thông báo cũ)
        reminders(ctx, maxOf(last, now - 3 * 86_400_000L), now)
            .filter { now - it.at < 2 * 60_000L || it.start > now } // đúng giờ, hoặc nhắc bù khi chưa bắt đầu
            .groupBy { it.start to it.exam }.values.map { it.last() } // cùng một buổi chỉ hiện lần nhắc gần nhất
            .forEach { Notifications.showSchedule(ctx, it) }
        repo.schedLastFired = now

        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = firePi(ctx)
        am.cancel(pi)
        val next = reminders(ctx, now, now + 400L * 86_400_000L).firstOrNull() ?: return
        AlarmScheduler.setExact(ctx, next.at, pi, asAlarmClock = next.exam)
    }

    private fun firePi(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, REQ, Intent(ctx, ScheduleReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** "T4 06/01" */
    fun weekdayDay(day: String): String {
        val wd = java.time.LocalDate.parse(day).dayOfWeek.value // 1 = thứ 2
        return (if (Lang.isEn) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")[wd - 1] else if (wd == 7) "CN" else "T${wd + 1}") + " " + dayShort(day)
    }
}

/** Báo thức nhắc lịch học / lịch thi kêu → hiện thông báo tới hạn + hẹn lần sau. */
class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ScheduleNotifier.reschedule(context)
    }
}
