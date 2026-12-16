package com.nexo.family.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File
import kotlinx.coroutines.delay

/** Запись видео-кружочка с фронтальной камеры, до 60 секунд. */
@SuppressLint("MissingPermission")
@Composable
fun CircleRecorderDialog(onSend: (Uri) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val needed = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
    var granted by remember {
        mutableStateOf(needed.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED })
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.all { it }) granted = true else onDismiss()
    }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(needed) }
    if (!granted) return

    val preview = remember {
        PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
    }
    var recording by remember { mutableStateOf<Recording?>(null) }
    val send = remember { booleanArrayOf(false) }
    var seconds by remember { mutableStateOf(0) }

    DisposableEffect(Unit) {
        var disposed = false
        var provider: ProcessCameraProvider? = null
        val main = ContextCompat.getMainExecutor(context)
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (disposed) return@addListener
            try {
                val p = future.get()
                provider = p
                val view = Preview.Builder().build()
                view.setSurfaceProvider(preview.surfaceProvider)
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.SD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
                    .setTargetVideoEncodingBitRate(1_000_000)
                    .build()
                val capture = VideoCapture.withOutput(recorder)
                p.unbindAll()
                p.bindToLifecycle(context as LifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, view, capture)
                val file = File(context.cacheDir, "circle_${System.currentTimeMillis()}.mp4")
                recording = capture.output
                    .prepareRecording(context, FileOutputOptions.Builder(file).build())
                    .withAudioEnabled()
                    .start(main) { event ->
                        if (event is VideoRecordEvent.Finalize) {
                            if (send[0] && file.length() > 0) onSend(Uri.fromFile(file)) else file.delete()
                            onDismiss()
                        }
                    }
            } catch (_: Exception) {
                Toast.makeText(context, "Не удалось открыть камеру", Toast.LENGTH_LONG).show()
                onDismiss()
            }
        }, main)
        onDispose {
            disposed = true
            recording?.stop()
            provider?.unbindAll()
        }
    }

    fun finish(doSend: Boolean) {
        send[0] = doSend
        recording?.stop() ?: onDismiss()
    }
    LaunchedEffect(recording) {
        if (recording == null) return@LaunchedEffect
        while (seconds < 60) { delay(1000); seconds++ }
        finish(true)
    }

    Dialog(onDismissRequest = { finish(false) }) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            AndroidView(factory = { preview }, modifier = Modifier.size(280.dp).clip(CircleShape))
            Text("%d:%02d".format(seconds / 60, seconds % 60), color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FilledTonalButton(onClick = { finish(false) }) { Text("Отмена") }
                Button(onClick = { finish(true) }, enabled = seconds >= 1) { Text("Отправить") }
            }
        }
    }
}

/** Круглый плеер: тап — пуск и пауза, долгое нажатие — меню сообщения. */
@Composable
fun CircleVideoPlayer(bytes: ByteArray?, id: String, onLongPress: () -> Unit) {
    val context = LocalContext.current
    val player = remember(id) { MediaPlayer() }
    var ready by remember(id) { mutableStateOf(false) }
    var playing by remember(id) { mutableStateOf(false) }
    val longPress by rememberUpdatedState(onLongPress)
    DisposableEffect(id) { onDispose { player.release() } }

    Box(
        Modifier.size(200.dp).clip(CircleShape).background(Color.Black)
            .pointerInput(id) {
                detectTapGestures(
                    onLongPress = { longPress() },
                    onTap = {
                        if (ready) {
                            if (playing) player.pause() else player.start()
                            playing = !playing
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (bytes == null) {
            CircularProgressIndicator(color = Color.White)
        } else {
            AndroidView(modifier = Modifier.fillMaxSize(), factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                            try {
                                val file = File(context.cacheDir, "play_$id.mp4")
                                file.writeBytes(bytes)
                                player.reset()
                                player.setDataSource(file.absolutePath)
                                player.setSurface(Surface(st))
                                player.setOnPreparedListener {
                                    val vw = it.videoWidth.toFloat()
                                    val vh = it.videoHeight.toFloat()
                                    if (vw > 0 && vh > 0) setTransform(Matrix().apply {
                                        setScale(maxOf(1f, vw / vh), maxOf(1f, vh / vw), w / 2f, h / 2f)
                                    })
                                    it.seekTo(1)
                                    ready = true
                                }
                                player.setOnCompletionListener { playing = false }
                                player.prepareAsync()
                            } catch (_: Exception) {
                                ready = false
                            }
                        }
                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            ready = false
                            playing = false
                            runCatching { player.reset() }
                            return true
                        }
                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                    }
                }
            })
            if (!playing) Icon(Icons.Rounded.PlayArrow, "Воспроизвести", Modifier.size(48.dp), tint = Color.White)
        }
    }
}
