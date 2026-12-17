package com.nexo.family.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.nexo.family.data.WallpaperStore
import com.nexo.family.ui.theme.ChatPrefs

/** Готовые фоны чата: название и цвета градиента (сверху вниз). */
val WALLPAPER_PRESETS: List<Pair<String, List<Color>>> = listOf(
    "Океан" to listOf(Color(0xFF0B1F3A), Color(0xFF0E4A5A)),
    "Лес" to listOf(Color(0xFF08150F), Color(0xFF1B4332)),
    "Закат" to listOf(Color(0xFF2B0F1E), Color(0xFF7B2D26)),
    "Сирень" to listOf(Color(0xFF160F2B), Color(0xFF3B2A6B)),
    "Графит" to listOf(Color(0xFF0F1115), Color(0xFF2A2F3A)),
    "Ночь" to listOf(Color(0xFF05070D), Color(0xFF111A33)),
    "Северное сияние" to listOf(Color(0xFF071B2C), Color(0xFF176B67)),
    "Песок" to listOf(Color(0xFF332316), Color(0xFF80613B)),
    "Ледник" to listOf(Color(0xFF10283A), Color(0xFF477E9B)),
    "Вишня" to listOf(Color(0xFF260D1B), Color(0xFF762B49)),
    "Космос" to listOf(Color(0xFF100B2D), Color(0xFF3A286F)),
    "Мята" to listOf(Color(0xFF09251F), Color(0xFF286B55)),
    "Полночь" to listOf(Color(0xFF10172A), Color(0xFF293B65)),
    "Лаванда" to listOf(Color(0xFF241B3D), Color(0xFF69558F)),
    "Коралловый риф" to listOf(Color(0xFF3A172A), Color(0xFFB34D5B)),
    "Хвойный лес" to listOf(Color(0xFF071F1B), Color(0xFF24594B)),
    "Янтарь" to listOf(Color(0xFF38200D), Color(0xFF9A5D22)),
    "Арктика" to listOf(Color(0xFF102C3D), Color(0xFF5B9DB2)),
    "Сумерки" to listOf(Color(0xFF17152E), Color(0xFF59416D)),
    "Розовый кварц" to listOf(Color(0xFF351B2C), Color(0xFF956078))
)

/** Фон за списком сообщений: «p0».."p5" — готовый градиент, «f:…» — своё фото. */
@Composable
fun ChatWallpaper(chatId: String, modifier: Modifier = Modifier) {
    val spec = ChatPrefs.wallpapers[chatId] ?: return
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeVersion by remember(chatId) { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner, chatId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeVersion++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    key(resumeVersion) {
        when {
        spec.startsWith("p") -> {
            val colors = WALLPAPER_PRESETS.getOrNull(spec.drop(1).toIntOrNull() ?: -1)?.second ?: return@key
            Box(modifier.background(Brush.verticalGradient(colors)))
        }
        spec.startsWith("f:") -> {
            val bmp = remember(chatId, spec, resumeVersion) {
                try {
                    BitmapFactory.decodeFile(WallpaperStore.file(context, chatId).absolutePath)?.asImageBitmap()
                } catch (_: Throwable) {
                    null
                }
            }
            if (bmp != null) {
                Box(modifier) {
                    Image(bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                }
            }
        }
        }
    }
}