package com.nexo.family.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexo.family.model.ChatMessage
import com.nexo.family.model.ChatPreview
import com.nexo.family.model.FamilyMember
import com.nexo.family.model.MessageKind
import com.nexo.family.ui.components.AnimatedGifView
import com.nexo.family.ui.components.LinkOpener
import com.nexo.family.ui.components.NexoAvatar
import com.nexo.family.ui.components.isGifBytes
import com.nexo.family.ui.components.linksIn
import com.nexo.family.ui.theme.NexoColors

/** Информация о чате: участники, фото, файлы, ссылки, закрепы, уведомления. */
@Composable
fun ChatInfoDialog(
    chat: ChatPreview,
    members: List<FamilyMember>,
    messages: List<ChatMessage>,
    mediaCache: Map<String, ByteArray>,
    muted: Boolean,
    onMutedChange: (Boolean) -> Unit,
    onJump: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onOpenFile: (ChatMessage) -> Unit,
    onCall: () -> Unit,
    onVideo: () -> Unit,
    onRename: (String) -> Unit,
    onChatAvatar: (android.net.Uri) -> Unit,
    wallpaper: String?,
    onWallpaper: (String?) -> Unit,
    bubbleColorHex: String?,
    onBubbleColor: (String?) -> Unit,
    onWallpaperPhoto: (android.net.Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val photoPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) onWallpaperPhoto(uri) }
    val avatarPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) onChatAvatar(uri) }
    val context = LocalContext.current
    val tabs = buildList {
        if (chat.isFamilyChat) add("Участники")
        add("Фото")
        add("Файлы")
        add("Ссылки")
        add("Закрепы")
    }
    var tab by remember { mutableStateOf(0) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var titleDraft by remember(chat.id, chat.title) { mutableStateOf(chat.title) }
    val canRename = chat.isFamilyChat && members.any { it.isCurrentUser && (it.role == com.nexo.family.model.MemberRole.OWNER || it.role == com.nexo.family.model.MemberRole.ADMIN) }
    val photos = messages.filter { it.kind == MessageKind.PHOTO }
    val files = messages.filter { it.kind == MessageKind.FILE }
    val links = messages.filter { it.kind == MessageKind.TEXT }
        .flatMap { m -> linksIn(m.text).map { it to m.senderName } }
        .distinctBy { it.first }
    val pins = messages.filter { it.isPinned }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = NexoColors.DeepNavy, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = NexoColors.TextPrimary)
                    }
                    Text("Информация о чате", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    NexoAvatar(initials = chat.initials, accentColor = chat.accentColor, size = 64.dp, isOnline = chat.isOnline, avatarBytes = chat.avatarBytes)
                    Spacer(Modifier.height(10.dp))
                    Text(chat.title, color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    if (canRename) {
                        TextButton(onClick = { avatarPicker.launch("image/*") }) {
                            Text("Изменить аватар", color = NexoColors.Turquoise)
                        }
                        TextButton(onClick = { titleDraft = chat.title; showRenameDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Изменить название", color = NexoColors.Turquoise)
                        }
                    }
                    Text(
                        if (chat.isFamilyChat) "Общий семейный чат • ${members.size} уч." else "Личная переписка",
                        color = NexoColors.TextSecondary, fontSize = 13.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        CallRoundButton(Icons.Rounded.Call, "Звонок", { onDismiss(); onCall() }, size = 52.dp)
                        CallRoundButton(Icons.Rounded.Videocam, "Видео", { onDismiss(); onVideo() }, size = 52.dp)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Уведомления", color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(if (muted) "Выключены для этого чата" else "Включены", color = NexoColors.TextSecondary, fontSize = 12.sp)
                    }
                    Switch(
                        checked = !muted,
                        onCheckedChange = { onMutedChange(!it) },
                        modifier = Modifier.semantics {
                            contentDescription = "Уведомления чата"
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = NexoColors.OnAccent, checkedTrackColor = NexoColors.Turquoise)
                    )
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text("Фон чата", color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WALLPAPER_PRESETS.forEachIndexed { i, (_, colors) ->
                            val on = wallpaper == "p$i"
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(colors))
                                    .border(if (on) 2.dp else 1.dp, if (on) NexoColors.Turquoise else NexoColors.CardBorder, RoundedCornerShape(12.dp))
                                    .clickable { onWallpaper("p$i") }
                                    .semantics {
                                        contentDescription = "Вариант фона чата ${i + 1}"
                                        role = Role.Button
                                        this.selected = on
                                    }
                            )
                        }
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NexoColors.GraphiteCard)
                                .border(
                                    if (wallpaper?.startsWith("f:") == true) 2.dp else 1.dp,
                                    if (wallpaper?.startsWith("f:") == true) NexoColors.Turquoise else NexoColors.CardBorder,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { photoPicker.launch("image/*") },
                            contentAlignment = Alignment.Center
                        ) { Text("Фото", color = NexoColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        if (wallpaper != null) {
                            Text(
                                "Сбросить",
                                color = NexoColors.Turquoise,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onWallpaper(null) }
                                    .padding(horizontal = 10.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text("Цвет моих сообщений", color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        BUBBLE_COLOR_PRESETS.forEach { hex ->
                            val selected = bubbleColorHex == hex
                            Box(
                                Modifier.size(32.dp).clip(CircleShape)
                                    .background(Color(android.graphics.Color.parseColor(hex)))
                                    .border(if (selected) 3.dp else 1.dp, if (selected) NexoColors.Turquoise else NexoColors.CardBorder, CircleShape)
                                    .clickable { onBubbleColor(hex) }
                                    .semantics {
                                        contentDescription = "Цвет моих сообщений ${BUBBLE_COLOR_PRESETS.indexOf(hex) + 1}"
                                        role = Role.Button
                                        this.selected = selected
                                    }
                            )
                        }
                        Text(
                            "Сброс",
                            color = NexoColors.Turquoise,
                            fontSize = 12.sp,
                            modifier = Modifier.clickable { onBubbleColor(null) }.padding(6.dp)
                        )
                    }
                }
                ScrollableTabRow(
                    selectedTabIndex = tab.coerceIn(0, tabs.lastIndex),
                    containerColor = NexoColors.DeepNavy,
                    contentColor = NexoColors.Turquoise,
                    edgePadding = 8.dp
                ) {
                    tabs.forEachIndexed { i, title ->
                        val shown = when (title) {
                            "Фото" -> "Фото (${photos.size})"
                            "Файлы" -> "Файлы (${files.size})"
                            "Ссылки" -> "Ссылки (${links.size})"
                            "Закрепы" -> "Закрепы (${pins.size})"
                            else -> title
                        }
                        Tab(
                            selected = tab == i,
                            onClick = { tab = i },
                            text = {
                                Text(
                                    shown,
                                    color = if (tab == i) NexoColors.Turquoise else NexoColors.TextSecondary,
                                    fontWeight = FontWeight.SemiBold, fontSize = 14.sp
                                )
                            }
                        )
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (tabs.getOrNull(tab)) {
                        "Участники" -> LazyColumn(contentPadding = PaddingValues(12.dp)) {
                            items(members, key = { it.id }) { m ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    NexoAvatar(initials = m.initials, accentColor = m.avatarColor, size = 40.dp, isOnline = m.isOnline)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            m.name + if (m.isCurrentUser) " (вы)" else "",
                                            color = NexoColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(m.status, color = NexoColors.TextSecondary, fontSize = 12.sp)
                                            if (m.role != com.nexo.family.model.MemberRole.MEMBER) {
                                                Surface(
                                                    color = if (m.role == com.nexo.family.model.MemberRole.OWNER)
                                                        NexoColors.Turquoise.copy(alpha = 0.16f)
                                                    else NexoColors.GraphiteCard,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        m.role.label,
                                                        color = if (m.role == com.nexo.family.model.MemberRole.OWNER)
                                                            NexoColors.Turquoise else NexoColors.TextSecondary,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        "Фото" -> if (photos.isEmpty()) EmptyTab("Фото пока нет") else LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 104.dp),
                            contentPadding = PaddingValues(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(photos, key = { it.id }) { m ->
                                val bytes = m.mediaPath?.let { mediaCache[it] }
                                val isVideo = m.mediaMime?.startsWith("video/") == true
                                Box(
                                    Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                                        .background(NexoColors.GraphiteCard)
                                        .border(1.dp, NexoColors.CardBorder.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                        .clickable { onDismiss(); onJump(m.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (bytes != null && isGifBytes(bytes)) {
                                        AnimatedGifView(bytes = bytes, modifier = Modifier.fillMaxSize())
                                    } else if (bytes != null) {
                                        val bmp = remember(bytes) {
                                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                        }
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp,
                                                contentDescription = if (isVideo) "Видео из чата" else "Фото из чата",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(PhotoLibrary, contentDescription = "Превью недоступно", tint = NexoColors.TextSecondary)
                                        }
                                    } else {
                                        Icon(PhotoLibrary, contentDescription = "Загрузка превью", tint = NexoColors.TextSecondary)
                                    }
                                    if (isVideo) {
                                        Icon(
                                            PlayCircleFilled,
                                            contentDescription = "Видео",
                                            tint = Color.White,
                                            modifier = Modifier.size(34.dp)
                                                .align(Alignment.BottomEnd)
                                                .padding(6.dp)
                                        )
                                    }
                                }
                            }
                        }
                        "Файлы" -> if (files.isEmpty()) EmptyTab("Файлов пока нет") else LazyColumn(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(files, key = { it.id }) { m ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(NexoColors.GraphiteCard)
                                        .border(1.dp, NexoColors.CardBorder.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                        .clickable { onOpenFile(m) }
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
                                            .background(NexoColors.Turquoise.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Description, contentDescription = "Документ", tint = NexoColors.Turquoise)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            m.mediaName ?: "Документ",
                                            color = NexoColors.TextPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${m.senderName} • ${listOf(m.dateLabel, m.time).filter { it.isNotBlank() }.joinToString(" ")}",
                                            color = NexoColors.TextSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Открыть файл", tint = NexoColors.TextSecondary)
                                }
                            }
                        }
                        "Ссылки" -> if (links.isEmpty()) EmptyTab("Ссылок пока нет") else LazyColumn(contentPadding = PaddingValues(12.dp)) {
                            items(links, key = { it.first }) { (url, who) ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                        .clickable { LinkOpener.open(context, url) }.padding(vertical = 10.dp, horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Link, null, tint = NexoColors.Turquoise)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(url, color = NexoColors.Turquoise, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(who, color = NexoColors.TextSecondary, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        else -> if (pins.isEmpty()) EmptyTab("Закреплённых сообщений нет") else LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(pins, key = { it.id }) { m ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                        .background(NexoColors.GraphiteCard)
                                        .clickable { onDismiss(); onJump(m.id) }
                                        .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.PushPin, null, tint = NexoColors.Turquoise)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(m.senderName, color = NexoColors.Turquoise, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text(
                                            when (m.kind) {
                                                MessageKind.TEXT -> replySnippet(m)
                                                MessageKind.PHOTO -> "📷 Фото"
                                                MessageKind.VOICE -> "🎤 Голосовое сообщение"
                                                MessageKind.FILE -> "📎 " + (m.mediaName ?: "Файл")
                                            },
                                            color = NexoColors.TextPrimary, fontSize = 14.sp,
                                            maxLines = 2, overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            listOf(m.dateLabel, m.time).filter { it.isNotBlank() }.joinToString(" • "),
                                            color = NexoColors.TextSecondary, fontSize = 11.sp
                                        )
                                    }
                                    TextButton(
                                        onClick = { onTogglePin(m.id) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("Открепить", color = NexoColors.TextSecondary, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = NexoColors.GraphiteCard,
            title = { Text("Название семейного чата", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it.take(60) },
                    singleLine = true,
                    label = { Text("Название") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = NexoColors.TextPrimary,
                        unfocusedTextColor = NexoColors.TextPrimary,
                        focusedBorderColor = NexoColors.Turquoise,
                        unfocusedBorderColor = NexoColors.CardBorder
                    )
                )
            },
            confirmButton = {
                TextButton(
                    enabled = titleDraft.trim().isNotEmpty() && titleDraft.trim() != chat.title,
                    onClick = { showRenameDialog = false; onRename(titleDraft.trim()) }
                ) { Text("Сохранить", color = NexoColors.Turquoise) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Отмена", color = NexoColors.TextSecondary) }
            }
        )
    }
}

private val BUBBLE_COLOR_PRESETS = listOf(
    "#245C79", "#285C4D", "#604A83", "#76502E", "#9A405B"
)

@Composable
private fun EmptyTab(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(NexoColors.GraphiteCard), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(28.dp))
            }
            Text(text, color = NexoColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("Здесь появится содержимое, когда им поделятся в чате", color = NexoColors.TextSecondary, fontSize = 12.sp)
        }
    }
}
