package com.nexo.family.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.data.MediaPrefs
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
