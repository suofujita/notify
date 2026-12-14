package vn.nhacnho

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/** Được AlarmManager gọi khi tới giờ. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_ID, -1)
        val snooze = intent.getBooleanExtra(EXTRA_SNOOZE, false)
        val repo = Repo.get(context)
        val item = repo.find(id) ?: return
        if (item.inTrash) return
        if (!snooze && item.type != ItemType.ALARM) {
            repo.itemsCheckedAt = maxOf(repo.itemsCheckedAt, System.currentTimeMillis())
        }

        when (item.type) {
            ItemType.ALARM -> {
                Notifications.showAlarm(context, item)
                if (!snooze) {
                    if (item.repeatDays.isEmpty()) {
                        repo.upsert(item.copy(enabled = false)) // báo thức 1 lần → tự tắt
                    } else {
                        AlarmScheduler.schedule(context, item) // hẹn lần lặp kế tiếp
                    }
                }
            }
            ItemType.REMINDER -> {
                Notifications.showReminder(context, item)
                repo.upsert(item.copy(enabled = false)) // đánh dấu đã nhắc
            }
            ItemType.EVENT -> Notifications.showReminder(context, item)
        }
    }
}

/** Nút "Tắt" / "Báo lại" trên thông báo báo thức. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_ID, -1)
        Notifications.cancel(context, id)
        if (intent.action == ACTION_SNOOZE) {
            AlarmScheduler.snooze(context, id)
            Toast.makeText(context, tr("Báo lại sau $SNOOZE_MINUTES phút", "Snoozed for $SNOOZE_MINUTES min"), Toast.LENGTH_SHORT).show()
        }
    }
}

/** Khởi động lại máy / đổi giờ / được cấp quyền → hẹn lại toàn bộ (cả nhắc lịch học / lịch thi). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ItemManager.rescheduleAll(context)
    }
}
