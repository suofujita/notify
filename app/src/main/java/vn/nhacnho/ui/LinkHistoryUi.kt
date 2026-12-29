package vn.nhacnho.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.nhacnho.LinkVisit
import vn.nhacnho.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Tab "Lịch sử": các link đã quét / đã mở, chạm để mở lại. */
@Composable
fun LinkHistoryList(
    visits: List<LinkVisit>,
    onOpen: (String) -> Unit,
    onCopy: (String) -> Unit,
    onSave: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClear: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    if (visits.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                tr(
                    "Chưa có link nào.\nBấm \"Quét mở link\" để quét mã QR. Link quét được và link mở từ app sẽ tự lưu ở đây.",
                    "No links yet.\nTap \"Scan to open\" to scan a QR code. Links you scan or open in the app are kept here.",
                ),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    val fmt = remember { SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.US) }
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, top = 4.dp, end = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "header") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("${visits.size} link", "${visits.size} links"),
                    Modifier.weight(1f).padding(start = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { confirmClear = true }) { Text(tr("Xoá tất cả", "Clear all")) }
            }
        }
        items(visits, key = { it.url }) { v ->
            var menu by remember { mutableStateOf(false) }
            Card(Modifier.fillMaxWidth().clickable { onOpen(v.url) }) {
                Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (v.scanned) "🔳" else "🔗", fontSize = 24.sp)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(hostOf(v.url), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(v.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            fmt.format(Date(v.at)) + " · " +
                                if (v.opens == 0) tr("chưa mở", "not opened") else tr("đã mở ${v.opens} lần", "opened ${v.opens}×"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, tr("Tuỳ chọn", "Options")) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text(tr("📋 Sao chép", "📋 Copy")) }, onClick = { menu = false; onCopy(v.url) })
                            DropdownMenuItem(text = { Text(tr("🔗 Lưu vào Đường dẫn", "🔗 Save to Links")) }, onClick = { menu = false; onSave(v.url) })
                            DropdownMenuItem(text = { Text(tr("🗑 Xoá khỏi lịch sử", "🗑 Remove from history")) }, onClick = { menu = false; onDelete(v.url) })
                        }
                    }
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(tr("Xoá toàn bộ lịch sử link?", "Clear all link history?")) },
            confirmButton = { TextButton(onClick = { confirmClear = false; onClear() }) { Text(tr("Xoá", "Clear")) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(tr("Huỷ", "Cancel")) } },
        )
    }
}

/** Quét được link: cho xem địa chỉ trước rồi mới mở (mã QR lạ có thể dẫn tới trang lừa đảo). */
@Composable
fun ScannedLinkDialog(url: String, onOpen: () -> Unit, onCopy: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Mở link này?", "Open this link?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(hostOf(url), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(url, color = MaterialTheme.colorScheme.primary, maxLines = 6, overflow = TextOverflow.Ellipsis)
                Text(
                    tr("Đã lưu vào Lịch sử.", "Saved to History."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { Button(onClick = onOpen) { Text(tr("🌐 Mở link", "🌐 Open link")) } },
        dismissButton = {
            Row {
                TextButton(onClick = onCopy) { Text(tr("Sao chép", "Copy")) }
                TextButton(onClick = onDismiss) { Text(tr("Đóng", "Close")) }
            }
        },
    )
}

private fun hostOf(url: String): String =
    runCatching { android.net.Uri.parse(url).host?.removePrefix("www.") }.getOrNull() ?: url
