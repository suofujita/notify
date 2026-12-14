package vn.nhacnho.ui

import android.app.DatePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.nhacnho.tr
import vn.nhacnho.Doc
import vn.nhacnho.Media
import vn.nhacnho.dayKey
import vn.nhacnho.dayToMillis
import vn.nhacnho.fileSize
import java.util.Calendar

/** "Thứ 2" … "Thứ 7", "Chủ nhật". */
fun weekdayVi(ms: Long): String {
    val d = Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.DAY_OF_WEEK)
    if (vn.nhacnho.Lang.isEn) return listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")[d - 1]
    return if (d == Calendar.SUNDAY) "Chủ nhật" else "Thứ $d"
}

/** ◀  Thứ 2, 07/12/2026  ▶ — chạm vào ngày để chọn từ lịch. */
@Composable
fun DayNavigator(day: String, onChange: (String) -> Unit) {
    val ctx = LocalContext.current
    val ms = dayToMillis(day)
    fun shift(n: Int) = onChange(dayKey(Calendar.getInstance().apply { timeInMillis = ms; add(Calendar.DAY_OF_YEAR, n) }.timeInMillis))
    val today = dayKey(System.currentTimeMillis())
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = { shift(-1) }) { Text("◀") }
        Column(
            Modifier.weight(1f).clickable {
                val c = Calendar.getInstance().apply { timeInMillis = ms }
                DatePickerDialog(ctx, { _, y, m, d ->
                    c.set(y, m, d)
                    onChange(dayKey(c.timeInMillis))
                }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(fmtDate(ms), style = MaterialTheme.typography.titleMedium)
            if (day == today) {
                Text(tr("Hôm nay", "Today"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            } else {
                Text(
                    tr("Về hôm nay", "Back to today"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { onChange(today) },
                )
            }
        }
        TextButton(onClick = { shift(1) }) { Text("▶") }
    }
}

/** Hàng chip lọc: Tất cả · phân loại 1 · phân loại 2 ... ("" = chưa phân loại). */
@Composable
fun CategoryFilterRow(categories: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    if (categories.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text(tr("Tất cả", "All")) })
        categories.forEach { c ->
            FilterChip(
                selected = selected == c,
                onClick = { onSelect(c) },
                label = { Text(c.ifEmpty { tr("Chưa phân loại", "Uncategorized") }) },
            )
        }
    }
}

/** Ô nhập phân loại + gợi ý từ các phân loại đã có. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryField(value: String, onChange: (String) -> Unit, suggestions: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(tr("Phân loại (vd: Vi xử lý, RF…)", "Category (e.g. Microprocessors, RF…)")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val list = suggestions.filter { it.isNotEmpty() && it != value }
        if (list.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                list.forEach { c -> FilterChip(selected = false, onClick = { onChange(c) }, label = { Text(c) }) }
            }
        }
    }
}

/**
 * Khối đính kèm dùng chung: ảnh (xem nhanh, bỏ) + file bất kỳ (mở, bỏ).
 * [onNewFiles] báo các file vừa chép vào app, để xoá nếu người dùng bấm Huỷ.
 */
@Composable
fun AttachmentsEditor(
    images: List<String>,
    onImagesChange: (List<String>) -> Unit,
    docs: List<Doc>,
    onDocsChange: (List<Doc>) -> Unit,
    onNewFiles: (Collection<String>) -> Unit,
    onError: (String) -> Unit,
) {
    val ctx = LocalContext.current
    var viewing by remember { mutableStateOf<String?>(null) }
    viewing?.let { FullImageDialog(it) { viewing = null } }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris ->
        val added = uris.mapNotNull { Media.importImage(ctx, it) }
        if (added.size < uris.size) onError(tr("Có ảnh không đọc được", "Some images couldn't be read"))
        onNewFiles(added)
        onImagesChange(images + added)
    }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val added = uris.mapNotNull { Media.importDoc(ctx, it) }
        if (added.size < uris.size) onError(tr("Có file không đọc được", "Some files couldn't be read"))
        onNewFiles(added.map { it.path })
        onDocsChange(docs + added)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            images.forEach { path ->
                Box {
                    LocalImage(
                        path, 256,
                        Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)).clickable { viewing = path },
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.6f),
                        modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(22.dp)
                            .clickable { onImagesChange(images - path) },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("✕", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(72.dp),
            ) { Text("＋ Ảnh") }
            OutlinedButton(
                onClick = { docPicker.launch(arrayOf("*/*")) },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(72.dp),
            ) { Text("＋ File") }
        }
        DocList(docs, onRemove = { d -> onDocsChange(docs - d) })
    }
}

/** Danh sách file: chạm để mở bằng app trên máy. */
@Composable
fun DocList(docs: List<Doc>, onRemove: ((Doc) -> Unit)? = null) {
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        docs.forEach { d ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().clickable { Media.open(ctx, d.path, d.mime) },
            ) {
                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📄", modifier = Modifier.padding(end = 8.dp))
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Text(d.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            fileSize(d.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (onRemove != null) {
                        IconButton(onClick = { onRemove(d) }) { Icon(Icons.Default.Close, contentDescription = tr("Bỏ file", "Remove file")) }
                    }
                }
            }
        }
    }
}
