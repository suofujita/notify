package vn.nhacnho.ui

import android.media.MediaPlayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import vn.nhacnho.tr
import vn.nhacnho.Media
import vn.nhacnho.mmss

/** Ảnh từ file trong app, giải mã ở luồng nền. */
@Composable
fun LocalImage(
    path: String,
    maxPx: Int,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val bmp by produceState<ImageBitmap?>(null, path, maxPx) {
        value = withContext(Dispatchers.IO) { Media.decodeSampled(path, maxPx)?.asImageBitmap() }
    }
    val current = bmp
    if (current != null) {
        Image(current, contentDescription = null, modifier = modifier, contentScale = contentScale)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    }
}

/** Xem ảnh toàn màn hình, chạm để đóng. */
@Composable
fun FullImageDialog(path: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().background(Color.Black).clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            LocalImage(path, 2048, Modifier.fillMaxWidth(), ContentScale.Fit)
        }
    }
}

/** Thanh nghe lại ghi âm: ▶/❚❚, kéo để tua, đổi tốc độ, (tuỳ chọn) nút xoá. */
@Composable
fun AudioPlayerRow(path: String, onDelete: (() -> Unit)? = null) {
    val duration = remember(path) { Media.durationMs(path) }
    var player by remember(path) { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember(path) { mutableStateOf(false) }
    var pos by remember(path) { mutableIntStateOf(0) }
    var dragging by remember(path) { mutableStateOf<Float?>(null) }
    var speedIdx by remember(path) { mutableIntStateOf(0) }
    val speeds = listOf(1f, 1.5f, 2f)

    fun ensurePlayer(): MediaPlayer? = player ?: try {
        MediaPlayer().apply {
            setDataSource(path)
            prepare()
            setOnCompletionListener { playing = false; pos = 0; seekTo(0) }
        }.also { player = it }
    } catch (e: Exception) {
        null
    }

    fun applySpeed(p: MediaPlayer) {
        try {
            p.playbackParams = p.playbackParams.setSpeed(speeds[speedIdx])
        } catch (e: Exception) { }
    }

    DisposableEffect(path) {
        onDispose {
            player?.release()
            player = null
        }
    }
    LaunchedEffect(playing) {
        while (playing) {
            if (dragging == null) pos = player?.currentPosition ?: 0
            delay(200)
        }
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = {
                if (playing) {
                    player?.pause()
                    playing = false
                } else {
                    ensurePlayer()?.let {
                        it.start()
                        applySpeed(it) // setSpeed sau start() thì máy cũ cũng ổn
                        playing = true
                    }
                }
            }) { Text(if (playing) "❚❚" else "▶") }
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Slider(
                    value = dragging ?: if (duration > 0) (pos.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                    onValueChange = { dragging = it },
                    onValueChangeFinished = {
                        val target = ((dragging ?: 0f) * duration).toInt()
                        ensurePlayer()?.seekTo(target)
                        pos = target
                        dragging = null
                    },
                    enabled = duration > 0,
                    modifier = Modifier.height(28.dp),
                )
                Text(
                    "${mmss(((dragging?.let { it * duration } ?: pos.toFloat())).toLong())} / ${mmss(duration.toLong())}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            TextButton(
                onClick = {
                    speedIdx = (speedIdx + 1) % speeds.size
                    player?.let { if (playing) applySpeed(it) }
                },
                contentPadding = PaddingValues(horizontal = 6.dp),
            ) { Text("${speeds[speedIdx].toString().removeSuffix(".0")}x") }
            if (onDelete != null) {
                IconButton(onClick = {
                    player?.release()
                    player = null
                    playing = false
                    onDelete()
                }) { Icon(Icons.Default.Delete, contentDescription = tr("Xoá ghi âm", "Delete recording")) }
            }
        }
    }
}
