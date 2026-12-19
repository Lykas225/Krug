package com.nexo.family.ui.screens

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import android.content.Context
import android.graphics.*
import android.net.Uri
import android.os.Build
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.nexo.family.ui.theme.NexoColors
import java.io.File
import java.nio.ByteBuffer

/** Открывает редактор: имя файла и его содержимое. */
val LocalMediaEdit = staticCompositionLocalOf<(String, ByteArray) -> Unit> { { _, _ -> } }

/** onSave получает новый файл; второй аргумент — это фото. */
@Composable
fun MediaEditHost(onSave: (Uri, Boolean) -> Unit, content: @Composable () -> Unit) {
    var target by remember { mutableStateOf<Pair<String, ByteArray>?>(null) }
    CompositionLocalProvider(LocalMediaEdit provides { n: String, b: ByteArray -> target = n to b }, content = content)
    target?.let { (name, bytes) ->
        MediaEditor(name, bytes, onSave, onDismiss = { target = null })
    }
}

@Composable
fun MediaEditor(name: String, bytes: ByteArray, onSave: (Uri, Boolean) -> Unit, onDismiss: () -> Unit) {
    com.nexo.family.ui.components.FullScreenDialog(onDismiss) {
        // как в привычных редакторах: всегда тёмный фон
        MaterialTheme(colorScheme = darkColorScheme()) {
            Surface(Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color.Black) {
                Column(Modifier.padding(horizontal = 10.dp)) {
                    if (isGalleryVideo(name)) VideoEditor(bytes, onSave, onDismiss)
                    else PhotoEditor(bytes, onSave, onDismiss)
                }
            }
        }
    }
}

private fun decode(bytes: ByteArray): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val big = maxOf(info.size.width, info.size.height)
            if (big > 2048) d.setTargetSize(info.size.width * 2048 / big, info.size.height * 2048 / big)
        }
    } else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}.getOrNull()

private fun paint(filter: Int, brightness: Float, contrast: Float): Paint {
    val m = ColorMatrix()
    if (filter == 1) m.setSaturation(0f)
    if (filter == 2) { m.setSaturation(0f); m.postConcat(ColorMatrix().apply { setScale(1.1f, 0.95f, 0.75f, 1f) }) }
    if (filter == 3) m.setScale(1.12f, 1f, 0.86f, 1f)
    val shift = 128f * (1 - contrast) + brightness
    m.postConcat(ColorMatrix(floatArrayOf(
        contrast, 0f, 0f, 0f, shift, 0f, contrast, 0f, 0f, shift,
        0f, 0f, contrast, 0f, shift, 0f, 0f, 0f, 1f, 0f
    )))
    return Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(m) }
}

private data class Line(val points: List<PointF>, val color: Int, val width: Float)

private fun drawMarks(canvas: android.graphics.Canvas, w: Int, h: Int, lines: List<Line>, text: String, at: PointF, color: Int) {
    val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    lines.forEach { line ->
        pen.color = line.color
        pen.strokeWidth = maxOf(w, h) * line.width
        val path = Path()
        line.points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
        canvas.drawPath(path, pen)
    }
    if (text.isNotBlank()) {
        val t = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = w / 12f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            setShadowLayer(8f, 0f, 2f, android.graphics.Color.BLACK)
        }
        canvas.drawText(text, at.x * w, at.y * h, t)
    }
}

private val inks = listOf(0xFFFF3B30, 0xFFFFCC00, 0xFF34C759, 0xFF0A84FF, 0xFFFFFFFF, 0xFF000000).map { it.toInt() }

@Composable
private fun ColumnScope.PhotoEditor(bytes: ByteArray, onSave: (Uri, Boolean) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val original = remember { decode(bytes) }
    if (original == null) {
        Text("Не удалось открыть фото")
        TextButton(onClick = onDismiss) { Text("Закрыть") }
        return
    }
    var image by remember { mutableStateOf<Bitmap>(original) }
    var tab by remember { mutableStateOf(0) }
    var crop by remember { mutableStateOf(RectF(0f, 0f, 1f, 1f)) }
    var filter by remember { mutableStateOf(0) }
    var brightness by remember { mutableStateOf(0f) }
    var contrast by remember { mutableStateOf(1f) }
    var lines by remember { mutableStateOf(listOf<Line>()) }
    var ink by remember { mutableStateOf(inks[0]) }
    var width by remember { mutableStateOf(0.008f) }
    var text by remember { mutableStateOf("") }
    var textAt by remember { mutableStateOf(PointF(0.5f, 0.85f)) }

    fun reset() {
        image = original
        crop = RectF(0f, 0f, 1f, 1f)
        filter = 0
        brightness = 0f
        contrast = 1f
        lines = emptyList()
        text = ""
    }
    fun transform(rotate: Float, flip: Boolean) {
        val m = Matrix().apply { postRotate(rotate); if (flip) postScale(-1f, 1f) }
        image = Bitmap.createBitmap(image, 0, 0, image.width, image.height, m, true)
        crop = RectF(0f, 0f, 1f, 1f)
        lines = emptyList()
    }
    /** Рамка с заданным соотношением сторон по центру. */
    fun aspect(ratio: Float) {
        val own = image.width.toFloat() / image.height
        val w = if (ratio < own) ratio / own else 1f
        val h = if (ratio < own) 1f else own / ratio
        crop = RectF((1 - w) / 2, (1 - h) / 2, (1 + w) / 2, (1 + h) / 2)
    }
    fun save() {
        runCatching {
            val full = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(full)
            c.drawBitmap(image, 0f, 0f, paint(filter, brightness, contrast))
            drawMarks(c, image.width, image.height, lines, text, textAt, ink)
            val x = (crop.left * image.width).toInt()
            val y = (crop.top * image.height).toInt()
            val cut = Bitmap.createBitmap(
                full, x, y,
                (crop.width() * image.width).toInt().coerceIn(1, image.width - x),
                (crop.height() * image.height).toInt().coerceIn(1, image.height - y)
            )
            val file = File(context.cacheDir, "edit_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { cut.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            onSave(Uri.fromFile(file), true)
            onDismiss()
        }.onFailure { Toast.makeText(context, "Не удалось сохранить фото", Toast.LENGTH_LONG).show() }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = onDismiss) { Text("Отмена") }
        TextButton(onClick = { reset() }) { Text("Сброс") }
        TextButton(onClick = { save() }) { Text("Готово") }
    }
    Canvas(
        Modifier.weight(1f).fillMaxWidth().padding(8.dp).pointerInput(image, tab) {
            fun point(x: Float, y: Float): PointF {
                val k = minOf(size.width / image.width.toFloat(), size.height / image.height.toFloat())
                return PointF((x - (size.width - image.width * k) / 2) / k, (y - (size.height - image.height * k) / 2) / k)
            }
            var corner = 0
            detectDragGestures(onDragStart = { start ->
                val p = point(start.x, start.y)
                if (tab == 3) lines = lines + Line(listOf(p), ink, width)
                if (tab == 0) {
                    val right = p.x / image.width > crop.centerX()
                    val bottom = p.y / image.height > crop.centerY()
                    corner = (if (right) 1 else 0) + (if (bottom) 2 else 0)
                }
            }) { change, _ ->
                val p = point(change.position.x, change.position.y)
                val fx = (p.x / image.width).coerceIn(0f, 1f)
                val fy = (p.y / image.height).coerceIn(0f, 1f)
                when (tab) {
                    0 -> crop = RectF(crop).apply {
                        if (corner % 2 == 1) right = maxOf(fx, left + 0.1f) else left = minOf(fx, right - 0.1f)
                        if (corner >= 2) bottom = maxOf(fy, top + 0.1f) else top = minOf(fy, bottom - 0.1f)
                    }
                    3 -> if (lines.isNotEmpty()) lines = lines.dropLast(1) + lines.last().copy(points = lines.last().points + p)
                    4 -> textAt = PointF(fx, fy)
                }
            }
        }
    ) {
        val k = minOf(size.width / image.width, size.height / image.height)
        drawIntoCanvas {
            val c = it.nativeCanvas
            c.save()
            c.translate((size.width - image.width * k) / 2, (size.height - image.height * k) / 2)
            c.scale(k, k)
            c.drawBitmap(image, 0f, 0f, paint(filter, brightness, contrast))
            drawMarks(c, image.width, image.height, lines, text, textAt, ink)
            val w = image.width.toFloat()
            val h = image.height.toFloat()
            val r = RectF(crop.left * w, crop.top * h, crop.right * w, crop.bottom * h)
            val shade = Paint().apply { color = 0xAA000000.toInt() }
            c.drawRect(0f, 0f, w, r.top, shade)
            c.drawRect(0f, r.bottom, w, h, shade)
            c.drawRect(0f, r.top, r.left, r.bottom, shade)
            c.drawRect(r.right, r.top, w, r.bottom, shade)
            if (tab == 0) {
                val pen = Paint().apply { style = Paint.Style.STROKE; color = android.graphics.Color.WHITE; strokeWidth = 2f / k }
                c.drawRect(r, pen)
                for (i in 1..2) {
                    c.drawLine(r.left + r.width() * i / 3, r.top, r.left + r.width() * i / 3, r.bottom, pen)
                    c.drawLine(r.left, r.top + r.height() * i / 3, r.right, r.top + r.height() * i / 3, pen)
                }
                val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
                listOf(r.left to r.top, r.right to r.top, r.left to r.bottom, r.right to r.bottom)
                    .forEach { (x, y) -> c.drawCircle(x, y, 12f / k, dot) }
            }
            c.restore()
        }
    }
    Column(Modifier.fillMaxWidth().height(130.dp), verticalArrangement = Arrangement.Center) {
        val scroll = Modifier.horizontalScroll(rememberScrollState())
        val gap = Arrangement.spacedBy(8.dp)
        when (tab) {
            0 -> Row(scroll, gap) {
                AssistChip(onClick = { transform(90f, false) }, label = { Text("Повернуть") })
                AssistChip(onClick = { transform(0f, true) }, label = { Text("Отразить") })
                AssistChip(onClick = { crop = RectF(0f, 0f, 1f, 1f) }, label = { Text("Всё фото") })
                listOf("1:1" to 1f, "4:3" to 4f / 3, "3:4" to 0.75f, "16:9" to 16f / 9).forEach { (label, ratio) ->
                    AssistChip(onClick = { aspect(ratio) }, label = { Text(label) })
                }
            }
            1 -> Row(scroll, gap) {
                listOf("Оригинал", "Ч/б", "Сепия", "Тепло").forEachIndexed { i, label ->
                    FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(label) })
                }
            }
            2 -> {
                Text("Яркость")
                Slider(brightness, { brightness = it }, valueRange = -80f..80f)
                Text("Контраст")
                Slider(contrast, { contrast = it }, valueRange = 0.5f..1.6f)
            }
            3 -> {
                Row(scroll, gap, Alignment.CenterVertically) {
                    inks.forEach { value ->
                        Box(
                            Modifier.size(if (ink == value) 36.dp else 28.dp)
                                .background(androidx.compose.ui.graphics.Color(value), CircleShape)
                                .border(1.dp, androidx.compose.ui.graphics.Color.Gray, CircleShape)
                                .clickable { ink = value }
                        )
                    }
                    TextButton(onClick = { lines = lines.dropLast(1) }) { Text("Назад") }
                }
                Slider(width, { width = it }, valueRange = 0.003f..0.03f)
            }
            else -> {
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Текст") })
                Text("Перетащите текст пальцем по фото", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    ScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp) {
        listOf("Обрезка", "Фильтры", "Свет", "Кисть", "Текст").forEachIndexed { i, label ->
            Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label, maxLines = 1) })
        }
    }
}

@Composable
private fun EditorButtons(busy: Boolean, onDismiss: () -> Unit, onSave: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onDismiss) { Text("Отмена") }
        if (busy) CircularProgressIndicator(Modifier.size(24.dp))
        Button(onClick = onSave, enabled = !busy) { Text("Сохранить копию") }
    }
}

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
private fun export(
    context: Context, source: File, startMs: Long, endMs: Long, mute: Boolean,
    degrees: Float, gray: Boolean, done: (File?) -> Unit
): Transformer {
    val out = File(context.cacheDir, "edit_${System.currentTimeMillis()}.mp4")
    val item = MediaItem.Builder().setUri(Uri.fromFile(source)).setClippingConfiguration(
        MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs).setEndPositionMs(endMs).build()
    ).build()
    val effects = buildList<androidx.media3.common.Effect> {
        if (degrees != 0f) add(ScaleAndRotateTransformation.Builder().setRotationDegrees(degrees).build())
        if (gray) add(RgbFilter.createGrayscaleFilter())
    }
    val transformer = Transformer.Builder(context).addListener(object : Transformer.Listener {
        override fun onCompleted(composition: Composition, exportResult: ExportResult) = done(out)
        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) = done(null)
    }).build()
    transformer.start(EditedMediaItem.Builder(item).setRemoveAudio(mute).setEffects(Effects(emptyList(), effects)).build(), out.absolutePath)
    return transformer
}

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
@Composable
private fun ColumnScope.VideoEditor(bytes: ByteArray, onSave: (Uri, Boolean) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val source = remember { File(context.cacheDir, "edit_source.mp4").apply { writeBytes(bytes) } }
    var duration by remember { mutableStateOf(0) }
    var range by remember { mutableStateOf(0f..1f) }
    var mute by remember { mutableStateOf(false) }
    var gray by remember { mutableStateOf(false) }
    var turns by remember { mutableStateOf(0) }
    var job by remember { mutableStateOf<Transformer?>(null) }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    AndroidView(modifier = Modifier.weight(1f).fillMaxWidth(), factory = { ctx ->
        VideoView(ctx).apply {
            setMediaController(MediaController(ctx).also { it.setAnchorView(this) })
            setOnPreparedListener { duration = it.duration; seekTo(1) }
            setVideoPath(source.absolutePath)
        }
    })
    fun time(part: Float) = (part * duration / 1000).toInt().let { "%d:%02d".format(it / 60, it % 60) }
    Text("Обрезка: ${time(range.start)} – ${time(range.endInclusive)}")
    RangeSlider(range, { if (it.endInclusive - it.start > 0.02f) range = it })
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = mute, onClick = { mute = !mute }, label = { Text("Без звука") })
        FilterChip(selected = gray, onClick = { gray = !gray }, label = { Text("Ч/б") })
        AssistChip(onClick = { turns = (turns + 1) % 4 }, label = { Text("Поворот ${turns * 90}°") })
    }
    Text("Поворот и фильтр видны в сохранённой копии", style = MaterialTheme.typography.bodySmall)
    EditorButtons(busy = job != null, onDismiss = onDismiss) {
        if (duration > 0) runCatching {
            job = export(
                context, source, (range.start * duration).toLong(), (range.endInclusive * duration).toLong(),
                mute, (360 - turns * 90) % 360f, gray
            ) { file ->
                job = null
                if (file != null) {
                    onSave(Uri.fromFile(file), false)
                    onDismiss()
                } else Toast.makeText(context, "Не удалось обработать видео", Toast.LENGTH_LONG).show()
            }
        }.onFailure { Toast.makeText(context, "Не удалось обработать видео", Toast.LENGTH_LONG).show() }
    }
}
