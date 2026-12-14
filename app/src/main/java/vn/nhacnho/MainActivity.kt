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

    /** -2 = mở tab Ghi âm, -3 / -4 = mở Lịch học / Lịch thi (mục riêng), > 0 = mở chi tiết mục, -1 = không làm gì. */
    private fun targetOf(intent: Intent): Int = when {
        intent.getBooleanExtra(EXTRA_OPEN_RECORDER, false) -> -2
        intent.hasExtra(EXTRA_OPEN_CLASSES) -> if (intent.getIntExtra(EXTRA_OPEN_CLASSES, 0) == 1) -4 else -3
        else -> intent.getIntExtra(EXTRA_ID, -1)
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }
}
