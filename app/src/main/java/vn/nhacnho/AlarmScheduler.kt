package vn.nhacnho

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object AlarmScheduler {
    private const val SNOOZE_OFFSET = 1_000_000

    /** Thời điểm sẽ kêu/nhắc tiếp theo, hoặc null nếu đã qua. */
    fun nextTrigger(item: Item, now: Long = System.currentTimeMillis()): Long? = when (item.type) {
        ItemType.REMINDER -> item.timeMillis.takeIf { it > now }
        ItemType.EVENT -> (item.timeMillis - item.remindBeforeMin * 60_000L).takeIf { it > now }
        ItemType.ALARM -> nextAlarmTime(item.hour, item.minute, item.repeatDays, now)
    }

    fun nextAlarmTime(hour: Int, minute: Int, days: Set<Int>, now: Long): Long {
        val c = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        repeat(8) {
            if (c.timeInMillis > now && (days.isEmpty() || c.get(Calendar.DAY_OF_WEEK) in days)) {
                return c.timeInMillis
            }
            c.add(Calendar.DAY_OF_YEAR, 1)
        }
        return c.timeInMillis
    }

    /**
     * Hẹn (lại) giờ cho một mục. Mục tắt hoặc đã qua thì chỉ huỷ.
     * [catchUp]: vừa lưu sự kiện mà giờ "báo trước" đã qua nhưng sự kiện chưa diễn ra
     * (vd thêm sự kiện 10 phút nữa, báo trước 30 phút) → nhắc ngay, thay vì im lặng.
     */
    fun schedule(ctx: Context, item: Item, catchUp: Boolean = false) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(firePi(ctx, item.id, snooze = false))
        if (!item.enabled || item.inTrash) return
        val now = System.currentTimeMillis()
        val at = nextTrigger(item, now)
            ?: if (catchUp && item.type == ItemType.EVENT && item.timeMillis > now) now + 3_000L else return
        setAt(ctx, item.id, at, snooze = false, asAlarmClock = item.type == ItemType.ALARM)
    }

    fun snooze(ctx: Context, id: Int, minutes: Int = SNOOZE_MINUTES) {
        val at = System.currentTimeMillis() + minutes * 60_000L
        setAt(ctx, id, at, snooze = true, asAlarmClock = true)
    }

    fun cancel(ctx: Context, id: Int) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(firePi(ctx, id, snooze = false))
        am.cancel(firePi(ctx, id, snooze = true))
    }

    fun canExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun setAt(ctx: Context, id: Int, at: Long, snooze: Boolean, asAlarmClock: Boolean) =
        setExact(ctx, at, firePi(ctx, id, snooze), asAlarmClock)

    /**
     * Hẹn [pi] kêu đúng lúc [at], kể cả khi máy đang ngủ (Doze).
     * [asAlarmClock]: dùng setAlarmClock – chắc chắn nhất, nhưng hiện biểu tượng đồng hồ trên thanh trạng thái.
     */
    fun setExact(ctx: Context, at: Long, pi: PendingIntent, asAlarmClock: Boolean) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        try {
            if (!canExact(ctx)) {
                // Chưa có quyền hẹn giờ chính xác: vẫn hẹn, có thể lệch vài phút
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else if (asAlarmClock) {
                val show = PendingIntent.getActivity(
                    ctx, 0, Intent(ctx, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE,
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun firePi(ctx: Context, id: Int, snooze: Boolean): PendingIntent {
        val intent = Intent(ctx, AlarmReceiver::class.java)
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_SNOOZE, snooze)
        return PendingIntent.getBroadcast(
            ctx,
            if (snooze) id + SNOOZE_OFFSET else id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

/** Gom thao tác lưu / thùng rác / khôi phục + hẹn giờ vào một chỗ. */
object ItemManager {
    fun save(ctx: Context, item: Item): Item {
        val repo = Repo.get(ctx)
        val old = repo.find(item.id)
        val toSave = if (item.id == 0) item.copy(id = repo.newId()) else item
        repo.upsert(toSave)
        // Chỉ nhắc bù khi vừa tạo / đổi giờ / bật lại – sửa tên thì không nhắc lại
        val timingChanged = old == null || !old.enabled || old.timeMillis != toSave.timeMillis ||
            old.remindBeforeMin != toSave.remindBeforeMin
        AlarmScheduler.schedule(ctx, toSave, catchUp = timingChanged)
        return toSave
    }

    /** Chuyển vào thùng rác: huỷ hẹn giờ, giữ nguyên file để còn khôi phục. */
    fun trash(ctx: Context, item: Item) {
        AlarmScheduler.cancel(ctx, item.id)
        Notifications.cancel(ctx, item.id)
        Repo.get(ctx).upsert(item.copy(deletedAt = System.currentTimeMillis()))
    }

    fun restore(ctx: Context, item: Item) {
        val restored = item.copy(deletedAt = 0L)
        Repo.get(ctx).upsert(restored)
        AlarmScheduler.schedule(ctx, restored)
    }

    fun deleteForever(ctx: Context, item: Item) {
        AlarmScheduler.cancel(ctx, item.id)
        Notifications.cancel(ctx, item.id)
        Repo.get(ctx).delete(item.id)
        Media.delete(item.allPaths)
    }

    // ---- Bản ghi âm ----
    fun trash(ctx: Context, rec: Recording) =
        Repo.get(ctx).upsertRecording(rec.copy(deletedAt = System.currentTimeMillis()))

    fun restore(ctx: Context, rec: Recording) =
        Repo.get(ctx).upsertRecording(rec.copy(deletedAt = 0L))

    fun deleteForever(ctx: Context, rec: Recording) {
        Repo.get(ctx).deleteRecording(rec.id)
        Media.delete(listOf(rec.path))
    }

    // ---- Việc cần làm ----
    fun trash(ctx: Context, t: Task) =
        Repo.get(ctx).upsertTask(t.copy(deletedAt = System.currentTimeMillis()))

    fun restore(ctx: Context, t: Task) = Repo.get(ctx).upsertTask(t.copy(deletedAt = 0L))

    fun deleteForever(ctx: Context, t: Task) = Repo.get(ctx).deleteTask(t.id)

    // ---- Ghi chú ngày ----
    fun trash(ctx: Context, n: Note) =
        Repo.get(ctx).upsertNote(n.copy(deletedAt = System.currentTimeMillis()))

    fun restore(ctx: Context, n: Note) = Repo.get(ctx).upsertNote(n.copy(deletedAt = 0L))

    fun deleteForever(ctx: Context, n: Note) {
        Repo.get(ctx).deleteNote(n.id)
        Media.delete(n.allPaths)
    }

    // ---- Chi tiêu ----
    fun trash(ctx: Context, e: Expense) =
        Repo.get(ctx).upsertExpense(e.copy(deletedAt = System.currentTimeMillis()))

    fun restore(ctx: Context, e: Expense) = Repo.get(ctx).upsertExpense(e.copy(deletedAt = 0L))

    fun deleteForever(ctx: Context, e: Expense) = Repo.get(ctx).deleteExpense(e.id)

    // ---- Điểm rèn luyện ----
    fun trash(ctx: Context, t: DrlTerm) =
        Repo.get(ctx).upsertDrl(t.copy(deletedAt = System.currentTimeMillis()))

    fun restore(ctx: Context, t: DrlTerm) = Repo.get(ctx).upsertDrl(t.copy(deletedAt = 0L))

    fun deleteForever(ctx: Context, t: DrlTerm) {
        Repo.get(ctx).deleteDrl(t.id)
        Media.delete(t.allPaths)
    }

    // ---- Môn học ----
    fun trash(ctx: Context, c: Course) =
        Repo.get(ctx).upsertCourse(c.copy(deletedAt = System.currentTimeMillis()))

    fun restore(ctx: Context, c: Course) = Repo.get(ctx).upsertCourse(c.copy(deletedAt = 0L))

    fun deleteForever(ctx: Context, c: Course) = Repo.get(ctx).deleteCourse(c.id)

    // ---- Sự kiện ĐRL (kèm mục Sự kiện để nhắc) ----
    /** Lưu sự kiện ĐRL và tạo / cập nhật mục nhắc nhở đi kèm (nhắc giờ bắt đầu + nhắc hạn nộp minh chứng). */
    fun saveDrlEvent(ctx: Context, e: DrlEvent): DrlEvent {
        val repo = Repo.get(ctx)
        val crit = drlItemByCode(e.criterion)
        val linked = repo.find(e.itemId)?.takeIf { !it.inTrash }
        val item = (linked ?: Item(0, ItemType.EVENT, "")).copy(
            title = "🏅 ${e.title}",
            timeMillis = e.timeMillis,
            location = e.location,
            note = buildString {
                append(tr("ĐRL +${e.points}đ", "Conduct +${e.points} pts"))
                crit?.let { append(tr(" · mục ${it.code}", " · item ${it.code}")) }
                if (e.hasEnd) append(tr("\nKết thúc: ${fmtDeadline(e.endMillis)} – nhớ nộp minh chứng trước giờ này", "\nEnds: ${fmtDeadline(e.endMillis)} – submit your proof before then"))
                if (e.note.isNotBlank()) append("\n${e.note}")
            },
            remindBeforeMin = e.remindBeforeMin,
            enabled = true,
        )
        val savedItem = if (e.attended) {
            // đã tham gia thì không cần nhắc nữa
            linked?.let { AlarmScheduler.cancel(ctx, it.id) }
            linked ?: item
        } else save(ctx, item)
        val withId = e.copy(id = if (e.id == 0) repo.newId() else e.id, itemId = savedItem.id)
        val saved = withId.copy(deadlineItemId = syncDeadline(ctx, withId))
        repo.upsertDrlEvent(saved)
        return saved
    }

    /**
     * Tạo / cập nhật / tắt mục nhắc "sắp hết hạn nộp minh chứng" của sự kiện. Trả về id mục (0 nếu không có).
     * Nếu giờ nhắc đã qua nhưng chưa hết hạn (vd thêm sự kiện sát giờ) thì nhắc ngay sau ~1 phút.
     */
    private fun syncDeadline(ctx: Context, e: DrlEvent): Int {
        val repo = Repo.get(ctx)
        val linked = repo.find(e.deadlineItemId)?.takeIf { !it.inTrash }
        if (!e.hasEnd) {
            linked?.let { trash(ctx, it) }
            return 0
        }
        val now = System.currentTimeMillis()
        val leftMin = ((e.endMillis - now) / 60_000L).toInt()
        val before = if (leftMin in 2..e.proofRemindBeforeMin) leftMin - 1 else e.proofRemindBeforeMin
        val item = (linked ?: Item(0, ItemType.EVENT, "")).copy(
            title = "$DRL_DEADLINE_PREFIX${e.title}",
            timeMillis = e.endMillis,
            note = tr(
                "Sự kiện ĐRL sắp kết thúc (${fmtDeadline(e.endMillis)}). Quá giờ này sẽ không gửi được minh chứng – " +
                    "bổ sung minh chứng ngay!",
                "Conduct event ends soon (${fmtDeadline(e.endMillis)}). After that you can't submit proof – add it now!",
            ),
            remindBeforeMin = before,
            enabled = e.needsProof(now),
        )
        return save(ctx, item).id
    }

    private fun fmtDeadline(ms: Long): String =
        java.text.SimpleDateFormat("HH:mm dd/MM/yyyy", java.util.Locale.getDefault()).format(java.util.Date(ms))

    /** Tích / bỏ tích "đã nộp minh chứng" → tắt / bật lại nhắc hạn nộp. */
    fun setProofSubmitted(ctx: Context, e: DrlEvent, done: Boolean) {
        if (e.proofSubmitted == done) return
        val updated = e.copy(proofSubmitted = done)
        Repo.get(ctx).upsertDrlEvent(updated.copy(deadlineItemId = syncDeadline(ctx, updated)))
        if (done) Notifications.cancel(ctx, e.deadlineItemId)
    }

    /** Đánh dấu đã tham gia / bỏ đánh dấu → cộng / trừ điểm vào tiêu chí của kỳ. */
    fun setAttended(ctx: Context, e: DrlEvent, attended: Boolean) {
        if (e.attended == attended) return
        val repo = Repo.get(ctx)
        val term = repo.drlTerms.value.firstOrNull { it.id == e.termId }
        val crit = drlItemByCode(e.criterion)
        if (term != null && crit != null) {
            val cur = term.scores[crit.code] ?: 0
            val next = (if (attended) cur + e.points else cur - e.points).coerceIn(0, crit.max)
            val scores = term.scores.toMutableMap().apply { if (next > 0) put(crit.code, next) else remove(crit.code) }
            val old = term.proofs[crit.code] ?: DrlProof()
            val lines = old.text.lines().filter { it.isNotBlank() }
            val newText = (if (attended) lines + e.title else lines - e.title).joinToString("\n")
            val proof = old.copy(text = newText)
            val proofs = term.proofs.toMutableMap().apply { if (proof.isEmpty) remove(crit.code) else put(crit.code, proof) }
            repo.upsertDrl(term.copy(scores = scores, proofs = proofs))
        }
        repo.upsertDrlEvent(e.copy(attended = attended))
        repo.find(e.itemId)?.let { if (attended) AlarmScheduler.cancel(ctx, it.id) else AlarmScheduler.schedule(ctx, it) }
    }

    fun trash(ctx: Context, e: DrlEvent) {
        Repo.get(ctx).find(e.itemId)?.takeIf { !it.inTrash }?.let { trash(ctx, it) }
        Repo.get(ctx).find(e.deadlineItemId)?.takeIf { !it.inTrash }?.let { trash(ctx, it) }
        Repo.get(ctx).upsertDrlEvent(e.copy(deletedAt = System.currentTimeMillis()))
    }

    fun restore(ctx: Context, e: DrlEvent) {
        Repo.get(ctx).find(e.itemId)?.takeIf { it.inTrash }?.let { restore(ctx, it) }
        Repo.get(ctx).find(e.deadlineItemId)?.takeIf { it.inTrash }?.let { restore(ctx, it) }
        Repo.get(ctx).upsertDrlEvent(e.copy(deletedAt = 0L))
    }

    fun deleteForever(ctx: Context, e: DrlEvent) {
        Repo.get(ctx).find(e.itemId)?.takeIf { it.inTrash }?.let { deleteForever(ctx, it) }
        Repo.get(ctx).find(e.deadlineItemId)?.takeIf { it.inTrash }?.let { deleteForever(ctx, it) }
        Repo.get(ctx).deleteDrlEvent(e.id)
    }

    /** Xoá hẳn những gì đã nằm trong thùng rác quá [TRASH_DAYS] ngày. */
    fun purgeOldTrash(ctx: Context) {
        val limit = System.currentTimeMillis() - TRASH_DAYS * 24L * 3600_000L
        val repo = Repo.get(ctx)
        repo.items.value.filter { it.inTrash && it.deletedAt < limit }.forEach { deleteForever(ctx, it) }
        repo.recordings.value.filter { it.inTrash && it.deletedAt < limit }.forEach { deleteForever(ctx, it) }
        repo.tasks.value.filter { it.inTrash && it.deletedAt < limit }.forEach { deleteForever(ctx, it) }
        repo.notes.value.filter { it.inTrash && it.deletedAt < limit }.forEach { deleteForever(ctx, it) }
        repo.expenses.value.filter { it.inTrash && it.deletedAt < limit }.forEach { deleteForever(ctx, it) }
        repo.drlTerms.value.filter { it.inTrash && it.deletedAt < limit }.forEach { deleteForever(ctx, it) }
        repo.courses.value.filter { it.inTrash && it.deletedAt < limit }.forEach { deleteForever(ctx, it) }
        repo.drlEvents.value.filter { it.inTrash && it.deletedAt < limit }.forEach { deleteForever(ctx, it) }
    }

    fun emptyTrash(ctx: Context) {
        val repo = Repo.get(ctx)
        repo.items.value.filter { it.inTrash }.forEach { deleteForever(ctx, it) }
        repo.recordings.value.filter { it.inTrash }.forEach { deleteForever(ctx, it) }
        repo.tasks.value.filter { it.inTrash }.forEach { deleteForever(ctx, it) }
        repo.notes.value.filter { it.inTrash }.forEach { deleteForever(ctx, it) }
        repo.expenses.value.filter { it.inTrash }.forEach { deleteForever(ctx, it) }
        repo.drlTerms.value.filter { it.inTrash }.forEach { deleteForever(ctx, it) }
        repo.courses.value.filter { it.inTrash }.forEach { deleteForever(ctx, it) }
        repo.drlEvents.value.filter { it.inTrash }.forEach { deleteForever(ctx, it) }
    }

    /**
     * Hẹn lại toàn bộ (mở app, khởi động máy, đổi giờ). Báo thức hệ thống bị xoá khi tắt máy / app bị buộc dừng,
     * nên nhắc nhở / sự kiện lẽ ra đã kêu trong lúc đó (≤ 24 giờ) sẽ được nhắc bù ngay.
     */
    fun rescheduleAll(ctx: Context) {
        val repo = Repo.get(ctx)
        val now = System.currentTimeMillis()
        val from = maxOf(repo.itemsCheckedAt.takeIf { it in 1..now } ?: now, now - 24 * 3600_000L)
        repo.items.value.forEach { item ->
            if (item.enabled && !item.inTrash) {
                when (item.type) {
                    ItemType.REMINDER -> if (item.timeMillis in (from + 1)..now) {
                        Notifications.showReminder(ctx, item)
                        repo.upsert(item.copy(enabled = false))
                        return@forEach
                    }
                    ItemType.EVENT -> {
                        val t = item.timeMillis - item.remindBeforeMin * 60_000L
                        if (t in (from + 1)..now && item.timeMillis > now) Notifications.showReminder(ctx, item)
                    }
                    ItemType.ALARM -> Unit
                }
            }
            AlarmScheduler.schedule(ctx, item)
        }
        repo.itemsCheckedAt = now
        ScheduleNotifier.reschedule(ctx)
    }
}
