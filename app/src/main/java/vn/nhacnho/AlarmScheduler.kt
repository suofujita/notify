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

    /** Hẹn (lại) giờ cho một mục. Mục tắt hoặc đã qua thì chỉ huỷ. */
    fun schedule(ctx: Context, item: Item) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(firePi(ctx, item.id, snooze = false))
        if (!item.enabled || item.inTrash) return
        val at = nextTrigger(item) ?: return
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

    private fun setAt(ctx: Context, id: Int, at: Long, snooze: Boolean, asAlarmClock: Boolean) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = firePi(ctx, id, snooze)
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
        val toSave = if (item.id == 0) item.copy(id = repo.newId()) else item
        repo.upsert(toSave)
        AlarmScheduler.schedule(ctx, toSave)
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
    }

    fun emptyTrash(ctx: Context) {
        val repo = Repo.get(ctx)
        repo.items.value.filter { it.inTrash }.forEach { deleteForever(ctx, it) }
        repo.recordings.value.filter { it.inTrash }.forEach { deleteForever(ctx, it) }
        repo.tasks.value.filter { it.inTrash }.forEach { deleteForever(ctx, it) }
        repo.notes.value.filter { it.inTrash }.forEach { deleteForever(ctx, it) }
        repo.expenses.value.filter { it.inTrash }.forEach { deleteForever(ctx, it) }
        repo.drlTerms.value.filter { it.inTrash }.forEach { deleteForever(ctx, it) }
    }

    fun rescheduleAll(ctx: Context) {
        Repo.get(ctx).items.value.forEach { AlarmScheduler.schedule(ctx, it) }
    }
}
