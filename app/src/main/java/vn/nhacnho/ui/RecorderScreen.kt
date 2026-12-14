package vn.nhacnho.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import vn.nhacnho.tr
import vn.nhacnho.Media
import vn.nhacnho.RecStatus
import vn.nhacnho.RecorderService
import vn.nhacnho.Recording
import vn.nhacnho.Repo
import vn.nhacnho.mmss

/** Tab Ghi âm: máy ghi âm độc lập + danh sách bản ghi. */
@Composable
fun RecorderScreen(onDelete: (Recording) -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val recs by repo.recordings.collectAsState()
    val state by RecorderService.state.collectAsState()
    var elapsed by remember { mutableLongStateOf(0L) }
    var renaming by remember { mutableStateOf<Recording?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) } // null = tất cả
    val active = recs.filter { !it.inTrash }
    val categories = (active.map { it.category } + listOfNotNull(filter)).distinct()
        .sortedWith(compareBy({ it.isEmpty() }, { it }))
    var pickingCategory by remember { mutableStateOf(false) }

    LaunchedEffect(state) {
        while (true) {
            elapsed = state.elapsed()
            if (state.status != RecStatus.RECORDING) break
            delay(200)
        }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) RecorderService.start(ctx, filter.orEmpty()) else error = tr("Cần quyền micro để ghi âm", "Microphone permission needed")
    }
    fun startRecording() {
        error = null
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) RecorderService.start(ctx, filter.orEmpty()) else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    Column(Modifier.fillMaxSize()) {
        // ---- Bảng điều khiển ----
        Column(
            Modifier.fillMaxWidth().padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(mmss(elapsed), fontSize = 56.sp, fontWeight = FontWeight.Light)
            Text(
                when (state.status) {
                    RecStatus.IDLE ->
                        if (filter.isNullOrEmpty()) tr("Bấm nút đỏ để ghi âm", "Tap the red button to record") else tr("Bấm nút đỏ để ghi vào \"$filter\"", "Tap the red button to record into \"$filter\"")
                    RecStatus.RECORDING -> tr("● Đang ghi – tắt màn hình vẫn ghi", "● Recording – keeps going with screen off")
                    RecStatus.PAUSED -> tr("Đã tạm dừng", "Paused")
                },
                color = if (state.status == RecStatus.RECORDING) Color(0xFFE53935)
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.status == RecStatus.IDLE) {
                TextButton(onClick = { pickingCategory = true }) {
                    Text(tr("🏷 Lưu vào: ", "🏷 Save to: ") + (filter?.ifEmpty { null } ?: tr("Chưa phân loại", "Uncategorized")) + tr(" · đổi", " · change"))
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.status != RecStatus.IDLE) {
                    OutlinedButton(
                        onClick = { RecorderService.discard(ctx) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(60.dp),
                    ) { Text("✕", fontSize = 22.sp) }
                }
                Button(
                    onClick = {
                        if (state.status == RecStatus.IDLE) startRecording() else RecorderService.stop(ctx)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935), contentColor = Color.White),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(88.dp),
                ) { Text(if (state.status == RecStatus.IDLE) "●" else "■", fontSize = 34.sp) }
                if (state.status != RecStatus.IDLE) {
                    OutlinedButton(
                        onClick = {
                            if (state.status == RecStatus.RECORDING) RecorderService.pause(ctx)
                            else RecorderService.resume(ctx)
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(60.dp),
                    ) { Text(if (state.status == RecStatus.RECORDING) "❚❚" else "▶", fontSize = 20.sp) }
                }
            }
            if (state.status != RecStatus.IDLE) {
                Text(
                    tr("✕ huỷ bản đang ghi · ■ dừng và lưu", "✕ discard recording · ■ stop and save"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        HorizontalDivider()

        // ---- Danh sách bản ghi, lọc theo phân loại ----
        Spacer(Modifier.height(8.dp))
        CategoryFilterRow(categories, filter) { filter = it }
        val list = active.filter { filter == null || it.category == filter }.sortedByDescending { it.createdAt }
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(tr("Chưa có bản ghi nào.", "No recordings yet."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(list, key = { it.id }) { r ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(r.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        (if (r.category.isNotEmpty()) "🏷 ${r.category} · " else "") +
                                            "${fmtDate(r.createdAt)} ${fmtTime(r.createdAt)} · ${mmss(r.durationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { renaming = r }) {
                                    Icon(Icons.Default.Edit, contentDescription = tr("Đổi tên", "Rename"))
                                }
                                IconButton(onClick = { Media.share(ctx, r.path, "audio/mp4", r.name) }) {
                                    Icon(Icons.Default.Share, contentDescription = tr("Chia sẻ", "Share"))
                                }
                                IconButton(onClick = { onDelete(r) }) {
                                    Icon(Icons.Default.Delete, contentDescription = tr("Xoá", "Delete"))
                                }
                            }
                            Box(Modifier.padding(end = 8.dp)) { AudioPlayerRow(r.path) }
                        }
                    }
                }
            }
        }
    }

    if (pickingCategory) {
        var cat by remember { mutableStateOf(filter.orEmpty()) }
        AlertDialog(
            onDismissRequest = { pickingCategory = false },
            title = { Text(tr("Ghi vào phân loại", "Record into category")) },
            text = { CategoryField(cat, { cat = it }, categories) },
            confirmButton = {
                TextButton(onClick = {
                    filter = cat.trim().ifEmpty { null }
                    pickingCategory = false
                }) { Text(tr("Chọn", "Choose")) }
            },
            dismissButton = { TextButton(onClick = { pickingCategory = false }) { Text(tr("Huỷ", "Cancel")) } },
        )
    }

    renaming?.let { r ->
        var text by remember(r.id) { mutableStateOf(r.name) }
        var cat by remember(r.id) { mutableStateOf(r.category) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(tr("Sửa bản ghi", "Edit recording")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = text, onValueChange = { text = it }, singleLine = true,
                        label = { Text(tr("Tên", "Name")) }, modifier = Modifier.fillMaxWidth(),
                    )
                    CategoryField(cat, { cat = it }, categories)
                }
            },
            confirmButton = {
                TextButton(enabled = text.isNotBlank(), onClick = {
                    repo.upsertRecording(r.copy(name = text.trim(), category = cat.trim()))
                    renaming = null
                }) { Text(tr("Lưu", "Save")) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(tr("Huỷ", "Cancel")) } },
        )
    }
}
