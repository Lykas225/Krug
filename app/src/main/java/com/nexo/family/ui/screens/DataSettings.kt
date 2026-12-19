package com.nexo.family.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.data.ChatPrefs
import com.nexo.family.data.MediaPrefs
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.TextStyle
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.theme.NexoColors

/** Настройки данных: автозагрузка фото и очистка временных файлов. */
@Composable
fun DataSettingsCard() {
    var mode by remember { mutableStateOf(MediaPrefs.autoload) }
    var size by remember { mutableStateOf(MediaPrefs.cacheSize()) }
    NexoCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Автозагрузка фото в чатах", color = NexoColors.TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Всегда", "Только Wi‑Fi", "Никогда").forEachIndexed { i, label ->
                    FilterChip(selected = mode == i, onClick = { mode = i; MediaPrefs.autoload = i }, label = { Text(label) })
                }
            }
            Text("Видео и аудио всегда скачиваются по нажатию.", color = NexoColors.TextSecondary, fontSize = 11.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Временные файлы: %.1f МБ".format(size / 1048576.0), color = NexoColors.TextPrimary)
                TextButton(enabled = size > 0, onClick = { MediaPrefs.clearCache(); size = MediaPrefs.cacheSize() }) { Text("Очистить") }
            }
        }
    }
}

/** Применяет размер и шрифт из настроек ко всему содержимому чата. */
@Composable
fun ChatTextProvider(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * ChatPrefs.scale)) {
        ProvideTextStyle(TextStyle(fontFamily = ChatPrefs.family)) { content() }
    }
}

/** Настройки чатов: размер текста и шрифт. */
@Composable
fun ChatSettingsCard() {
    NexoCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Размер текста в чатах", color = NexoColors.TextPrimary)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Мелкий" to 0.85f, "Обычный" to 1f, "Крупный" to 1.15f, "Очень крупный" to 1.3f).forEach { (label, value) ->
                    FilterChip(selected = ChatPrefs.scale == value, onClick = { ChatPrefs.updateScale(value) }, label = { Text(label) })
                }
            }
            Text("Шрифт", color = NexoColors.TextPrimary)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Системный" to "system", "Без засечек" to "sans", "С засечками" to "serif", "Моно" to "mono", "Рукописный" to "cursive").forEach { (label, name) ->
                    FilterChip(selected = ChatPrefs.fontName == name, onClick = { ChatPrefs.updateFont(name) }, label = { Text(label) })
                }
            }
            ChatTextProvider {
                Text("Так будет выглядеть текст сообщений: Привет! Как дела?", color = NexoColors.TextSecondary)
            }
        }
    }
}
