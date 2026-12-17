package vn.nhacnho

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import vn.nhacnho.ui.MainScreen
import vn.nhacnho.ui.NhacNhoTheme

class MainActivity : ComponentActivity() {
    /** Tăng mỗi lần quay lại app → kiểm tra lại quyền, cập nhật "còn bao lâu". */
    private val resumeTick = mutableIntStateOf(0)

    /** Đích cần mở khi chạm vào thông báo (xem [targetOf]). */
    private val openId = mutableIntStateOf(-1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Lang.init(this)
        Notifications.createChannels(this)
        ItemManager.rescheduleAll(this)
        ItemManager.purgeOldTrash(this)
        if (savedInstanceState == null) openId.intValue = targetOf(intent)
        enableEdgeToEdge()
        setContent {
            NhacNhoTheme {
                MainScreen(
                    resumeTick = resumeTick.intValue,
                    openId = openId.intValue,
                    onOpenHandled = { openId.intValue = -1 },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openId.intValue = targetOf(intent)
    }

    /**
     * -2 = mở tab Ghi âm, -3 / -4 = mở Lịch học / Lịch thi (mục riêng), -5 = Đọc PDF (file gửi sang),
     * -6 = Mã QR · Đường dẫn (link chia sẻ sang), > 0 = mở chi tiết mục, -1 = không làm gì.
     */
    private fun targetOf(intent: Intent): Int = when {
        intent.action == Intent.ACTION_VIEW && intent.data != null -> {
            IncomingShare.pdf.value = intent.data
            -5
        }
        intent.action == Intent.ACTION_SEND && intent.type == "application/pdf" -> {
            @Suppress("DEPRECATION")
            val uri = intent.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)
            if (uri != null) { IncomingShare.pdf.value = uri; -5 } else -1
        }
        intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true -> {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
            if (text.isNotEmpty()) { IncomingShare.link.value = text; -6 } else -1
        }
        intent.getBooleanExtra(EXTRA_OPEN_RECORDER, false) -> -2
        intent.hasExtra(EXTRA_OPEN_CLASSES) -> if (intent.getIntExtra(EXTRA_OPEN_CLASSES, 0) == 1) -4 else -3
        else -> intent.getIntExtra(EXTRA_ID, -1)
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }
}
