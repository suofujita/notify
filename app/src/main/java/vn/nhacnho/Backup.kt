package vn.nhacnho

import android.app.backup.BackupManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Sao lưu dữ liệu:
 * 1. Tự động: Android Auto Backup lưu dữ liệu app vào tài khoản Google của máy (xem res/xml/backup_rules.xml).
 * 2. Thủ công: xuất / nhập một file .zip (chọn lưu lên Google Drive, Zalo, máy tính...).
 *
 * File .zip gồm thư mục shared_prefs (mọi danh sách, cài đặt) và files (ảnh, ghi âm, PDF...).
 */
object Backup {
    private val SKIP_DIRS = setOf("camera_tmp", "pdf_export", "backup_tmp", "qr_share")
    private const val MARK = "nhacnho_backup.txt"

    /** Tài khoản Google người dùng đã chọn (chỉ để hiển thị, không cần mật khẩu). */
    fun account(ctx: Context): String = prefs(ctx).getString("google_account", "").orEmpty()
    fun setAccount(ctx: Context, email: String) {
        prefs(ctx).edit().putString("google_account", email).apply()
        requestCloudBackup(ctx)
    }

    var Context.lastExport: Long
        get() = prefs(this).getLong("last_export", 0L)
        set(v) = prefs(this).edit().putLong("last_export", v).apply()

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("account", Context.MODE_PRIVATE)

    /** Báo Android có dữ liệu mới cần sao lưu lên Google (hệ thống tự chọn lúc sạc + có Wi-Fi). */
    fun requestCloudBackup(ctx: Context) {
        runCatching { BackupManager(ctx).dataChanged() }
    }

    /** Ghi toàn bộ dữ liệu ra [out]. Trả về số file đã ghi. */
    fun export(ctx: Context, out: Uri): Int {
        val dataDir = ctx.filesDir.parentFile ?: throw IllegalStateException("no data dir")
        var n = 0
        ctx.contentResolver.openOutputStream(out, "w")?.use { os ->
            ZipOutputStream(os.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(MARK))
                zip.write("NhacNho backup ${System.currentTimeMillis()}".toByteArray())
                zip.closeEntry()
                fun add(f: File, name: String) {
                    if (f.isDirectory) {
                        if (f.name in SKIP_DIRS) return
                        f.listFiles()?.forEach { add(it, "$name/${it.name}") }
                    } else if (f.isFile) {
                        zip.putNextEntry(ZipEntry(name))
                        f.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                        n++
                    }
                }
                add(File(dataDir, "shared_prefs"), "shared_prefs")
                add(ctx.filesDir, "files")
            }
        } ?: throw IllegalStateException("open")
        ctx.lastExport = System.currentTimeMillis()
        return n
    }

    /**
     * Khôi phục từ file .zip: chép đè dữ liệu hiện tại rồi khởi động lại app.
     * Trả về thông báo lỗi, hoặc null nếu xong (app sẽ tự mở lại).
     */
    fun restore(ctx: Context, src: Uri): String? {
        val dataDir = ctx.filesDir.parentFile ?: return "no data dir"
        val tmp = File(ctx.cacheDir, "restore_tmp").apply { deleteRecursively(); mkdirs() }
        var valid = false
        try {
            ctx.contentResolver.openInputStream(src)?.use { ins ->
                ZipInputStream(ins.buffered()).use { zip ->
                    while (true) {
                        val e = zip.nextEntry ?: break
                        val name = e.name
                        if (name == MARK) valid = true
                        // Chỉ nhận 2 thư mục này, chặn đường dẫn kiểu "../" (zip slip)
                        if (e.isDirectory || name.contains("..") || !(name.startsWith("shared_prefs/") || name.startsWith("files/"))) continue
                        val f = File(tmp, name)
                        if (!f.canonicalPath.startsWith(tmp.canonicalPath + File.separator)) continue
                        f.parentFile?.mkdirs()
                        f.outputStream().use { zip.copyTo(it) }
                    }
                }
            } ?: return tr("Không mở được file.", "Couldn't open the file.")
        } catch (e: Exception) {
            tmp.deleteRecursively()
            return tr("File sao lưu bị hỏng.", "The backup file is damaged.")
        }
        if (!valid) {
            tmp.deleteRecursively()
            return tr("Đây không phải file sao lưu của app Nhắc nhở.", "This isn't a NhacNho backup file.")
        }
        // Chép đè
        File(tmp, "shared_prefs").listFiles()?.forEach { f ->
            f.copyTo(File(File(dataDir, "shared_prefs").apply { mkdirs() }, f.name), overwrite = true)
        }
        File(tmp, "files").takeIf { it.exists() }?.copyRecursively(ctx.filesDir, overwrite = true)
        tmp.deleteRecursively()
        // Khởi động lại để đọc dữ liệu mới (dữ liệu đang nằm trong bộ nhớ sẽ bị bỏ)
        ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.let {
            ctx.startActivity(Intent.makeRestartActivityTask(it.component))
        }
        Runtime.getRuntime().exit(0)
        return null
    }
}
