package com.nexo.family.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexo.family.model.ChatMessage
import com.nexo.family.model.MessageKind
import com.nexo.family.ui.theme.NexoColors

private enum class MediaTab(val label: String) {
    PHOTOS("Фото"),
    VIDEOS("Видео"),
    DOCS("Документы"),
    LINKS("Ссылки")
}

/** Медиа-панель чата: вкладки фото/видео/документы/ссылки. */
@Composable
fun NexoMediaPanel(
    messages: List<ChatMessage>,
    mediaCache: Map<String, ByteArray>,
    onOpenFile: (ChatMessage) -> Unit = {},
    onClose: () -> Unit
) {
    val photos = messages.filter { it.kind == MessageKind.PHOTO }
    val videos = messages.filter { it.kind == MessageKind.FILE && (it.mediaMime ?: "").startsWith("video/") }
    val docs = messages.filter { it.kind == MessageKind.FILE && !(it.mediaMime ?: "").startsWith("video/") }
    val links = messages.filter { it.kind == MessageKind.TEXT && linksIn(it.text).isNotEmpty() }

    var tab by remember { mutableStateOf(MediaTab.PHOTOS) }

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
                    Text("Медиа", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }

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
                            if (photos.isEmpty()) MediaEmpty("Фото пока нет", Icons.Rounded.Photo)
                            else LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                contentPadding = PaddingValues(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(photos, key = { it.id }) { m ->
                                    val bytes = mediaCache[m.id]
                                    val bitmap = remember(bytes) {
                                        bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
                                    }
                                    if (bitmap != null) {
                                        Image(
                                            bitmap = bitmap,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onOpenFile(m) }
                                        )
                                    } else {
                                        Box(
                                            Modifier
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(NexoColors.GraphiteCard),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Image, contentDescription = null, tint = NexoColors.TextSecondary)
                                        }
                                    }
                                }
                            }
                        }
                        MediaTab.VIDEOS -> {
                            if (videos.isEmpty()) MediaEmpty("Видео пока нет", Icons.Rounded.Videocam)
                            else LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                contentPadding = PaddingValues(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(videos, key = { it.id }) { m ->
                                    Box(
                                        Modifier
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(NexoColors.GraphiteCard)
                                            .clickable { onOpenFile(m) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(40.dp))
                                    }
                                }
                            }
                        }
                        MediaTab.DOCS -> {
                            if (docs.isEmpty()) MediaEmpty("Документов пока нет", Icons.Rounded.Description)
                            else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(8.dp)) {
                                items(docs, key = { it.id }) { m ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onOpenFile(m) }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(NexoColors.GraphiteCard),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Description, contentDescription = null, tint = NexoColors.Turquoise)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                m.mediaName ?: "Файл",
                                                color = NexoColors.TextPrimary,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                m.time,
                                                color = NexoColors.TextSecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = NexoColors.TextSecondary)
                                    }
                                }
                            }
                        }
                        MediaTab.LINKS -> {
                            if (links.isEmpty()) MediaEmpty("Ссылок пока нет", Icons.Rounded.Link)
                            else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(8.dp)) {
                                items(links, key = { it.id }) { m ->
                                    val link = remember(m.text) { linksIn(m.text).firstOrNull() ?: "" }
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onOpenFile(m) }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(NexoColors.GraphiteCard),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Link, contentDescription = null, tint = NexoColors.Turquoise)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                link,
                                                color = NexoColors.Turquoise,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                m.senderName + " • " + m.time,
                                                color = NexoColors.TextSecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = NexoColors.TextSecondary)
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
private fun MediaEmpty(title: String, icon: ImageVector) {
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
    }
}
