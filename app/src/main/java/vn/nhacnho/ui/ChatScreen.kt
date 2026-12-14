package vn.nhacnho.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.nhacnho.AiChat
import vn.nhacnho.CLAUDE_MODELS
import vn.nhacnho.ChatError
import vn.nhacnho.ChatMsg
import vn.nhacnho.tr

/** Mục "Chat với AI": trò chuyện với Claude bằng API key của chính mình. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { AiChat.load(ctx) }
    val messages by AiChat.messages.collectAsState()
    var apiKey by remember { mutableStateOf(AiChat.apiKey(ctx)) }
    var model by remember { mutableStateOf(AiChat.model(ctx)) }
    var showSettings by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var streaming by remember { mutableStateOf<String?>(null) } // câu trả lời đang nhận
    var error by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val busy = job != null

    val shown = messages.size + (if (streaming != null) 1 else 0)
    LaunchedEffect(shown, streaming?.length) {
        if (shown > 0) listState.scrollToItem(shown - 1)
    }

    fun send() {
        val text = input.trim()
        if (text.isEmpty() || busy) return
        if (apiKey.isBlank()) { showSettings = true; return }
        input = ""
        error = null
        val history = messages + ChatMsg(true, text)
        AiChat.setMessages(ctx, history)
        streaming = ""
        job = scope.launch {
            try {
                val answer = withContext(Dispatchers.IO) {
                    AiChat.reply(apiKey, model, history) { partial ->
                        scope.launch(Dispatchers.Main) { if (job != null) streaming = partial }
                    }
                }
                AiChat.setMessages(ctx, history + ChatMsg(false, answer))
            } catch (e: ChatError) {
                error = e.message
            } catch (e: kotlinx.coroutines.CancellationException) {
                streaming?.takeIf { it.isNotBlank() }?.let { AiChat.setMessages(ctx, history + ChatMsg(false, it + " …")) }
                throw e
            } catch (e: Exception) {
                error = tr("Có lỗi: ", "Error: ") + (e.message ?: e.javaClass.simpleName)
            } finally {
                streaming = null
                job = null
            }
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionIcon(Section.CHAT, 36.dp)
            Text(
                CLAUDE_MODELS.firstOrNull { it.first == model }?.second ?: model,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp).weight(1f),
            )
            if (messages.isNotEmpty()) {
                TextButton(onClick = { confirmClear = true }, enabled = !busy) { Text(tr("＋ Cuộc mới", "＋ New chat")) }
            }
            TextButton(onClick = { showSettings = true }) { Text("⚙") }
        }
        HorizontalDivider()

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty() && streaming == null) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    SectionIcon(Section.CHAT, 120.dp)
                    Spacer(Modifier.size(12.dp))
                    Text(
                        if (apiKey.isBlank()) {
                            tr(
                                "Để chat với Claude, bấm ⚙ và dán API key của bạn.\nKey chỉ lưu trong máy này.",
                                "To chat with Claude, tap ⚙ and paste your API key.\nThe key stays on this phone.",
                            )
                        } else {
                            tr("Hỏi Claude bất cứ điều gì: giải bài, tóm tắt, dịch, lên kế hoạch học…", "Ask Claude anything: homework, summaries, translations, study plans…")
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    if (apiKey.isBlank()) {
                        Button(onClick = { showSettings = true }, modifier = Modifier.padding(top = 12.dp)) {
                            Text(tr("Nhập API key", "Enter API key"))
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(messages) { m -> Bubble(m.fromUser, m.text) { copyText(ctx, m.text) } }
                    streaming?.let { s ->
                        item {
                            if (s.isEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(tr("  Claude đang nghĩ…", "  Claude is thinking…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } else {
                                Bubble(false, s) {}
                            }
                        }
                    }
                }
            }
        }

        error?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(tr("Nhắn cho Claude…", "Message Claude…")) },
                maxLines = 5,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                modifier = Modifier.weight(1f),
            )
            if (busy) {
                TextButton(onClick = { job?.cancel() }) { Text(tr("■ Dừng", "■ Stop")) }
            } else {
                TextButton(onClick = { send() }, enabled = input.isNotBlank()) { Text(tr("Gửi", "Send")) }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(tr("Bắt đầu cuộc trò chuyện mới?", "Start a new chat?")) },
            text = { Text(tr("Cuộc trò chuyện hiện tại sẽ bị xoá.", "The current conversation will be deleted.")) },
            confirmButton = {
                TextButton(onClick = { AiChat.clear(ctx); error = null; confirmClear = false }) { Text(tr("Xoá & bắt đầu", "Clear")) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(tr("Huỷ", "Cancel")) } },
        )
    }

    if (showSettings) {
        ChatSettingsDialog(
            apiKey = apiKey,
            model = model,
            onDismiss = { showSettings = false },
            onSave = { k, m ->
                AiChat.setApiKey(ctx, k)
                AiChat.setModel(ctx, m)
                apiKey = k.trim()
                model = m
                error = null
                showSettings = false
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Bubble(fromUser: Boolean, text: String, onLongClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start) {
        Surface(
            color = if (fromUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(
                topStart = 16.dp, topEnd = 16.dp,
                bottomStart = if (fromUser) 16.dp else 4.dp,
                bottomEnd = if (fromUser) 4.dp else 16.dp,
            ),
            modifier = Modifier.widthIn(max = 320.dp).combinedClickable(onClick = {}, onLongClick = onLongClick),
        ) {
            Text(text, Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
        }
    }
}

private fun copyText(ctx: Context, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("chat", text))
    Toast.makeText(ctx, tr("Đã chép", "Copied"), Toast.LENGTH_SHORT).show()
}

@Composable
private fun ChatSettingsDialog(
    apiKey: String,
    model: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    val ctx = LocalContext.current
    var key by remember { mutableStateOf(apiKey) }
    var m by remember { mutableStateOf(model) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Cài đặt Chat AI", "AI chat settings")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it.trim() },
                    label = { Text("Anthropic API key") },
                    placeholder = { Text("sk-ant-…") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    tr(
                        "Tạo key ở platform.claude.com → API keys. Key chỉ lưu trong máy này, không gửi đi đâu ngoài Anthropic. Mỗi tin nhắn tính phí vào tài khoản API của bạn.",
                        "Create a key at platform.claude.com → API keys. It's stored only on this phone and sent only to Anthropic. Messages are billed to your API account.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://platform.claude.com/settings/keys"))) }
                }) { Text(tr("Mở trang lấy key ↗", "Open key page ↗")) }
                Text(tr("Model", "Model"), style = MaterialTheme.typography.labelLarge)
                CLAUDE_MODELS.forEach { (id, name) ->
                    FilterChip(
                        selected = m == id,
                        onClick = { m = id },
                        label = {
                            Text(
                                name + when (id) {
                                    "claude-opus-5-5" -> tr(" · thông minh nhất", " · smartest")
                                    "claude-sonnet-5-5" -> tr(" · nhanh, rẻ hơn", " · faster, cheaper")
                                    else -> tr(" · nhanh nhất, rẻ nhất", " · fastest, cheapest")
                                },
                            )
                        },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(key, m) }) { Text(tr("Lưu", "Save")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Huỷ", "Cancel")) } },
    )
}
