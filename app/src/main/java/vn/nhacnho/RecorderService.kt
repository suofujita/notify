package vn.nhacnho

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class RecStatus { IDLE, RECORDING, PAUSED }

/** Trạng thái ghi âm cho UI. Thời gian đã ghi = [baseMs] + (đang ghi ? now - [segmentStart] : 0). */
data class RecState(
    val status: RecStatus = RecStatus.IDLE,
    val baseMs: Long = 0L,
    val segmentStart: Long = 0L,
) {
    fun elapsed(now: Long = SystemClock.elapsedRealtime()): Long =
        baseMs + if (status == RecStatus.RECORDING) now - segmentStart else 0L
}

/**
 * Ghi âm chạy nền (foreground service) để vẫn ghi khi tắt màn hình hay chuyển app.
 * Có thông báo cố định với nút Dừng.
 */
class RecorderService : Service() {
    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var category = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACT_START -> {
                if (recorder == null) category = intent.getStringExtra(EXTRA_CATEGORY).orEmpty()
                begin()
            }
            ACT_PAUSE -> pause()
            ACT_RESUME -> resume()
            ACT_STOP -> finish(save = true)
            ACT_DISCARD -> finish(save = false)
        }
        return START_NOT_STICKY
    }

    private fun begin() {
        startInForeground() // luôn gọi: startForegroundService bắt buộc có startForeground
        if (recorder != null) return
        val f = Media.newAudioFile(this)
        val r = Media.newRecorder(this)
        try {
            Media.startRecording(r, f)
        } catch (e: Exception) {
            r.release()
            f.delete()
            Toast.makeText(this, tr("Không ghi âm được (micro đang bận?)", "Can't record (microphone busy?)"), Toast.LENGTH_SHORT).show()
            stopSelfClean()
            return
        }
        recorder = r
        file = f
        _state.value = RecState(RecStatus.RECORDING, 0L, SystemClock.elapsedRealtime())
        updateNotification()
    }

    private fun pause() {
        val r = recorder ?: return
        val s = _state.value
        if (s.status != RecStatus.RECORDING) return
        r.pause()
        _state.value = s.copy(status = RecStatus.PAUSED, baseMs = s.elapsed())
        updateNotification()
    }

    private fun resume() {
        val r = recorder ?: return
        val s = _state.value
        if (s.status != RecStatus.PAUSED) return
        r.resume()
        _state.value = s.copy(status = RecStatus.RECORDING, segmentStart = SystemClock.elapsedRealtime())
        updateNotification()
    }

    private fun finish(save: Boolean) {
        val r = recorder
        val f = file
        val duration = _state.value.elapsed()
        recorder = null
        file = null
        var ok = false
        if (r != null) {
            try {
                r.stop()
                ok = true
            } catch (e: RuntimeException) {
                // ghi quá ngắn → file hỏng
            } finally {
                r.release()
            }
        }
        if (f != null) {
            if (save && ok) {
                val repo = Repo.get(this)
                val now = System.currentTimeMillis()
                val name = tr("Ghi âm ", "Recording ") + SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(now))
                val real = Media.durationMs(f.absolutePath).toLong()
                repo.upsertRecording(
                    Recording(
                        repo.newId(), name, f.absolutePath, now,
                        if (real > 0) real else duration, category = category,
                    ),
                )
                Toast.makeText(this, tr("Đã lưu \"$name\"", "Saved \"$name\""), Toast.LENGTH_SHORT).show()
            } else {
                f.delete()
            }
        }
        stopSelfClean()
    }

    private fun stopSelfClean() {
        _state.value = RecState()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (recorder != null) finish(save = true) // bị hệ thống dừng → cố lưu phần đã ghi
        super.onDestroy()
    }

    // ---- Thông báo ----
    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH, tr("Đang ghi âm", "Recording"), NotificationManager.IMPORTANCE_LOW),
        )
        ServiceCompat.startForeground(
            this, NOTIF_ID, buildNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0,
        )
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val s = _state.value
        val paused = s.status == RecStatus.PAUSED
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_RECORDER, true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = NotificationCompat.Builder(this, CH)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(0xFFE53935.toInt())
            .setContentTitle(if (paused) tr("Đã tạm dừng ghi âm", "Recording paused") else tr("● Đang ghi âm", "● Recording"))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, if (paused) tr("Tiếp tục", "Resume") else tr("Tạm dừng", "Pause"), actionPi(if (paused) ACT_RESUME else ACT_PAUSE))
            .addAction(0, tr("Dừng & lưu", "Stop & save"), actionPi(ACT_STOP))
        if (!paused) {
            // Đồng hồ đếm giờ tự chạy trên thông báo
            b.setUsesChronometer(true).setWhen(System.currentTimeMillis() - s.elapsed())
        } else {
            b.setContentText(tr("Đã ghi ", "Recorded ") + mmss(s.elapsed()))
        }
        return b.build()
    }

    private fun actionPi(action: String): PendingIntent = PendingIntent.getService(
        this, action.hashCode(),
        Intent(this, RecorderService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        private const val CH = "ghi_am"
        private const val NOTIF_ID = 777_777
        private const val ACT_START = "rec.start"
        private const val ACT_PAUSE = "rec.pause"
        private const val ACT_RESUME = "rec.resume"
        private const val ACT_STOP = "rec.stop"
        private const val ACT_DISCARD = "rec.discard"

        private val _state = MutableStateFlow(RecState())
        val state: StateFlow<RecState> = _state

        private const val EXTRA_CATEGORY = "category"

        /** Bắt đầu ghi; bản ghi sẽ được lưu vào phân loại [category] ("" = chưa phân loại). */
        fun start(ctx: Context, category: String = "") = ContextCompat.startForegroundService(
            ctx,
            Intent(ctx, RecorderService::class.java).setAction(ACT_START).putExtra(EXTRA_CATEGORY, category),
        )

        private fun send(ctx: Context, action: String) {
            ctx.startService(Intent(ctx, RecorderService::class.java).setAction(action))
        }

        fun pause(ctx: Context) = send(ctx, ACT_PAUSE)
        fun resume(ctx: Context) = send(ctx, ACT_RESUME)
        fun stop(ctx: Context) = send(ctx, ACT_STOP)
        fun discard(ctx: Context) = send(ctx, ACT_DISCARD)
    }
}

const val EXTRA_OPEN_RECORDER = "open_recorder"
