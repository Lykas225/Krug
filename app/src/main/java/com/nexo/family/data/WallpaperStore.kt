package com.nexo.family.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File

/** Своё фото в качестве фона чата: уменьшается и хранится внутри приложения. */
object WallpaperStore {
    fun file(context: Context, chatId: String): File =
        File(context.applicationContext.filesDir, "wallpaper_${chatId.take(40)}.jpg")

    fun saveFromUri(context: Context, chatId: String, uri: Uri): Boolean {
        return try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0) return false
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 1080 && bounds.outHeight / (sample * 2) >= 1080) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp: Bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return false
            file(context, chatId).outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 85, out) }
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun delete(context: Context, chatId: String) {
        try {
            file(context, chatId).delete()
        } catch (_: Throwable) {
        }
    }
}
