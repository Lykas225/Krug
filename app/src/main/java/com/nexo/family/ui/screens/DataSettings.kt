package com.nexo.family.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.data.ChatPrefs
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexo.family.model.ChatPreview
import com.nexo.family.viewmodel.NexoViewModel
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

/** Сохранение переписки в файл: по одному текстовому файлу на каждый месяц. */
@Composable
fun ArchiveCard() {
    val context = LocalContext.current
    val vm: NexoViewModel = viewModel()
    val chats = vm.uiState.collectAsState().value.chats
    var picking by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<ChatPreview?>(null) }
    var busy by remember { mutableStateOf(false) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val chat = pending
        if (uri != null && chat != null) {
            busy = true
            vm.exportChatArchive(chat.id) { bytes ->
                busy = false
                if (bytes == null) Toast.makeText(context, "Не удалось собрать архив", Toast.LENGTH_LONG).show()
                else runCatching { context.contentResolver.openOutputStream(uri)!!.use { it.write(bytes) } }
                    .onSuccess { Toast.makeText(context, "Архив сохранён", Toast.LENGTH_LONG).show() }
                    .onFailure { Toast.makeText(context, "Не удалось сохранить файл", Toast.LENGTH_LONG).show() }
            }
        }
    }
    NexoCard {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("Архив переписки", color = NexoColors.TextPrimary)
                Text("Сохраняет чат в файл, по одному текстовому файлу на месяц.", color = NexoColors.TextSecondary, fontSize = 12.sp)
            }
            TextButton(enabled = !busy && chats.isNotEmpty(), onClick = { picking = true }) { Text(if (busy) "Собираю…" else "Сохранить") }
        }
    }
    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Какой чат сохранить?") },
            text = {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(chats) { chat ->
                        Text(
                            chat.title,
                            Modifier.fillMaxWidth().clickable {
                                pending = chat
                                picking = false
                                saver.launch("Круг - ${chat.title.replace('/', '_')}.zip")
                            }.padding(vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text("Отмена") } }
        )
    }
}
