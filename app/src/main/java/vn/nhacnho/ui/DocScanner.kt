package vn.nhacnho.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.nhacnho.PdfImport
import vn.nhacnho.PdfStore
import vn.nhacnho.tr
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Scan tài liệu giấy bằng trình scan của Google (ML Kit, chạy qua Google Play Services, không cần quyền camera):
 * tự nhận khung giấy, cắt thẳng, lọc màu, chụp nhiều trang → lưu thành PDF trong mục "Đọc PDF".
 * Trả về hàm để mở trình scan.
 */
@Composable
fun rememberDocScanner(onResult: (PdfImport) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        if (res.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val pdf = GmsDocumentScanningResult.fromActivityResultIntent(res.data)?.pdf ?: return@rememberLauncherForActivityResult
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                try {
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    val dir = File(ctx.filesDir, "docs").apply { mkdirs() }
                    val out = File(dir, "scan_$stamp.pdf")
                    ctx.contentResolver.openInputStream(pdf.uri)?.use { inp -> out.outputStream().use { inp.copyTo(it) } }
                    PdfStore.get(ctx).addLocal(out, tr("Scan $stamp.pdf", "Scan $stamp.pdf"))
                } catch (e: Exception) {
                    PdfImport.Failed(tr("Không lưu được bản scan.", "Couldn't save the scan."))
                }
            }
            onResult(r)
        }
    }
    return {
        val act = ctx.findAct()
        if (act == null) {
            Toast.makeText(ctx, tr("Không mở được trình scan", "Couldn't open the scanner"), Toast.LENGTH_SHORT).show()
        } else {
            val options = GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setPageLimit(60)
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .build()
            GmsDocumentScanning.getClient(options).getStartScanIntent(act)
                .addOnSuccessListener { sender -> launcher.launch(IntentSenderRequest.Builder(sender).build()) }
                .addOnFailureListener {
                    Toast.makeText(
                        ctx,
                        tr(
                            "Máy chưa có trình scan của Google. Hãy cập nhật Google Play Services rồi thử lại.",
                            "Google's scanner isn't available. Update Google Play Services and try again.",
                        ),
                        Toast.LENGTH_LONG,
                    ).show()
                }
        }
    }
}

private tailrec fun Context.findAct(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findAct()
    else -> null
}
