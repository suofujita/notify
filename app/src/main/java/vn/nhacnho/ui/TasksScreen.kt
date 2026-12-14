package vn.nhacnho.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import vn.nhacnho.tr
import vn.nhacnho.Repo
import vn.nhacnho.Task

/** Danh sách việc cần làm: gõ để thêm, tích để xong (gạch ngang). */
@Composable
fun TasksScreen(onDelete: (Task) -> Unit, onDeleteDone: (List<Task>) -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val all by repo.tasks.collectAsState()
    val active = all.filter { !it.inTrash }
    val todo = active.filter { !it.done }.sortedBy { it.createdAt }
    val done = active.filter { it.done }.sortedByDescending { it.doneAt }

    var input by rememberSaveable { mutableStateOf("") }
    var renaming by remember { mutableStateOf<Task?>(null) }

    fun add() {
        val t = input.trim()
        if (t.isEmpty()) return
        repo.upsertTask(Task(repo.newId(), t))
        input = ""
    }

    fun toggle(t: Task) = repo.upsertTask(
        t.copy(done = !t.done, doneAt = if (t.done) 0L else System.currentTimeMillis()),
    )

    Column(Modifier.fillMaxSize()) {
        // Ô thêm việc
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(tr("Thêm việc cần làm…", "Add a to-do…")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(onClick = { add() }, enabled = input.isNotBlank()) {
                Icon(Icons.Default.Add, contentDescription = tr("Thêm việc", "Add task"))
            }
        }

        if (active.isNotEmpty()) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(
                    "Xong ${done.size}/${active.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { done.size.toFloat() / active.size },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                )
            }
        }

        if (active.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    tr("Chưa có việc nào.\nGõ vào ô phía trên để thêm.", "No tasks yet.\nType in the box above to add one."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, top = 4.dp, end = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(todo, key = { it.id }) { t ->
                    TaskRow(t, onToggle = { toggle(t) }, onEdit = { renaming = t }, onDelete = { onDelete(t) })
                }
                if (done.isNotEmpty()) {
                    item(key = "done_header") {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                tr("Đã xong (${done.size})", "Done (${done.size})"),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onDeleteDone(done) }) {
                                Text(tr("Xoá việc đã xong", "Clear done tasks"))
                            }
                        }
                    }
                    items(done, key = { it.id }) { t ->
                        TaskRow(t, onToggle = { toggle(t) }, onEdit = { renaming = t }, onDelete = { onDelete(t) })
                    }
                }
            }
        }
    }

    renaming?.let { t ->
        var text by remember(t.id) { mutableStateOf(t.title) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(tr("Sửa việc", "Edit task")) },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(
                    enabled = text.isNotBlank(),
                    onClick = {
                        repo.upsertTask(t.copy(title = text.trim()))
                        renaming = null
                    },
                ) { Text(tr("Lưu", "Save")) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(tr("Huỷ", "Cancel")) } },
        )
    }
}

@Composable
private fun TaskRow(t: Task, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth().alpha(if (t.done) 0.6f else 1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = t.done, onCheckedChange = { onToggle() })
            Text(
                t.title,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (t.done) TextDecoration.LineThrough else null,
                color = if (t.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).clickable(onClick = onEdit).padding(vertical = 14.dp),
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Close, contentDescription = tr("Xoá", "Delete"))
            }
        }
    }
}
