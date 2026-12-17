package com.nexo.family.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
            status = if (cloud.sync()) "Сохранено на сервере" else "Не всё на сервере, нажмите для повтора"
            files = load()
        }
    }
    LaunchedEffect(Unit) { sync() }
    var draft by remember { mutableStateOf("") }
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

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = NexoColors.DeepNavy) {
            Column(Modifier.systemBarsPadding().imePadding().padding(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Закрыть") }
                    Text("Избранное", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { backup.launch("Krug-izbrannoe.zip") }, enabled = files.isNotEmpty()) { Text("Копия") }
                    TextButton(onClick = { restore.launch("*/*") }) { Text("Вернуть") }
                }
                Text(status, Modifier.clickable { sync() }.padding(horizontal = 12.dp), style = MaterialTheme.typography.bodySmall)
                DriveRow(dir, files) { files = load(); sync() }
                LazyColumn(Modifier.weight(1f), reverseLayout = true) {
                    items(files, key = { it.name }) { f ->
                        val note = f.name.endsWith(".note")
                        Card(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f).clickable { if (!note) open(f) }.padding(12.dp)) {
                                    if (note) androidx.compose.foundation.text.selection.SelectionContainer { Text(f.readText()) }
                                    else Text("📎 " + f.name.substringAfter('_'))
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        if (!cloud.delete(f)) status = "Не удалось удалить: нет связи с сервером"
                                        files = load()
                                    }
                                }) { Icon(Icons.Rounded.Delete, "Удалить") }
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { picker.launch("*/*") }) { Icon(Icons.Rounded.AttachFile, "Добавить файл") }
                    OutlinedTextField(draft, { draft = it }, Modifier.weight(1f), placeholder = { Text("Сообщение") }, maxLines = 4)
                    IconButton(enabled = draft.isNotBlank(), onClick = {
                        File(dir, "${System.currentTimeMillis()}.note").writeText(draft)
                        draft = ""
                        files = load()
                        sync()
                    }) { Icon(Icons.Rounded.CheckCircle, "Сохранить") }
                }
            }
        }
    }
}
