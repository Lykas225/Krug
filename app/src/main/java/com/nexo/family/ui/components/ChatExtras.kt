package com.nexo.family.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexo.family.ui.components.rememberDecodedImage
import com.nexo.family.model.ChatMessage
import com.nexo.family.model.MessageKind
import com.nexo.family.ui.theme.NexoColors

private enum class MediaTab(val label: String) {
    PHOTOS("Фото"),
    VIDEOS("Видео"),
    DOCS("Документы"),
    LINKS("Ссылки")
}

/** Медиа-панель чата: поиск, сортировка, открытие ссылок и переход к исходному сообщению. */
@Composable
fun NexoMediaPanel(
    messages: List<ChatMessage>,
    mediaCache: Map<String, ByteArray>,
    onOpenFile: (ChatMessage) -> Unit = {},
    onJumpToMessage: (String) -> Unit = {},
    onClose: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var tab by remember { mutableStateOf(MediaTab.PHOTOS) }
    var query by remember { mutableStateOf("") }
    var newestFirst by remember { mutableStateOf(true) }

    val normalizedQuery = query.trim()
    val matchingMessages = remember(messages, normalizedQuery, newestFirst) {
        val filtered = messages.filter { message ->
            normalizedQuery.isBlank() ||
                message.mediaName.orEmpty().contains(normalizedQuery, ignoreCase = true) ||
                message.senderName.contains(normalizedQuery, ignoreCase = true) ||
                message.text.contains(normalizedQuery, ignoreCase = true) ||
                linksIn(message.text).any { it.contains(normalizedQuery, ignoreCase = true) }
        }
        if (newestFirst) filtered.asReversed() else filtered
    }
    val photos = matchingMessages.filter { it.kind == MessageKind.PHOTO }
    val videos = matchingMessages.filter {
        it.kind == MessageKind.FILE && (it.mediaMime ?: "").startsWith("video/", ignoreCase = true)
    }
    val docs = matchingMessages.filter {
        it.kind == MessageKind.FILE && !(it.mediaMime ?: "").startsWith("video/", ignoreCase = true)
    }
    val links = matchingMessages.filter { it.kind == MessageKind.TEXT && linksIn(it.text).isNotEmpty() }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = NexoColors.DeepNavy, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = NexoColors.TextPrimary)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Медиа", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Вложения и ссылки этого чата", color = NexoColors.TextSecondary, fontSize = 11.sp)
                    }
                    TextButton(onClick = { newestFirst = !newestFirst }) {
                        Icon(Icons.Rounded.Sort, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (newestFirst) "Новые" else "Старые", color = NexoColors.Turquoise, fontSize = 12.sp)
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    singleLine = true,
                    placeholder = { Text("Поиск по файлам, отправителю, ссылке…", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Очистить поиск")
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = NexoColors.TextPrimary,
                        unfocusedTextColor = NexoColors.TextPrimary,
                        focusedBorderColor = NexoColors.Turquoise,
                        unfocusedBorderColor = NexoColors.GraphiteElevated,
                        focusedLeadingIconColor = NexoColors.Turquoise,
                        unfocusedLeadingIconColor = NexoColors.TextSecondary,
                        focusedTrailingIconColor = NexoColors.TextSecondary,
                        unfocusedTrailingIconColor = NexoColors.TextSecondary,
                        focusedPlaceholderColor = NexoColors.TextSecondary,
                        unfocusedPlaceholderColor = NexoColors.TextSecondary
                    )
                )

                ScrollableTabRow(
                    selectedTabIndex = tab.ordinal,
                    containerColor = NexoColors.DeepNavy,
                    contentColor = NexoColors.Turquoise,
                    edgePadding = 8.dp
                ) {
                    MediaTab.entries.forEach { t ->
                        val count = when (t) {
                            MediaTab.PHOTOS -> photos.size
                            MediaTab.VIDEOS -> videos.size
                            MediaTab.DOCS -> docs.size
                            MediaTab.LINKS -> links.size
                        }
                        Tab(
                            selected = tab == t,
                            onClick = { tab = t },
                            text = {
                                Text(
                                    "${t.label} ($count)",
                                    color = if (tab == t) NexoColors.Turquoise else NexoColors.TextSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            }
                        )
                    }
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (tab) {
                        MediaTab.PHOTOS -> {
                            if (photos.isEmpty()) MediaEmpty(if (query.isBlank()) "Фото пока нет" else "Фото не найдены", Icons.Rounded.Photo, onClearSearch = if (query.isNotBlank()) ({ query = "" }) else null)
                            else LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 108.dp),
                                contentPadding = PaddingValues(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(photos, key = { it.id }) { message ->
                                    val bytes = message.mediaPath?.let { mediaCache[it] }
                                    val bitmap = rememberDecodedImage(bytes)
                                    Column {
                                        Box(
                                            Modifier.fillMaxWidth().aspectRatio(1f)
                                                .clip(RoundedCornerShape(13.dp))
                                                .background(NexoColors.GraphiteCard)
                                                .border(1.dp, NexoColors.CardBorder, RoundedCornerShape(13.dp))
                                                .clickable { onOpenFile(message) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (bitmap != null) {
                                                Image(
                                                    bitmap = bitmap,
                                                    contentDescription = message.mediaName ?: "Фото",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Icon(Icons.Rounded.Image, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(26.dp))
                                                    Spacer(Modifier.height(4.dp))
                                                    Text("Предпросмотр недоступен", color = NexoColors.TextSecondary, fontSize = 9.sp, maxLines = 1)
                                                }
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    message.senderName,
                                                    color = NexoColors.TextSecondary,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    message.time,
                                                    color = NexoColors.TextSecondary.copy(alpha = 0.72f),
                                                    fontSize = 9.sp,
                                                    maxLines = 1
                                                )
                                            }
                                            IconButton(onClick = { onJumpToMessage(message.id) }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "К исходному сообщению", tint = NexoColors.Turquoise, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        MediaTab.VIDEOS -> {
                            if (videos.isEmpty()) MediaEmpty(if (query.isBlank()) "Видео пока нет" else "Видео не найдены", Icons.Rounded.Videocam, onClearSearch = if (query.isNotBlank()) ({ query = "" }) else null)
                            else LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 108.dp),
                                contentPadding = PaddingValues(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(videos, key = { it.id }) { message ->
                                    Column {
                                        Box(
                                            Modifier.fillMaxWidth().aspectRatio(1f)
                                                .clip(RoundedCornerShape(13.dp))
                                                .background(NexoColors.GraphiteCard)
                                                .border(1.dp, NexoColors.CardBorder, RoundedCornerShape(13.dp))
                                                .clickable { onOpenFile(message) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(Icons.Rounded.PlayCircle, contentDescription = "Открыть видео", tint = NexoColors.Turquoise, modifier = Modifier.size(42.dp))
                                                Spacer(Modifier.height(3.dp))
                                                Text("ВИДЕО", color = NexoColors.TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    message.mediaName?.takeIf { it.isNotBlank() } ?: "Видео",
                                                    color = NexoColors.TextPrimary,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "${message.senderName} • ${message.time}",
                                                    color = NexoColors.TextSecondary,
                                                    fontSize = 9.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(onClick = { onJumpToMessage(message.id) }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "К исходному сообщению", tint = NexoColors.Turquoise, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        MediaTab.DOCS -> {
                            if (docs.isEmpty()) MediaEmpty(if (query.isBlank()) "Документов пока нет" else "Документы не найдены", Icons.Rounded.Description, onClearSearch = if (query.isNotBlank()) ({ query = "" }) else null)
                            else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(docs, key = { it.id }) { message ->
                                    Row(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                            .background(NexoColors.GraphiteCard.copy(alpha = 0.62f))
                                            .border(1.dp, NexoColors.CardBorder, RoundedCornerShape(12.dp))
                                            .clickable { onOpenFile(message) }.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(NexoColors.GraphiteCard), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Description, contentDescription = null, tint = NexoColors.Turquoise)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(message.mediaName ?: "Файл", color = NexoColors.TextPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${message.senderName} • ${message.time} • ${message.mediaMime?.substringAfter('/')?.uppercase()?.take(12) ?: "ФАЙЛ"}",
                                                color = NexoColors.TextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { onJumpToMessage(message.id) }) {
                                            Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "К исходному сообщению", tint = NexoColors.Turquoise)
                                        }
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = NexoColors.TextSecondary)
                                    }
                                }
                            }
                        }
                        MediaTab.LINKS -> {
                            if (links.isEmpty()) MediaEmpty(if (query.isBlank()) "Ссылок пока нет" else "Ссылки не найдены", Icons.Rounded.Link, onClearSearch = if (query.isNotBlank()) ({ query = "" }) else null)
                            else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(links, key = { it.id }) { message ->
                                    val messageLinks = remember(message.text) { linksIn(message.text) }
                                    Column(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                            .background(NexoColors.GraphiteCard.copy(alpha = 0.45f)).padding(10.dp)
                                    ) {
                                        messageLinks.forEach { link ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.Link, contentDescription = null, tint = NexoColors.Turquoise)
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    link,
                                                    color = NexoColors.Turquoise,
                                                    fontSize = 13.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f).clickable {
                                                        try {
                                                            val safeLink = if (link.startsWith("http://") || link.startsWith("https://")) link else "https://$link"
                                                            uriHandler.openUri(safeLink)
                                                        } catch (_: Exception) {
                                                            // Некорректная ссылка не должна закрывать панель медиа.
                                                        }
                                                    }
                                                )
                                                IconButton(onClick = {
                                                    try {
                                                        val safeLink = if (link.startsWith("http://") || link.startsWith("https://")) link else "https://$link"
                                                        uriHandler.openUri(safeLink)
                                                    } catch (_: Exception) {
                                                        // Некорректная ссылка не должна закрывать панель медиа.
                                                    }
                                                }) {
                                                    Icon(Icons.Rounded.OpenInNew, contentDescription = "Открыть ссылку", tint = NexoColors.Turquoise)
                                                }
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("${message.senderName} • ${message.time}", color = NexoColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                            TextButton(onClick = { onJumpToMessage(message.id) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                                Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("В чате", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaEmpty(title: String, icon: ImageVector, onClearSearch: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(NexoColors.GraphiteCard),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, color = NexoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        if (onClearSearch != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onClearSearch) {
                Text("Очистить поиск", color = NexoColors.Turquoise)
            }
        }
    }
}
