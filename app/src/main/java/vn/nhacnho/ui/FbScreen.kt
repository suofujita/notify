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
        FbStatusCard(hasAccess, resumeTick)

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

/** Thẻ trạng thái: quyền, dịch vụ có chạy không, máy có nhận thông báo không, nút sửa + hướng dẫn. */
@Composable
private fun FbStatusCard(hasAccess: Boolean, resumeTick: Int) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    var open by rememberSaveable { mutableStateOf(false) }
    val running = remember(resumeTick, tick) { vn.nhacnho.FbListenerService.instance != null }
    val connectedAt = remember(resumeTick, tick) { FbStore.connectedAt(ctx) }
    val seenAt = remember(resumeTick, tick) { FbStore.seenAt(ctx) }
    val seenCount = remember(resumeTick, tick) { FbStore.seenCount(ctx) }
    val seenApps = remember(resumeTick, tick) { FbStore.seenPkgs(ctx).map { appLabel(ctx, it) } }
    val ok = hasAccess && running
    // Có quyền mà dịch vụ chưa chạy → thử nhờ hệ thống kết nối lại
    LaunchedEffect(hasAccess, running) { if (hasAccess && !running) FbStore.rebind(ctx) }

    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (ok) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.tertiaryContainer,
        ),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        !hasAccess -> tr("⚠ Chưa bật quyền đọc thông báo", "⚠ Notification access is off")
                        !running -> tr("⚠ Đã bật quyền nhưng dịch vụ chưa chạy", "⚠ Access on, but the listener isn't running")
                        else -> tr("✓ Đang gom thông báo", "✓ Collecting notifications")
                    },
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(if (open || !ok) "▾" else "▸")
            }
            if (open || !ok) {
                Text(
                    tr("Quyền đọc thông báo: ", "Notification access: ") + (if (hasAccess) tr("đã bật", "on") else tr("chưa bật", "off")) +
                        tr("\nDịch vụ: ", "\nListener: ") + (if (running) tr("đang chạy", "running") else tr("chưa chạy", "not running")) +
                        (if (connectedAt > 0) tr(" (kết nối lúc ", " (connected ") + fmtTime(connectedAt) + " " + fmtDate(connectedAt) + ")" else "") +
                        tr("\nThông báo máy đã nhận: ", "\nNotifications seen: ") + seenCount +
                        (if (seenAt > 0) tr(", gần nhất ", ", latest ") + fmtTime(seenAt) + " " + fmtDate(seenAt) else "") +
                        (if (seenApps.isNotEmpty()) tr("\nTừ các app: ", "\nFrom apps: ") + seenApps.joinToString(", ") else ""),
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!hasAccess) {
                        Button(onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }) {
                            Text(tr("Mở cài đặt", "Open settings"))
                        }
                    } else {
                        Button(onClick = {
                            FbStore.rebind(ctx)
                            val n = FbStore.importActive(ctx)
                            android.widget.Toast.makeText(
                                ctx,
                                if (n < 0) tr("Đã nhờ hệ thống kết nối lại, đợi vài giây rồi bấm lại", "Asked the system to reconnect; wait a few seconds and tap again")
                                else tr("Đang có $n thông báo Facebook trên máy, đã lấy vào danh sách", "$n Facebook notifications on screen, added to the list"),
                                android.widget.Toast.LENGTH_LONG,
                            ).show()
                            tick++
                        }) { Text(tr("Kiểm tra / kết nối lại", "Check / reconnect")) }
                        TextButton(onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }) {
                            Text(tr("Cài đặt", "Settings"))
                        }
                    }
                }
                Text(
                    tr(
                        "Nếu vẫn không thấy tin nhắn:\n" +
                            "• Tin nhắn Facebook gửi qua app Messenger: vào Cài đặt → Ứng dụng → Messenger → Thông báo, bật hết, và trong Messenger bật thông báo + xem trước nội dung.\n" +
                            "• Facebook/Messenger chỉ gửi thông báo khi bạn không mở Messenger/Facebook trên máy tính hay điện thoại khác cùng lúc.\n" +
                            "• Xiaomi/Oppo/Vivo: bật Tự khởi chạy (Autostart) và tắt tối ưu pin cho app Nhắc nhở, rồi bấm \"Kiểm tra / kết nối lại\".\n" +
                            "• Nếu quyền bị mờ: Cài đặt → Ứng dụng → Nhắc nhở → ⋮ → Cho phép cài đặt bị hạn chế, rồi tắt quyền đọc thông báo và bật lại.\n" +
                            "• Mục này chỉ gom thông báo đến SAU khi bật quyền (và các thông báo đang hiện trên máy).",
                        "Still no messages?\n" +
                            "• Facebook messages arrive through the Messenger app: Settings → Apps → Messenger → Notifications, turn all on; in Messenger enable notifications and previews.\n" +
                            "• Facebook/Messenger skip phone notifications while you're active on another device.\n" +
                            "• Xiaomi/Oppo/Vivo: allow Autostart and disable battery optimisation for this app, then tap \"Check / reconnect\".\n" +
                            "• If the toggle is greyed out: Settings → Apps → this app → ⋮ → Allow restricted settings, then turn access off and on.\n" +
                            "• Only notifications that arrive AFTER access is on (plus those currently shown) are collected.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun appLabel(ctx: android.content.Context, pkg: String): String = runCatching {
    val pm = ctx.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
}.getOrDefault(pkg)

/** Mở app Facebook / Messenger (nếu cài bản khác thì thử bản còn lại). */
private fun openFbApp(ctx: android.content.Context, pkg: String) {
    val pm = ctx.packageManager
    val candidates = listOf(pkg) + (if (pkg in MESSENGER_PKGS) MESSENGER_PKGS else FACEBOOK_PKGS)
    candidates.firstNotNullOfOrNull { pm.getLaunchIntentForPackage(it) }?.let {
        runCatching { ctx.startActivity(it) }
    }
}
