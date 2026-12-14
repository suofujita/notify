package vn.nhacnho

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.util.UUID

/** Xử lý file đính kèm: ảnh và ghi âm, đều lưu trong bộ nhớ riêng của app. */
object Media {
    private fun dir(ctx: Context, sub: String) = File(ctx.filesDir, sub).apply { mkdirs() }

    fun newAudioFile(ctx: Context) = File(dir(ctx, "audio"), "rec_${UUID.randomUUID()}.m4a")

    @Suppress("DEPRECATION")
    fun newRecorder(ctx: Context): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(ctx) else MediaRecorder()

    /** Bắt đầu ghi vào [file]. Ném lỗi nếu không ghi được (máy không có micro...). */
    fun startRecording(recorder: MediaRecorder, file: File) {
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        recorder.setAudioEncodingBitRate(96_000)
        recorder.setAudioSamplingRate(44_100)
        recorder.setOutputFile(file.absolutePath)
        recorder.prepare()
        recorder.start()
    }

    /**
     * Chép ảnh người dùng chọn vào app: thu nhỏ tối đa 1600px, xoay đúng chiều theo EXIF,
     * lưu JPEG. Trả về đường dẫn, hoặc null nếu lỗi.
     */
    fun importImage(ctx: Context, uri: Uri): String? = try {
        val cr = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val sample = sampleSize(bounds.outWidth, bounds.outHeight, 1600)
        val raw = cr.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IllegalStateException("decode")
        val rotation = cr.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        val bmp = if (rotation == 0f) raw else
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(rotation) }, true)
        val out = File(dir(ctx, "images"), "img_${UUID.randomUUID()}.jpg")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        out.absolutePath
    } catch (e: Exception) {
        null
    }

    /** Đọc ảnh đã thu nhỏ để hiển thị (cạnh dài ≈ [maxPx]). */
    fun decodeSampled(path: String, maxPx: Int): Bitmap? {
        if (path.isEmpty() || !File(path).exists()) return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o)
        if (o.outWidth <= 0) return null
        return BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply { inSampleSize = sampleSize(o.outWidth, o.outHeight, maxPx) },
        )
    }

    private fun sampleSize(w: Int, h: Int, maxPx: Int): Int {
        var s = 1
        while (w / (s * 2) >= maxPx || h / (s * 2) >= maxPx) s *= 2
        return s
    }

    /** Chép file người dùng chọn (pdf, docx, zip...) vào app. */
    fun importDoc(ctx: Context, uri: Uri): Doc? = try {
        val cr = ctx.contentResolver
        var name = "file"
        var size = 0L
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                c.getString(0)?.let { name = it }
                if (!c.isNull(1)) size = c.getLong(1)
            }
        }
        val mime = cr.getType(uri)
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
            ?: "*/*"
        val safeName = name.replace(Regex("[^\\p{L}\\p{N}._ -]"), "_")
        val out = File(dir(ctx, "docs"), "${UUID.randomUUID().toString().take(8)}_$safeName")
        cr.openInputStream(uri)?.use { inp -> out.outputStream().use { inp.copyTo(it) } }
            ?: throw IllegalStateException("open")
        Doc(out.absolutePath, name, mime, if (size > 0) size else out.length())
    } catch (e: Exception) {
        null
    }

    /** File tạm cho ảnh chụp bằng camera, kèm Uri để đưa cho app Camera ghi vào. */
    fun newCameraTarget(ctx: Context): Pair<File, Uri> {
        val f = File(dir(ctx, "camera_tmp"), "cam_${UUID.randomUUID()}.jpg")
        return f to uriFor(ctx, f.absolutePath)
    }

    private fun uriFor(ctx: Context, path: String): Uri =
        FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", File(path))

    /** Mở file bằng app phù hợp trên máy (trình đọc PDF, Word...). */
    fun open(ctx: Context, path: String, mime: String) {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uriFor(ctx, path), mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            ctx.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(ctx, tr("Không có app nào mở được file này", "No app can open this file"), Toast.LENGTH_SHORT).show()
        }
    }

    /** Gửi file qua Zalo, Messenger, Drive... */
    fun share(ctx: Context, path: String, mime: String, title: String) {
        val send = Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uriFor(ctx, path))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun delete(paths: Collection<String>) {
        paths.filter { it.isNotEmpty() }.forEach { File(it).delete() }
    }

    fun durationMs(path: String): Int = try {
        val r = android.media.MediaMetadataRetriever()
        r.setDataSource(path)
        val d = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toInt() ?: 0
        r.release()
        d
    } catch (e: Exception) {
        0
    }
}

fun fileSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.0f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024))
}

fun mmss(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}
