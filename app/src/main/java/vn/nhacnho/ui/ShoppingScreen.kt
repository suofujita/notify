package vn.nhacnho.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import vn.nhacnho.ShopItem
import vn.nhacnho.ShoppingStore
import vn.nhacnho.tr
import vn.nhacnho.vnd

/**
 * Mục "Cần mua": gõ để thêm món, tích khi đã mua. Món có giá thì ghi được vào Chi tiêu (loại Mua sắm).
 */
@Composable
fun ShoppingScreen() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { ShoppingStore.load(ctx) }
    val all by ShoppingStore.items.collectAsState()
    val todo = all.filter { !it.done }.sortedBy { it.createdAt }
    val done = all.filter { it.done }.sortedByDescending { it.doneAt }
    var input by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<ShopItem?>(null) }
    var askLog by remember { mutableStateOf<ShopItem?>(null) }

    fun add() {
        val t = input.trim()
        if (t.isEmpty()) return
        ShoppingStore.add(ctx, t)
        input = ""
    }

    fun toggle(it: ShopItem) {
        val next = it.copy(done = !it.done, doneAt = if (it.done) 0L else System.currentTimeMillis())
        ShoppingStore.upsert(ctx, next)
        if (next.done && next.price > 0 && next.expenseId == 0) askLog = next
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(tr("Thêm món cần mua…", "Add an item to buy…")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(onClick = { add() }, enabled = input.isNotBlank()) {
                Icon(Icons.Default.Add, contentDescription = tr("Thêm", "Add"))
            }
        }

        if (all.isNotEmpty()) {
            val est = todo.sumOf { it.price }
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(
                    tr("Đã mua ${done.size}/${all.size}", "Bought ${done.size}/${all.size}") +
                        (if (est > 0) tr(" · còn dự kiến ", " · still to spend ") + vnd(est) else ""),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { done.size.toFloat() / all.size },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                )
            }
        }

        if (all.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                SectionIcon(Section.SHOPPING, 120.dp)
                Spacer(Modifier.size(12.dp))
                Text(
                    tr(
                        "Chưa có gì cần mua.\nGõ vào ô phía trên để thêm, chạm vào món để ghi số lượng và giá.",
                        "Nothing to buy yet.\nType above to add; tap an item to set quantity and price.",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, top = 4.dp, end = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(todo, key = { it.id }) { s ->
                    ShopRow(s, onToggle = { toggle(s) }, onEdit = { editing = s }, onDelete = { ShoppingStore.delete(ctx, s.id) })
                }
                if (done.isNotEmpty()) {
                    item(key = "done_header") {
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                tr("Đã mua (${done.size})", "Bought (${done.size})"),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { ShoppingStore.deleteDone(ctx) }) { Text(tr("Xoá món đã mua", "Clear bought")) }
                        }
                    }
                    items(done, key = { it.id }) { s ->
                        ShopRow(s, onToggle = { toggle(s) }, onEdit = { editing = s }, onDelete = { ShoppingStore.delete(ctx, s.id) })
                    }
                }
            }
        }
    }

    editing?.let { s ->
        var name by remember(s.id) { mutableStateOf(s.name) }
        var qty by remember(s.id) { mutableStateOf(s.qty) }
        var price by remember(s.id) { mutableStateOf(if (s.price > 0) s.price.toString() else "") }
        val p = price.toLongOrNull() ?: 0L
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(tr("Sửa món", "Edit item")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(tr("Tên", "Name")) }, singleLine = true)
                    OutlinedTextField(
                        value = qty, onValueChange = { qty = it.take(30) },
                        label = { Text(tr("Số lượng (vd: 2 hộp, 1kg)", "Quantity (e.g. 2 boxes, 1kg)")) }, singleLine = true,
                    )
                    OutlinedTextField(
                        value = price, onValueChange = { v -> price = v.filter { it.isDigit() }.take(12) },
                        label = { Text(tr("Giá (₫, không bắt buộc)", "Price (₫, optional)")) },
                        supportingText = { if (p > 0) Text(vnd(p)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                    if (s.expenseId != 0) {
                        Text(tr("✓ Đã ghi vào Chi tiêu", "✓ Logged to Expenses"), style = MaterialTheme.typography.labelMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    ShoppingStore.upsert(ctx, s.copy(name = name.trim(), qty = qty.trim(), price = p))
                    editing = null
                }) { Text(tr("Lưu", "Save")) }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = { ShoppingStore.delete(ctx, s.id); editing = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text(tr("Xoá", "Delete")) }
                    TextButton(onClick = { editing = null }) { Text(tr("Huỷ", "Cancel")) }
                }
            },
        )
    }

    askLog?.let { s ->
        AlertDialog(
            onDismissRequest = { askLog = null },
            title = { Text(tr("Ghi vào Chi tiêu?", "Log to Expenses?")) },
            text = { Text(tr("Thêm khoản chi ${vnd(s.price)} cho \"${s.name}\" vào hôm nay (loại Mua sắm).", "Add ${vnd(s.price)} for \"${s.name}\" to today's expenses (Shopping).")) },
            confirmButton = {
                TextButton(onClick = {
                    ShoppingStore.logExpense(ctx, s)
                    Toast.makeText(ctx, tr("Đã ghi vào Chi tiêu", "Logged to Expenses"), Toast.LENGTH_SHORT).show()
                    askLog = null
                }) { Text(tr("Ghi", "Log")) }
            },
            dismissButton = { TextButton(onClick = { askLog = null }) { Text(tr("Không", "No")) } },
        )
    }
}

@Composable
private fun ShopRow(s: ShopItem, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth().alpha(if (s.done) 0.6f else 1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = s.done, onCheckedChange = { onToggle() })
            Column(Modifier.weight(1f).clickable(onClick = onEdit).padding(vertical = 10.dp)) {
                Text(
                    s.name,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (s.done) TextDecoration.LineThrough else null,
                )
                val sub = listOfNotNull(s.qty.ifBlank { null }, if (s.price > 0) vnd(s.price) else null).joinToString(" · ")
                if (sub.isNotEmpty()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Close, contentDescription = tr("Xoá", "Delete")) }
        }
    }
}
