package vn.nhacnho.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import vn.nhacnho.tr
import vn.nhacnho.Item
import vn.nhacnho.ItemType

/** Xem lại một nhắc nhở / sự kiện: thời gian, ảnh, ghi âm, ghi chú. */
@Composable
fun DetailDialog(item: Item, onDismiss: () -> Unit, onEdit: () -> Unit) {
    var fullImage by remember { mutableStateOf<String?>(null) }
    fullImage?.let { FullImageDialog(it) { fullImage = null } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "🕒 ${fmtTime(item.timeMillis)} · ${fmtDate(item.timeMillis)}",
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (item.type == ItemType.EVENT) {
                    if (item.location.isNotBlank()) Text("📍 ${item.location}")
                    Text(tr("🔔 Báo trước ", "🔔 Remind ") + beforeLabel(item.remindBeforeMin))
                }
                if (item.audioPath.isNotEmpty()) AudioPlayerRow(item.audioPath)
                if (item.note.isNotBlank()) Text(item.note, style = MaterialTheme.typography.bodyMedium)
                if (item.docs.isNotEmpty()) DocList(item.docs)
                item.images.forEach { path ->
                    LocalImage(
                        path, 1080,
                        Modifier.fillMaxWidth().heightIn(max = 320.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { fullImage = path },
                        ContentScale.Crop,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onEdit) { Text(tr("Sửa", "Edit")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Đóng", "Close")) } },
    )
}
