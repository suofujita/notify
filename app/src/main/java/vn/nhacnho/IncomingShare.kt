package vn.nhacnho

import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Thứ do app khác gửi sang (hoặc lối tắt) chờ màn hình tương ứng xử lý:
 * - [pdf]: file PDF ("Mở bằng" / "Chia sẻ" → Nhắc nhở) → mục Đọc PDF
 * - [link]: đường link / chữ được chia sẻ → mục Mã QR, tab Đường dẫn
 * - [startScan]: mở ngay trình scan tài liệu
 */
object IncomingShare {
    val pdf = MutableStateFlow<Uri?>(null)
    val link = MutableStateFlow<String?>(null)
    val startScan = MutableStateFlow(false)
}
