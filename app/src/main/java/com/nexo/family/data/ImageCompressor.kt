package com.nexo.family.data

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

/** Уменьшает большие фото перед отправкой: меньше трафика и места на сервере. */
object ImageCompressor {
    private const val MAX_SIDE = 2048
    private const val MIN_BYTES = 600 * 1024

    /** Возвращает сжатый JPEG или null, если сжимать не нужно или не получилось. */
    fun shrink(bytes: ByteArray, mime: String): ByteArray? {
        if (Build.VERSION.SDK_INT < 28 || bytes.size < MIN_BYTES) return null
        if (mime != "image/jpeg" && mime != "image/heic" && mime != "image/heif") return null
        return runCatching {
            val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > MAX_SIDE) decoder.setTargetSize(info.size.width * MAX_SIDE / longest, info.size.height * MAX_SIDE / longest)
            }
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            bitmap.recycle()
            out.toByteArray().takeIf { it.size < bytes.size }
        }.getOrNull()
    }
}
