package com.nexo.family.ui.screens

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
import androidx.compose.foundation.verticalScroll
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
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = NexoColors.DeepNavy) {
            Column(Modifier.systemBarsPadding().padding(10.dp)) {
                if (isGalleryVideo(name)) VideoEditor(bytes, onSave, onDismiss)
                else PhotoEditor(bytes, onSave, onDismiss)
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

private fun paintOver(
    canvas: android.graphics.Canvas, w: Int, h: Int,
    strokes: List<List<PointF>>, text: String,
    textPosition: PointF = PointF(w / 2f, h * 0.88f),
    sticker: String = "",
    stickerPosition: PointF = PointF(w * 0.82f, h * 0.18f)
) {
    val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.RED
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = maxOf(w, h) / 120f
    }
    strokes.forEach { line -> line.zipWithNext { a, b -> canvas.drawLine(a.x, a.y, b.x, b.y, pen) } }
    if (text.isNotBlank()) {
        val t = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = w / 14f
            textAlign = Paint.Align.CENTER
            setShadowLayer(8f, 0f, 2f, android.graphics.Color.BLACK)
        }
        canvas.drawText(text, textPosition.x, textPosition.y, t)
    }
    if (sticker.isNotBlank()) {
        val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = w / 9f
            textAlign = Paint.Align.CENTER
            setShadowLayer(10f, 0f, 3f, android.graphics.Color.BLACK)
        }
        canvas.drawText(sticker, stickerPosition.x, stickerPosition.y, mark)
    }
}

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
    var filter by remember { mutableStateOf(0) }
    var brightness by remember { mutableStateOf(0f) }
    var contrast by remember { mutableStateOf(1f) }
    var text by remember { mutableStateOf("") }
    var cropX by remember { mutableStateOf(0f..1f) }
    var cropY by remember { mutableStateOf(0f..1f) }
    var strokes by remember { mutableStateOf(listOf<List<PointF>>()) }
    var drawingEnabled by remember { mutableStateOf(false) }
    var editMode by remember { mutableStateOf("draw") }
    var sticker by remember { mutableStateOf("") }
    var textPosition by remember { mutableStateOf(PointF(original.width / 2f, original.height * 0.88f)) }
    var stickerPosition by remember { mutableStateOf(PointF(original.width * 0.82f, original.height * 0.18f)) }

    fun transform(rotate: Float, flip: Boolean) {
        val m = Matrix().apply { postRotate(rotate); if (flip) postScale(-1f, 1f) }
        image = Bitmap.createBitmap(image, 0, 0, image.width, image.height, m, true)
        strokes = emptyList()
        textPosition = PointF(image.width / 2f, image.height * 0.88f)
        stickerPosition = PointF(image.width * 0.82f, image.height * 0.18f)
        cropX = 0f..1f
        cropY = 0f..1f
    }

    Canvas(
        Modifier.weight(1f).fillMaxWidth().pointerInput(image, drawingEnabled, editMode) {
            if (drawingEnabled || editMode != "draw") {
                fun point(x: Float, y: Float): PointF {
                    val k = minOf(size.width / image.width.toFloat(), size.height / image.height.toFloat())
                    return PointF(
                        ((x - (size.width - image.width * k) / 2) / k).coerceIn(0f, image.width.toFloat()),
                        ((y - (size.height - image.height * k) / 2) / k).coerceIn(0f, image.height.toFloat())
                    )
                }
                detectDragGestures(onDragStart = {
                    val p = point(it.x, it.y)
                    when (editMode) {
                        "text" -> textPosition = p
                        "sticker" -> stickerPosition = p
                        else -> strokes = strokes + listOf(listOf(p))
                    }
                }) { change, _ ->
                    val p = point(change.position.x, change.position.y)
                    when (editMode) {
                        "text" -> textPosition = p
                        "sticker" -> stickerPosition = p
                        else -> if (strokes.isNotEmpty()) strokes = strokes.dropLast(1) + listOf(strokes.last() + p)
                    }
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
            paintOver(c, image.width, image.height, strokes, text, textPosition, sticker, stickerPosition)
            val frame = Paint().apply { style = Paint.Style.STROKE; color = android.graphics.Color.YELLOW; strokeWidth = 3f / k }
            c.drawRect(cropX.start * image.width, cropY.start * image.height, cropX.endInclusive * image.width, cropY.endInclusive * image.height, frame)
            c.restore()
        }
    }
    Column(Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        AssistChip(onClick = { transform(90f, false) }, label = { Text("Повернуть") })
        AssistChip(onClick = { transform(0f, true) }, label = { Text("Отразить") })
        FilterChip(selected = editMode == "draw" && drawingEnabled, onClick = { editMode = "draw"; drawingEnabled = !drawingEnabled }, label = { Text("Кисть") })
        FilterChip(selected = editMode == "text", onClick = { editMode = "text" }, label = { Text("Переместить текст") })
        FilterChip(selected = editMode == "sticker", onClick = { editMode = "sticker" }, label = { Text("Переместить стикер") })
        AssistChip(onClick = { if (strokes.isNotEmpty()) strokes = strokes.dropLast(1) }, label = { Text("Отменить") })
        AssistChip(onClick = { filter = 0; brightness = 0f; contrast = 1f; text = ""; sticker = ""; strokes = emptyList(); cropX = 0f..1f; cropY = 0f..1f; textPosition = PointF(image.width / 2f, image.height * 0.88f); stickerPosition = PointF(image.width * 0.82f, image.height * 0.18f) }, label = { Text("Сбросить") })
        listOf("Оригинал", "Ч/б", "Сепия", "Тепло").forEachIndexed { i, label ->
            FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(label) })
        }
    }
    Text("Свет и контраст", style = MaterialTheme.typography.labelMedium, color = NexoColors.TextSecondary)
    Slider(brightness, { brightness = it }, valueRange = -80f..80f)
    Slider(contrast, { contrast = it }, valueRange = 0.5f..1.6f)
    Text("Обрезка", style = MaterialTheme.typography.labelMedium, color = NexoColors.TextSecondary)
    RangeSlider(cropX, { if (it.endInclusive - it.start > 0.1f) cropX = it })
    RangeSlider(cropY, { if (it.endInclusive - it.start > 0.1f) cropY = it })
    OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 48.dp), singleLine = true, textStyle = MaterialTheme.typography.bodyMedium, label = { Text("Подпись на фото", style = MaterialTheme.typography.labelSmall) })
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("❤️", "😂", "🔥", "👍", "🎉", "⭐", "😍", "🌿").forEach { emoji ->
            FilterChip(selected = sticker == emoji, onClick = { sticker = if (sticker == emoji) "" else emoji; editMode = "sticker" }, label = { Text(emoji) })
        }
    }
    Text("Текст и стикер можно двигать по фото", style = MaterialTheme.typography.labelSmall, color = NexoColors.TextSecondary)
    EditorButtons(busy = false, onDismiss = onDismiss) {
        runCatching {
            val result = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(result)
            c.drawBitmap(image, 0f, 0f, paint(filter, brightness, contrast))
            paintOver(c, image.width, image.height, strokes, "")
            val x = (cropX.start * image.width).toInt()
            val y = (cropY.start * image.height).toInt()
            val cut = Bitmap.createBitmap(
                result, x, y,
                (cropX.endInclusive * image.width).toInt() - x,
                (cropY.endInclusive * image.height).toInt() - y
            ).copy(Bitmap.Config.ARGB_8888, true)
            paintOver(android.graphics.Canvas(cut), cut.width, cut.height, emptyList(), text, PointF(textPosition.x - x, textPosition.y - y), sticker, PointF(stickerPosition.x - x, stickerPosition.y - y))
            val file = File(context.cacheDir, "edit_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { cut.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            onSave(Uri.fromFile(file), true)
            onDismiss()
        }.onFailure { Toast.makeText(context, "Не удалось сохранить фото", Toast.LENGTH_LONG).show() }
    }
    }
}

@Composable
private fun EditorButtons(busy: Boolean, onDismiss: () -> Unit, onSave: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onDismiss, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) { Text("Отмена") }
        if (busy) CircularProgressIndicator(Modifier.size(24.dp))
        Button(onClick = onSave, enabled = !busy, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) { Text("Сохранить") }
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
