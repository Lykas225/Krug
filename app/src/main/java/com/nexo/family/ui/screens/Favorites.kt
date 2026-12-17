package com.nexo.family.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.nexo.family.data.FavoritesSync
import com.nexo.family.ui.theme.NexoColors
import kotlinx.coroutines.launch
import java.io.File

/** Личное «Избранное»: тексты и файлы хранятся на сервере, на телефоне — копия. */
@Composable
fun FavoritesDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val cloud = remember { FavoritesSync(context) }
    val dir = cloud.dir
    fun load() = cloud.files()
    var files by remember { mutableStateOf(load()) }
    var status by remember { mutableStateOf("Синхронизация…") }
    val scope = rememberCoroutineScope()
    fun sync() {
        scope.launch {
            status = "Синхронизация…"
            status = if (cloud.sync()) "Сохранено на сервере" else "Не всё на сервере · повторить"
            files = load()
        }
    }
    LaunchedEffect(Unit) { sync() }
    var draft by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("Все") }
    var editingNote by remember { mutableStateOf<File?>(null) }
    var editingText by remember { mutableStateOf("") }
    val visibleFiles = remember(files, searchQuery, selectedFilter) {
        files.filter { file ->
            val isNote = file.name.endsWith(".note")
            val matchesType = selectedFilter == "Все" || (selectedFilter == "Заметки" && isNote) || (selectedFilter == "Файлы" && !isNote)
            val matchesSearch = searchQuery.isBlank() ||
                file.name.substringAfter('_').contains(searchQuery, ignoreCase = true) ||
                (isNote && runCatching { file.readText().contains(searchQuery, ignoreCase = true) }.getOrDefault(false))
            matchesType && matchesSearch
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris: List<Uri> ->
        uris.forEach { uri ->
            runCatching {
                var name = "файл"
                context.contentResolver.query(uri, null, null, null, null)?.use {
                    val i = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (i >= 0 && it.moveToFirst()) name = it.getString(i) ?: name
                }
                context.contentResolver.openInputStream(uri)!!.use { input ->
                    File(dir, "${System.currentTimeMillis()}_${name.replace('/', '_')}").outputStream().use { input.copyTo(it) }
                }
            }.onFailure { Toast.makeText(context, "Не удалось сохранить файл", Toast.LENGTH_LONG).show() }
        }
        files = load()
        sync()
    }
    fun say(t: String) = Toast.makeText(context, t, Toast.LENGTH_LONG).show()
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) runCatching {
            java.util.zip.ZipOutputStream(context.contentResolver.openOutputStream(uri)!!).use { zip ->
                dir.listFiles().orEmpty().forEach { f ->
                    zip.putNextEntry(java.util.zip.ZipEntry(f.name))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }.onSuccess { say("Копия сохранена") }.onFailure { say("Не удалось сохранить копию") }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) runCatching {
            var count = 0
            java.util.zip.ZipInputStream(context.contentResolver.openInputStream(uri)!!).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    File(dir, File(entry.name).name).outputStream().use { zip.copyTo(it) }
                    count++
                }
            }
            files = load()
            sync()
            count
        }.onSuccess { say("Восстановлено: $it") }.onFailure { say("Это не копия Избранного") }
    }
    fun open(f: File) {
        runCatching {
            val shared = File(context.cacheDir, f.name.substringAfter('_'))
            f.copyTo(shared, overwrite = true)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shared)
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(shared.extension.lowercase()) ?: "*/*"
            context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }.onFailure { Toast.makeText(context, "Нечем открыть файл", Toast.LENGTH_LONG).show() }
    }

    editingNote?.let { note ->
        AlertDialog(
            onDismissRequest = { editingNote = null },
            title = { Text("Изменить заметку") },
            text = {
                OutlinedTextField(
                    value = editingText,
                    onValueChange = { editingText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 10,
                    placeholder = { Text("Текст заметки") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching { note.writeText(editingText) }
                        .onSuccess { files = load(); sync(); editingNote = null }
                        .onFailure { say("Не удалось сохранить заметку") }
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { editingNote = null }) { Text("Отмена") } }
        )
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = NexoColors.DeepNavy) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.size(42.dp)) {
                        Icon(Icons.Rounded.ArrowBack, "Назад", tint = NexoColors.TextPrimary)
                    }
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(NexoColors.Turquoise.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Bookmark, null, tint = NexoColors.Turquoise, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Избранное", color = NexoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text("${files.size} сохранённых элементов", color = NexoColors.TextSecondary, fontSize = 11.sp)
                    }
                    IconButton(onClick = { backup.launch("Krug-izbrannoe.zip") }, enabled = files.isNotEmpty(), modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Download, "Создать копию", tint = if (files.isNotEmpty()) NexoColors.TextPrimary else NexoColors.TextSecondary)
                    }
                    IconButton(onClick = { restore.launch("*/*") }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.Restore, "Восстановить копию", tint = NexoColors.TextPrimary)
                    }
                }

                Row(
                    Modifier
                        .padding(start = 52.dp, bottom = 8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(NexoColors.GraphiteCard)
                        .clickable { sync() }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (status.startsWith("Сохранено")) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                        contentDescription = null,
                        tint = if (status.startsWith("Сохранено")) NexoColors.Turquoise else NexoColors.TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(status, color = NexoColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(bottom = 5.dp),
                    placeholder = { Text("Поиск по избранному…", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp), tint = NexoColors.TextSecondary) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Close, "Очистить поиск", modifier = Modifier.size(17.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NexoColors.Turquoise,
                        unfocusedBorderColor = NexoColors.CardBorder.copy(alpha = 0.55f),
                        focusedTextColor = NexoColors.TextPrimary,
                        unfocusedTextColor = NexoColors.TextPrimary,
                        cursorColor = NexoColors.Turquoise
                    )
                )

                Row(
                    Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Все", "Заметки", "Файлы").forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text("$filter" + if (filter == "Все") " · ${files.size}" else " · ${files.count { it.name.endsWith(".note") == (filter == "Заметки") }}", fontSize = 11.sp) },
                            leadingIcon = if (selectedFilter == filter) ({ Icon(Icons.Rounded.Check, null, modifier = Modifier.size(15.dp)) }) else null
                        )
                    }
                }

                DriveRow(dir, files) { files = load(); sync() }

                if (files.isEmpty() || visibleFiles.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(64.dp).clip(CircleShape).background(NexoColors.GraphiteCard),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.BookmarkBorder, null, tint = NexoColors.Turquoise, modifier = Modifier.size(30.dp))
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(if (files.isEmpty()) "Здесь будет важное" else "Ничего не найдено", color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(if (files.isEmpty()) "Сохраняйте заметки и файлы,\nчтобы быстро найти их позже" else "Измените поисковый запрос", color = NexoColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                } else {
                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(visibleFiles, key = { it.name }) { f ->
                            val note = f.name.endsWith(".note")
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(NexoColors.GraphiteCard)
                                    .border(1.dp, NexoColors.CardBorder.copy(alpha = 0.38f), RoundedCornerShape(13.dp))
                                    .padding(start = 9.dp, end = 3.dp, top = 5.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(32.dp).clip(CircleShape)
                                        .background(NexoColors.Turquoise.copy(alpha = 0.13f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (note) Icons.Rounded.Notes else Icons.Rounded.AttachFile,
                                        contentDescription = null,
                                        tint = NexoColors.Turquoise,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    Modifier.weight(1f).fillMaxWidth().clickable { if (note) { editingNote = f; editingText = f.readText() } else open(f) }
                                        .padding(vertical = 3.dp)
                                ) {
                                    if (note) {
                                        androidx.compose.foundation.text.selection.SelectionContainer {
                                            Text(f.readText().trim(), modifier = Modifier.fillMaxWidth(), color = NexoColors.TextPrimary, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2, softWrap = true, overflow = TextOverflow.Ellipsis)
                                        }
                                    } else {
                                        Column {
                                            Text(
                                                f.name.substringAfter('_'),
                                                color = NexoColors.TextPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text("Файл · нажмите, чтобы открыть", color = NexoColors.TextSecondary, fontSize = 10.sp)
                                        }
                                    }
                                }
                                if (note) {
                                    IconButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                                            clipboard.setPrimaryClip(ClipData.newPlainText("Избранное", f.readText()))
                                            say("Заметка скопирована")
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, "Копировать заметку", tint = NexoColors.TextSecondary, modifier = Modifier.size(17.dp))
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            if (!cloud.delete(f)) status = "Не удалось удалить: нет связи с сервером"
                                            files = load()
                                        }
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, "Удалить", tint = NexoColors.TextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                Row(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(top = 6.dp, bottom = 4.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(NexoColors.GraphiteCard)
                        .border(1.dp, NexoColors.CardBorder.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 5.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { picker.launch("*/*") }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.AttachFile, "Добавить файл", tint = NexoColors.Turquoise)
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Заметка или сообщение…", fontSize = 13.sp) },
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NexoColors.Turquoise,
                            unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                            focusedTextColor = NexoColors.TextPrimary,
                            unfocusedTextColor = NexoColors.TextPrimary,
                            cursorColor = NexoColors.Turquoise
                        )
                    )
                    IconButton(
                        enabled = draft.isNotBlank(),
                        onClick = {
                            File(dir, "${System.currentTimeMillis()}.note").writeText(draft)
                            draft = ""
                            files = load()
                            sync()
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Send,
                            "Сохранить",
                            tint = if (draft.isNotBlank()) NexoColors.Turquoise else NexoColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}
