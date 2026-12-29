package vn.nhacnho.ui

import android.widget.Toast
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.nhacnho.tr
import vn.nhacnho.ItemManager
import vn.nhacnho.Repo
import vn.nhacnho.TRASH_DAYS
import vn.nhacnho.vnd

/** Một dòng trong thùng rác, gom chung mọi loại dữ liệu. */
private class TrashEntry(
    val key: String,
    val kind: String,
    val title: String,
    val deletedAt: Long,
    val restore: () -> Unit,
    val deleteForever: () -> Unit,
)

/** Thùng rác: khôi phục hoặc xoá vĩnh viễn. Tự dọn sau [TRASH_DAYS] ngày. */
@Composable
fun TrashScreen() {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val items by repo.items.collectAsState()
    val recs by repo.recordings.collectAsState()
    val tasks by repo.tasks.collectAsState()
    val notes by repo.notes.collectAsState()
    val expenses by repo.expenses.collectAsState()
    val drl by repo.drlTerms.collectAsState()
    val courses by repo.courses.collectAsState()
    val drlEvents by repo.drlEvents.collectAsState()
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<TrashEntry?>(null) }

    val entries = buildList {
        // mục nhắc đi kèm sự kiện ĐRL được khôi phục / xoá cùng sự kiện đó
        val linked = drlEvents.filter { it.inTrash }.map { it.itemId }.toSet()
        items.filter { it.inTrash && it.id !in linked }.forEach { x ->
            add(TrashEntry("i${x.id}", x.type.label, x.title, x.deletedAt,
                { ItemManager.restore(ctx, x) }, { ItemManager.deleteForever(ctx, x) }))
        }
        recs.filter { it.inTrash }.forEach { x ->
            add(TrashEntry("r${x.id}", tr("Ghi âm", "Recording"), x.name, x.deletedAt,
                { ItemManager.restore(ctx, x) }, { ItemManager.deleteForever(ctx, x) }))
        }
        tasks.filter { it.inTrash }.forEach { x ->
            add(TrashEntry("t${x.id}", tr("Việc cần làm", "Task"), x.title, x.deletedAt,
                { ItemManager.restore(ctx, x) }, { ItemManager.deleteForever(ctx, x) }))
        }
        notes.filter { it.inTrash }.forEach { x ->
            add(TrashEntry("n${x.id}", tr("Ghi chú ngày", "Daily note"), x.text.ifBlank { if (x.ink.isNotEmpty()) tr("(ghi chú viết tay)", "(handwritten note)") else tr("(ghi chú ảnh/file)", "(image/file note)") }, x.deletedAt,
                { ItemManager.restore(ctx, x) }, { ItemManager.deleteForever(ctx, x) }))
        }
        expenses.filter { it.inTrash }.forEach { x ->
            add(TrashEntry("e${x.id}", tr("Chi tiêu", "Expense"), "${vn.nhacnho.categoryLabel(x.category)} · ${vnd(x.amount)}", x.deletedAt,
                { ItemManager.restore(ctx, x) }, { ItemManager.deleteForever(ctx, x) }))
        }
        drl.filter { it.inTrash }.forEach { x ->
            add(TrashEntry("d${x.id}", tr("Điểm rèn luyện", "Conduct score"), tr("Kỳ ${x.name} · ${x.total} điểm", "Term ${x.name} · ${x.total} pts"), x.deletedAt,
                { ItemManager.restore(ctx, x) }, { ItemManager.deleteForever(ctx, x) }))
        }
        courses.filter { it.inTrash }.forEach { x ->
            add(TrashEntry("c${x.id}", tr("Môn học", "Course"), "${x.name} (${x.term})", x.deletedAt,
                { ItemManager.restore(ctx, x) }, { ItemManager.deleteForever(ctx, x) }))
        }
        drlEvents.filter { it.inTrash }.forEach { x ->
            add(TrashEntry("de${x.id}", tr("Sự kiện ĐRL", "Conduct event"), x.title, x.deletedAt,
                { ItemManager.restore(ctx, x) }, { ItemManager.deleteForever(ctx, x) }))
        }
    }.sortedByDescending { it.deletedAt }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                tr("Mục đã xoá được giữ $TRASH_DAYS ngày rồi tự xoá hẳn.", "Deleted items are kept $TRASH_DAYS days, then removed for good."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (entries.isNotEmpty()) {
                TextButton(
                    onClick = { confirmEmpty = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(tr("Dọn sạch", "Empty")) }
            }
        }

        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(tr("🗑 Thùng rác trống", "🗑 Trash is empty"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(entries, key = { it.key }) { e ->
                    val daysLeft = (TRASH_DAYS - (System.currentTimeMillis() - e.deletedAt) / 86_400_000L).coerceAtLeast(0)
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                                Text(e.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${e.kind} · " + tr("xoá lúc", "deleted") + " ${fmtTime(e.deletedAt)} ${fmtDate(e.deletedAt)} · " + tr("còn $daysLeft ngày", "$daysLeft days left"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = {
                                e.restore()
                                Toast.makeText(ctx, tr("Đã khôi phục", "Restored"), Toast.LENGTH_SHORT).show()
                            }) { Text(tr("Khôi phục", "Restore")) }
                            IconButton(onClick = { confirmDelete = e }) {
                                Icon(Icons.Default.Delete, contentDescription = tr("Xoá vĩnh viễn", "Delete forever"))
                            }
                        }
                    }
                }
            }
        }
    }

    confirmDelete?.let { e ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(tr("Xoá vĩnh viễn?", "Delete forever?")) },
            text = { Text(tr("\"${e.title}\" và file đính kèm sẽ bị xoá hẳn, không khôi phục được.", "\"${e.title}\" and its attachments will be deleted for good.")) },
            confirmButton = {
                TextButton(onClick = { e.deleteForever(); confirmDelete = null }) { Text(tr("Xoá", "Delete")) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(tr("Huỷ", "Cancel")) } },
        )
    }
    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text(tr("Dọn sạch thùng rác?", "Empty the trash?")) },
            text = { Text(tr("Xoá vĩnh viễn ${entries.size} mục. Không khôi phục được.", "Permanently delete ${entries.size} items. This can't be undone.")) },
            confirmButton = {
                TextButton(onClick = { ItemManager.emptyTrash(ctx); confirmEmpty = false }) { Text(tr("Dọn sạch", "Empty")) }
            },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text(tr("Huỷ", "Cancel")) } },
        )
    }
}
