package vn.nhacnho.ui

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.nhacnho.FACEBOOK_PKGS
import vn.nhacnho.FbApp
import vn.nhacnho.FbNotif
import vn.nhacnho.FbStore
import vn.nhacnho.MESSENGER_PKGS
import vn.nhacnho.dayKey
import vn.nhacnho.dayToMillis
import vn.nhacnho.tr

/** Mục "Thông báo Facebook": gom thông báo Facebook / Messenger gửi tới máy vào một danh sách. */
@Composable
fun FbScreen(resumeTick: Int) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { FbStore.load(ctx) }
    val all by FbStore.list.collectAsState()
    val hasAccess = remember(resumeTick) { FbStore.hasAccess(ctx) }
    var filter by rememberSaveable { mutableStateOf<String?>(null) } // null = tất cả, hoặc tên FbApp
    var confirmClear by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<FbNotif?>(null) }

    // Rời mục này → coi như đã đọc hết
    DisposableEffect(Unit) { onDispose { FbStore.markAllRead(ctx) } }

    val list = all.filter { filter == null || it.app.name == filter }.sortedByDescending { it.time }

    Column(Modifier.fillMaxSize()) {
        if (!hasAccess) {
            Card(
                Modifier.fillMaxWidth().padding(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Cho phép đọc thông báo", "Allow notification access"), fontWeight = FontWeight.SemiBold)
                    Text(
                        tr(
                            "Để gom thông báo Facebook và Messenger, bật \"Quyền truy cập thông báo\" cho app Nhắc nhở. " +
                                "App chỉ lưu thông báo của Facebook/Messenger, trên máy này.",
                            "To collect Facebook and Messenger notifications, turn on \"Notification access\" for this app. " +
                                "Only Facebook/Messenger notifications are kept, on this phone.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = {
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                    }) { Text(tr("Mở cài đặt", "Open settings")) }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text(tr("Tất cả", "All") + " (${all.size})") })
            FbApp.entries.forEach { a ->
                val n = all.count { it.app == a }
                FilterChip(selected = filter == a.name, onClick = { filter = a.name }, label = { Text("${a.emoji} ${a.label} ($n)") })
            }
            Spacer(Modifier.weight(1f))
            if (list.isNotEmpty()) TextButton(onClick = { confirmClear = true }) { Text(tr("Xoá", "Clear")) }
        }
        HorizontalDivider()

        if (list.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                SectionIcon(Section.FB, 110.dp)
                Spacer(Modifier.size(12.dp))
                Text(
                    tr(
                        "Chưa có thông báo nào.\nThông báo mới từ Facebook và Messenger sẽ hiện ở đây.",
                        "No notifications yet.\nNew Facebook and Messenger notifications will show up here.",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            // Nhóm theo ngày
            val byDay = list.groupBy { dayKey(it.time) }
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                byDay.forEach { (day, items) ->
                    item(key = "d$day") {
                        Text(
                            fmtDate(dayToMillis(day)) + " · ${items.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                        )
                    }
                    items(items, key = { it.id }) { n -> FbRow(n) { viewing = n } }
                }
            }
        }
    }

    viewing?.let { n ->
        AlertDialog(
            onDismissRequest = { viewing = null },
            title = { Text("${n.app.emoji} ${n.title.ifBlank { n.app.label }}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(fmtDate(n.time) + " · " + fmtTime(n.time), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.size(8.dp))
                    Text(n.text)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    openFbApp(ctx, n.pkg)
                    viewing = null
                }) { Text(tr("Mở ", "Open ") + n.app.label) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { FbStore.delete(ctx, n.id); viewing = null }) { Text(tr("Xoá", "Delete")) }
                    TextButton(onClick = { viewing = null }) { Text(tr("Đóng", "Close")) }
                }
            },
        )
    }

    if (confirmClear) {
        val app = filter?.let { FbApp.valueOf(it) }
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = {
                Text(
                    if (app == null) tr("Xoá tất cả thông báo đã gom?", "Clear all collected notifications?")
                    else tr("Xoá thông báo ${app.label}?", "Clear ${app.label} notifications?"),
                )
            },
            confirmButton = {
                TextButton(onClick = { FbStore.clear(ctx, app); confirmClear = false }) { Text(tr("Xoá", "Clear")) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(tr("Huỷ", "Cancel")) } },
        )
    }
}

@Composable
private fun FbRow(n: FbNotif, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = if (n.read) CardDefaults.cardColors() else
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Text(n.app.emoji, Modifier.padding(end = 10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        n.title.ifBlank { n.app.label },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (n.read) FontWeight.Normal else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(fmtTime(n.time), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (n.text.isNotBlank()) {
                    Text(n.text, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Mở app Facebook / Messenger (nếu cài bản khác thì thử bản còn lại). */
private fun openFbApp(ctx: android.content.Context, pkg: String) {
    val pm = ctx.packageManager
    val candidates = listOf(pkg) + (if (pkg in MESSENGER_PKGS) MESSENGER_PKGS else FACEBOOK_PKGS)
    candidates.firstNotNullOfOrNull { pm.getLaunchIntentForPackage(it) }?.let {
        runCatching { ctx.startActivity(it) }
    }
}
