package com.nexo.family.ui.screens

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nexo.family.ui.theme.NexoColors
import java.io.File
import kotlinx.coroutines.delay

val LocalMediaLoader = staticCompositionLocalOf<(String) -> Unit> { {} }

private val videoTypes = setOf("mp4", "mov", "mkv", "webm", "3gp", "m4v")
private val audioTypes = setOf("mp3", "m4a", "ogg", "oga", "wav", "aac", "flac", "opus", "amr")

private fun extension(name: String?) = name.orEmpty().substringAfterLast('.', "").lowercase()

fun isPlayable(name: String?) = extension(name).let { it in videoTypes || it in audioTypes }

/** Одновременно звучит только одно вложение. */
private var active: MediaPlayer? = null

/** Видео и аудио прямо в чате: файл скачивается по первому нажатию. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaAttachment(id: String, path: String?, name: String, bytes: ByteArray?, onLongPress: () -> Unit) {
    val context = LocalContext.current
    val load = LocalMediaLoader.current
    val video = extension(name) in videoTypes
    val player = remember(id) { MediaPlayer() }
    var wanted by remember(id) { mutableStateOf(false) }
    var ready by remember(id) { mutableStateOf(false) }
    var playing by remember(id) { mutableStateOf(false) }
    var position by remember(id) { mutableStateOf(0) }
    var duration by remember(id) { mutableStateOf(0) }
    var ratio by remember(id) { mutableStateOf(4f / 3f) }
    var surface by remember(id) { mutableStateOf<Surface?>(null) }

    DisposableEffect(id) {
        onDispose {
            if (active === player) active = null
            player.release()
        }
    }

    fun start() {
        runCatching {
            active?.takeIf { it !== player }?.let { other -> runCatching { other.pause() } }
            active = player
            player.start()
            playing = true
        }
    }

    // Готовим плеер, когда файл скачан (для видео — когда готова и поверхность)
    LaunchedEffect(bytes != null, wanted, surface) {
        if (bytes == null || !wanted || (video && surface == null)) return@LaunchedEffect
        runCatching {
            val file = File(context.cacheDir, "media_$id.${extension(name)}")
            if (file.length() != bytes.size.toLong()) file.writeBytes(bytes)
            ready = false
            player.reset()
            player.setDataSource(file.absolutePath)
            if (video) player.setSurface(surface)
            player.setOnPreparedListener {
                duration = it.duration
                if (it.videoWidth > 0 && it.videoHeight > 0) ratio = it.videoWidth.toFloat() / it.videoHeight
                ready = true
                start()
            }
            player.setOnCompletionListener { playing = false }
            player.prepareAsync()
        }.onFailure {
            Toast.makeText(context, "Не удалось воспроизвести", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(playing) {
        while (playing) {
            runCatching {
                position = player.currentPosition
                if (!player.isPlaying) playing = false // остановлен другим плеером
            }
            delay(250)
        }
    }

    fun toggle() {
        if (ready) {
            if (playing) {
                player.pause()
                playing = false
            } else start()
        } else {
            wanted = true
            if (bytes == null) path?.let(load)
        }
    }

    fun time(ms: Int) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

    Column(Modifier.width(250.dp)) {
        if (video) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio.coerceIn(0.6f, 1.8f))
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
                    .combinedClickable(onClick = { toggle() }, onLongClick = onLongPress),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(modifier = Modifier.fillMaxSize(), factory = { ctx ->
                    TextureView(ctx).apply {
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                surface = Surface(st)
                            }
                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                surface = null
                                ready = false
                                playing = false
                                return true
                            }
                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                        }
                    }
                })
                if (wanted && !ready) CircularProgressIndicator(color = Color.White)
                else if (!playing) Icon(Icons.Rounded.PlayArrow, "Смотреть", Modifier.size(56.dp), tint = Color.White)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { toggle() }) {
                if (wanted && !ready) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else Icon(
                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (playing) "Пауза" else "Воспроизвести",
                    tint = NexoColors.TextPrimary
                )
            }
            Slider(
                value = if (duration > 0) position.toFloat() / duration else 0f,
                onValueChange = {
                    position = (it * duration).toInt()
                    if (ready) player.seekTo(position)
                },
                enabled = ready,
                modifier = Modifier.weight(1f)
            )
            Text(time(if (playing || position > 0) position else duration), color = NexoColors.TextSecondary, fontSize = 11.sp)
        }
        Text(name, color = NexoColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
