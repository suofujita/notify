package vn.nhacnho.ui

import android.accounts.AccountManager
import android.app.Activity
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.nhacnho.Backup
import vn.nhacnho.Backup.lastExport
import vn.nhacnho.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Mục "Tài khoản Google & sao lưu":
 * - chọn tài khoản Google của máy (hiện tên trên app, không cần mật khẩu)
 * - dữ liệu tự sao lưu lên tài khoản Google đó (Android Auto Backup)
 * - xuất / nhập file sao lưu .zip (có thể chọn lưu thẳng lên Google Drive)
 */
@Composable
fun BackupScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var account by remember { mutableStateOf(Backup.account(ctx)) }
    var busy by remember { mutableStateOf(false) }
    var lastExport by remember { mutableStateOf(ctx.lastExport) }
    var confirmRestore by remember { mutableStateOf<android.net.Uri?>(null) }

    val chooseAccount = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val name = r.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        if (r.resultCode == Activity.RESULT_OK && !name.isNullOrBlank()) {
            Backup.setAccount(ctx, name)
            account = name
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val n = withContext(Dispatchers.IO) { runCatching { Backup.export(ctx, uri) }.getOrNull() }
            busy = false
            lastExport = ctx.lastExport
            Toast.makeText(
                ctx,
                if (n == null) tr("Không ghi được file sao lưu", "Couldn't write the backup file")
                else tr("Đã sao lưu ($n file)", "Backed up ($n files)"),
                Toast.LENGTH_LONG,
            ).show()
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmRestore = uri
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CatFace(Modifier.size(44.dp), patch = androidx.compose.ui.graphics.Color(0xFFF2B26B))
                        Column(Modifier.padding(start = 10.dp).weight(1f)) {
                            Text(tr("Tài khoản Google", "Google account"), style = MaterialTheme.typography.titleMedium)
                            Text(
                                account.ifEmpty { tr("Chưa chọn tài khoản", "No account chosen") },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Button(onClick = {
                        val i = AccountManager.newChooseAccountIntent(null, null, arrayOf("com.google"), null, null, null, null)
                        runCatching { chooseAccount.launch(i) }.onFailure {
                            Toast.makeText(ctx, tr("Máy chưa có tài khoản Google", "No Google account on this phone"), Toast.LENGTH_SHORT).show()
                        }
                    }) { Text(if (account.isEmpty()) tr("Chọn tài khoản Google", "Choose Google account") else tr("Đổi tài khoản", "Change account")) }
                    Text(
                        tr(
                            "Dữ liệu của app (nhắc nhở, ghi chú, lịch học, chi tiêu, mã QR, PDF...) được Android tự sao lưu lên tài khoản Google của máy " +
                                "(Google Drive, tối đa 25 MB, trừ file ghi âm). Khi đổi máy hoặc cài lại app và đăng nhập cùng tài khoản, dữ liệu sẽ tự về.\n" +
                                "Hãy chắc là đã bật: Cài đặt → Google → Sao lưu → \"Sao lưu bằng Google One\".",
                            "The app's data (reminders, notes, classes, expenses, QR codes, PDFs...) is backed up by Android to the phone's Google account " +
                                "(Google Drive, up to 25 MB, except recordings). After changing phones or reinstalling with the same account, it's restored automatically.\n" +
                                "Make sure it's on: Settings → Google → Backup → \"Backup by Google One\".",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            Backup.requestCloudBackup(ctx)
                            Toast.makeText(ctx, tr("Đã báo sao lưu. Android sẽ tải lên khi máy sạc + có Wi-Fi.", "Backup requested. Android uploads while charging on Wi-Fi."), Toast.LENGTH_LONG).show()
                        }) { Text(tr("☁️ Sao lưu", "☁️ Back up")) }
                        OutlinedButton(onClick = {
                            val tries = listOf(
                                Intent("com.google.android.gms.backup.ACTION_BACKUP_SETTINGS"),
                                Intent(Settings.ACTION_PRIVACY_SETTINGS),
                                Intent(Settings.ACTION_SETTINGS),
                            )
                            tries.firstOrNull { runCatching { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
                        }) { Text(tr("Cài đặt sao lưu", "Backup settings")) }
                    }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("🗂 File sao lưu", "🗂 Backup file"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        tr(
                            "Lưu toàn bộ dữ liệu thành một file .zip. Khi chọn nơi lưu, chọn \"Drive\" để cất lên Google Drive. " +
                                "Mở lại file này để khôi phục (dữ liệu hiện tại sẽ bị thay).",
                            "Save all data as one .zip file. When asked where to save, pick \"Drive\" to store it on Google Drive. " +
                                "Open the file again to restore (current data will be replaced).",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (lastExport > 0) {
                        Text(
                            tr("Lần sao lưu gần nhất: ", "Last backup: ") + SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.getDefault()).format(Date(lastExport)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            exporter.launch("NhacNho_" + SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date()) + ".zip")
                        }) { Text(tr("⬆️ Xuất file", "⬆️ Export")) }
                        OutlinedButton(onClick = { importer.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }) {
                            Text(tr("⬇️ Khôi phục", "⬇️ Restore"))
                        }
                    }
                }
            }
        }
        if (busy) CircularProgressIndicator(Modifier.align(Alignment.Center))
    }

    confirmRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            title = { Text(tr("Khôi phục dữ liệu?", "Restore data?")) },
            text = { Text(tr("Dữ liệu hiện tại sẽ được thay bằng dữ liệu trong file, rồi app tự mở lại.", "Current data will be replaced by the file's data, then the app restarts.")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = null
                    busy = true
                    scope.launch {
                        val err = withContext(Dispatchers.IO) { Backup.restore(ctx, uri) }
                        busy = false
                        if (err != null) Toast.makeText(ctx, err, Toast.LENGTH_LONG).show()
                    }
                }) { Text(tr("Khôi phục", "Restore")) }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = null }) { Text(tr("Huỷ", "Cancel")) } },
        )
    }
}
