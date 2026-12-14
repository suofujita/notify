package vn.nhacnho

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Notifications {
    private const val CH_REMIND = "nhac_nho"
    private const val CH_ALARM = "bao_thuc"
    private const val CH_CLASS = "lich_hoc"
    private const val CH_EXAM = "lich_thi"

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val remind = NotificationChannel(
            CH_REMIND, tr("Nhắc nhở & sự kiện", "Reminders & events"), NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = tr("Thông báo khi đến giờ nhắc hoặc sắp tới sự kiện", "When a reminder is due or an event is coming up")
            enableVibration(true)
        }
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val alarm = NotificationChannel(
            CH_ALARM, tr("Báo thức", "Alarms"), NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = tr("Chuông báo thức", "Alarm ringing")
            setSound(
                alarmSound,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 800, 600, 800)
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val cls = NotificationChannel(CH_CLASS, tr("Lịch học", "Classes"), NotificationManager.IMPORTANCE_HIGH).apply {
            description = tr("Nhắc trước giờ học và lịch học ngày mai", "Before each class and tomorrow's schedule")
            enableVibration(true)
        }
        val exam = NotificationChannel(CH_EXAM, tr("Lịch thi", "Exams"), NotificationManager.IMPORTANCE_HIGH).apply {
            description = tr("Nhắc trước ngày thi và giờ thi", "Before exam days and exam times")
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 300, 500)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannels(listOf(remind, alarm, cls, exam))
    }

    private fun canNotify(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private val ACCENT = 0xFFE53935.toInt()

    /** Chạm vào thông báo → mở app và hiện chi tiết mục [id] (xem ảnh, nghe ghi âm). */
    private fun openAppPi(ctx: Context, id: Int): PendingIntent = PendingIntent.getActivity(
        ctx, id,
        Intent(ctx, MainActivity::class.java)
            .putExtra(EXTRA_ID, id)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    @SuppressLint("MissingPermission")
    fun showReminder(ctx: Context, item: Item) {
        if (!canNotify(ctx)) return
        val title: String
        val text: String
        if (item.type == ItemType.EVENT && item.title.startsWith(DRL_DEADLINE_PREFIX)) {
            // Nhắc hạn nộp minh chứng sự kiện ĐRL
            title = item.title
            text = tr("Hạn chót ", "Deadline ") + "${hm(item.timeMillis)} · ${relativeShort(item.timeMillis)}\n${item.note}"
        } else if (item.type == ItemType.EVENT) {
            title = "📅 ${item.title}"
            text = buildString {
                append(if (item.remindBeforeMin == 0) tr("Bắt đầu ngay bây giờ", "Starting now") else tr("Lúc ", "At ") + hm(item.timeMillis))
                if (item.location.isNotBlank()) append(" · ${item.location}")
                if (item.note.isNotBlank()) append("\n${item.note}")
            }
        } else {
            title = "🔔 ${item.title}"
            text = item.note.ifBlank { tr("Đến giờ rồi!", "It's time!") }
        }
        val fullText = if (item.audioPath.isNotEmpty()) "$text\n" + tr("🎙 Có ghi âm – chạm để nghe", "🎙 Has a voice note – tap to listen") else text
        val picture = item.images.firstOrNull()?.let { Media.decodeSampled(it, 1024) }
        val style = if (picture != null) {
            NotificationCompat.BigPictureStyle()
                .bigPicture(picture)
                .setSummaryText(fullText.lineSequence().first())
        } else {
            NotificationCompat.BigTextStyle().bigText(fullText)
        }
        val n = NotificationCompat.Builder(ctx, CH_REMIND)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(ACCENT)
            .setContentTitle(title)
            .setContentText(fullText.lineSequence().first())
            .setStyle(style)
            .apply { if (picture != null) setLargeIcon(picture) }
            .setCategory(
                if (item.type == ItemType.EVENT) NotificationCompat.CATEGORY_EVENT
                else NotificationCompat.CATEGORY_REMINDER,
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppPi(ctx, item.id))
            .build()
        NotificationManagerCompat.from(ctx).notify(item.id, n)
    }

    @SuppressLint("MissingPermission")
    fun showAlarm(ctx: Context, item: Item) {
        if (!canNotify(ctx)) return
        val fullScreen = PendingIntent.getActivity(
            ctx, item.id,
            Intent(ctx, AlarmActivity::class.java)
                .putExtra(EXTRA_ID, item.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CH_ALARM)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(ACCENT)
            .setContentTitle("⏰ ${item.title}")
            .setContentText(tr("Báo thức ", "Alarm ") + hm(System.currentTimeMillis()))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(fullScreen, true)
            .setContentIntent(fullScreen)
            .setOngoing(true)
            .setAutoCancel(false)
            .addAction(0, tr("Báo lại $SNOOZE_MINUTES phút", "Snooze $SNOOZE_MINUTES min"), actionPi(ctx, item.id, ACTION_SNOOZE))
            .addAction(0, tr("Tắt", "Dismiss"), actionPi(ctx, item.id, ACTION_DISMISS))
            .build()
        // Chuông lặp liên tục cho tới khi tắt
        n.flags = n.flags or Notification.FLAG_INSISTENT
        NotificationManagerCompat.from(ctx).notify(item.id, n)
    }

    /** Nhắc lịch học / lịch thi; chạm để mở mục Lịch học (tab Lịch thi nếu là nhắc thi). */
    @SuppressLint("MissingPermission")
    fun showSchedule(ctx: Context, r: SchedReminder) {
        if (!canNotify(ctx)) return
        val open = PendingIntent.getActivity(
            ctx, r.notifyId,
            Intent(ctx, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_CLASSES, if (r.exam) 1 else 0)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                ),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, if (r.exam) CH_EXAM else CH_CLASS)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(ACCENT)
            .setContentTitle(r.title)
            .setContentText(r.text.lineSequence().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(r.text))
            .setCategory(if (r.exam) NotificationCompat.CATEGORY_EVENT else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setWhen(r.start)
            .setShowWhen(true)
            // Tự ẩn khi buổi học / giờ thi đã bắt đầu được 1 tiếng
            .setTimeoutAfter((r.start + 3600_000L - System.currentTimeMillis()).coerceAtLeast(60_000L))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        NotificationManagerCompat.from(ctx).notify(r.notifyId, n)
    }

    fun cancel(ctx: Context, id: Int) = NotificationManagerCompat.from(ctx).cancel(id)

    private fun actionPi(ctx: Context, id: Int, action: String): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, id,
            Intent(ctx, ActionReceiver::class.java).setAction(action).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    fun hm(ms: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

    /** "còn 3 giờ 20 phút" / "còn 2 ngày" tính từ bây giờ. */
    private fun relativeShort(target: Long): String {
        val min = ((target - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0)
        return when {
            min < 60 -> tr("còn $min phút", "in $min min")
            min < 24 * 60 -> tr("còn ${min / 60} giờ ${min % 60} phút", "in ${min / 60} h ${min % 60} min")
            else -> tr("còn ${min / (24 * 60)} ngày ${min % (24 * 60) / 60} giờ", "in ${min / (24 * 60)} d ${min % (24 * 60) / 60} h")
        }
    }
}
