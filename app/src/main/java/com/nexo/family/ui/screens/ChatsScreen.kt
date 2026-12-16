package com.nexo.family.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.nexo.family.ui.theme.ChatFolder
import com.nexo.family.ui.theme.ChatPrefs
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.model.ChatPreview
import com.nexo.family.ui.components.NexoAvatar
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.components.NexoEmptyState
import com.nexo.family.ui.components.SectionLabel
import com.nexo.family.ui.theme.NexoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsScreen(
    chats: List<ChatPreview>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onChatClick: (String) -> Unit,
    onRefresh: () -> Unit = {}
) {
    var isRefreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf(0) }
    val folderList = ChatPrefs.folders
    var editingFolder by remember { mutableStateOf<ChatFolder?>(null) }
    var creatingFolder by remember { mutableStateOf(false) }
    var menuChat by remember { mutableStateOf<ChatPreview?>(null) }
    val archivedIds = ChatPrefs.archivedChats
    val visible = chats.filter { it.id !in archivedIds }
    val byFilter = when {
        filter == 1 -> visible.filter { it.isFamilyChat }
        filter == 2 -> visible.filter { !it.isFamilyChat }
        filter == 3 -> visible.filter { it.unreadCount > 0 }
        filter == 4 -> chats.filter { it.id in archivedIds }
        filter >= 5 -> folderList.getOrNull(filter - 5)?.let { f -> visible.filter { it.id in f.chatIds } } ?: visible
        else -> visible
    }
    menuChat?.let { target ->
        ChatActionsDialog(
            chat = target,
            pinned = target.isPinned || target.id in ChatPrefs.pinnedChats,
            archived = target.id in archivedIds,
            muted = ChatPrefs.isChatMuted(target.id),
            onPin = {
                ChatPrefs.updateChatPinned(target.id, target.id !in ChatPrefs.pinnedChats)
                menuChat = null
            },
            onMute = {
                ChatPrefs.updateChatMuted(target.id, !ChatPrefs.isChatMuted(target.id))
                menuChat = null
            },
            onArchive = {
                ChatPrefs.updateChatArchived(target.id, target.id !in archivedIds)
                menuChat = null
            },
            onDismiss = { menuChat = null }
        )
    }
    if (creatingFolder) {
        FolderDialog(
            initial = null,
            chats = chats,
            onSave = { ChatPrefs.saveFolder(it); creatingFolder = false },
            onDelete = null,
            onDismiss = { creatingFolder = false }
        )
    }
    editingFolder?.let { f ->
        FolderDialog(
            initial = f,
            chats = chats,
            onSave = { ChatPrefs.saveFolder(it); editingFolder = null },
            onDelete = {
                ChatPrefs.deleteFolder(f.id)
                if (filter >= 5) filter = 0
                editingFolder = null
            },
            onDismiss = { editingFolder = null }
        )
    }

    val filtered = if (searchQuery.isBlank()) {
        byFilter
    } else {
        byFilter.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.lastMessage.contains(searchQuery, ignoreCase = true)
        }
    }
    val isPin: (ChatPreview) -> Boolean = { it.isPinned || it.id in ChatPrefs.pinnedChats }
    val pinned = filtered.filter(isPin)
    val others = filtered.filterNot(isPin)

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            scope.launch {
                isRefreshing = true
                onRefresh()
                delay(600)
                isRefreshing = false
            }
        },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Чаты",
                        color = NexoColors.TextPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.7).sp
                    )
                    Surface(color = NexoColors.TurquoiseDim, shape = RoundedCornerShape(12.dp)) {
                        Text(
                            text = "${filtered.size} чатов",
                            color = NexoColors.Turquoise,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Text(
                    text = "Общение с семьёй и близкими в одном месте",
                    color = NexoColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text("Поиск по чатам и сообщениям", color = NexoColors.TextSecondary, fontSize = 14.sp)
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = NexoColors.TextSecondary)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Очистить", tint = NexoColors.TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = NexoColors.GraphiteCard,
                    unfocusedContainerColor = NexoColors.GraphiteCard,
                    focusedBorderColor = NexoColors.Turquoise,
                    unfocusedBorderColor = NexoColors.CardBorder,
                    focusedTextColor = NexoColors.TextPrimary,
                    unfocusedTextColor = NexoColors.TextPrimary
                )
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val titles = listOf("Все", "Семья", "Личные", "Непрочитанные", "Архив") + folderList.map { it.name }
                titles.forEachIndexed { i, title ->
                    val isSelected = filter == i
                    Text(
                        text = title,
                        color = if (isSelected) NexoColors.OnAccent else NexoColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isSelected) NexoColors.Turquoise else NexoColors.GraphiteCard)
                            .pointerInput(i, folderList.size) {
                                detectTapGestures(
                                    onTap = { filter = i },
                                    onLongPress = { if (i >= 5) editingFolder = folderList.getOrNull(i - 5) }
                                )
                            }
                            .semantics {
                                selected = isSelected
                                onClick(label = if (isSelected) "Выбран фильтр $title" else "Выбрать фильтр $title") {
                                    filter = i
                                    true
                                }
                                if (i >= 5) {
                                    onLongClick(label = "Изменить папку $title") {
                                        editingFolder = folderList.getOrNull(i - 5)
                                        true
                                    }
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
                Text(
                    text = "＋ Папка",
                    color = NexoColors.Turquoise,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(NexoColors.GraphiteCard)
                        .clickable(
                            onClickLabel = "Создать папку чатов",
                            onClick = { creatingFolder = true }
                        )
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        val missedChats = chats.filter { it.hasMissedCall }
        val missedCount = missedChats.size
        val firstMissedChat = missedChats.firstOrNull()
        if (missedCount > 0 && searchQuery.isBlank()) {
            item {
                NexoCard(
                    containerColor = NexoColors.DangerRed.copy(alpha = 0.12f),
                    borderColor = NexoColors.DangerRed.copy(alpha = 0.35f),
                    onClick = {
                        firstMissedChat?.let { onChatClick(it.id) }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(NexoColors.DangerRed.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PhoneMissed, contentDescription = null, tint = NexoColors.DangerRed, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (missedCount == 1) "Пропущенный вызов" else "$missedCount чатов с пропущенными вызовами", color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(firstMissedChat?.title ?: "Откройте чат, чтобы посмотреть вызов", color = NexoColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = NexoColors.TextSecondary)
                    }
                }
            }
        }

        if (pinned.isNotEmpty()) {
            item { SectionLabel("Закреплённые", "${pinned.size}") }
            items(pinned, key = { it.id }) { chat ->
                Box(Modifier.animateItem()) {
                    ChatRowCard(
                        chat = chat,
                        pinned = true,
                        muted = ChatPrefs.isChatMuted(chat.id),
                        onClick = { onChatClick(chat.id) },
                        onLongPress = { menuChat = chat }
                    )
                }
            }
        }

        if (others.isNotEmpty()) {
            item { SectionLabel("Недавние чаты", "${others.size}") }
            items(others, key = { it.id }) { chat ->
                Box(Modifier.animateItem()) {
                    ChatRowCard(
                        chat = chat,
                        pinned = false,
                        muted = ChatPrefs.isChatMuted(chat.id),
                        onClick = { onChatClick(chat.id) },
                        onLongPress = { menuChat = chat }
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            NexoCard(
                containerColor = NexoColors.TurquoiseDim.copy(alpha = 0.35f),
                borderColor = NexoColors.Turquoise.copy(alpha = 0.3f)
            ) {
                Row(
                    modifier = Modifier.padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Личное семейное пространство",
                            color = NexoColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Только приглашённые близкие • без рекламы и открытых чатов",
                            color = NexoColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                val emptyTitle = when {
                    searchQuery.isNotBlank() -> "Ничего не найдено"
                    filter == 1 -> "Семейных чатов пока нет"
                    filter == 2 -> "Личных чатов пока нет"
                    filter == 3 -> "Нет непрочитанных сообщений"
                    filter == 4 -> "Архив пуст"
                    filter >= 5 -> "В этой папке пока нет чатов"
                    else -> "Чатов пока нет"
                }
                val emptySubtitle = when {
                    searchQuery.isNotBlank() -> "Попробуйте изменить поисковый запрос"
                    filter == 3 -> "Новые сообщения появятся здесь"
                    filter == 4 -> "Чаты, отправленные в архив, будут отображаться здесь"
                    filter >= 5 -> "Добавьте чаты в эту папку через её настройки"
                    else -> "Начните переписку с семьёй"
                }
                NexoEmptyState(
                    icon = Icons.Rounded.Forum,
                    title = emptyTitle,
                    subtitle = emptySubtitle
                )
                if (searchQuery.isNotBlank()) {
                    TextButton(
                        onClick = { onSearchChange("") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Очистить поиск", color = NexoColors.Turquoise)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun ChatRowCard(
    chat: ChatPreview,
    pinned: Boolean,
    muted: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    NexoCard(
        containerColor = if (chat.unreadCount > 0) NexoColors.GraphiteElevated else NexoColors.GraphiteCard,
        borderColor = if (chat.unreadCount > 0) NexoColors.Turquoise.copy(alpha = 0.28f)
            else NexoColors.CardBorder.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(chat.id) {
                    detectTapGestures(onTap = { onClick() }, onLongPress = { onLongPress() })
                }
                .semantics {
                    contentDescription = "Чат: ${chat.title}"
                    onClick(label = "Открыть чат ${chat.title}") {
                        onClick()
                        true
                    }
                    onLongClick(label = "Действия чата ${chat.title}") {
                        onLongPress()
                        true
                    }
                }
                .padding(horizontal = 13.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexoAvatar(
                initials = chat.initials,
                accentColor = chat.accentColor,
                size = 56.dp,
                isOnline = chat.isOnline,
                avatarBytes = chat.avatarBytes
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = chat.title,
                        color = NexoColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (chat.isFamilyChat) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            color = NexoColors.TurquoiseDim,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Семья",
                                color = NexoColors.Turquoise,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (muted) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = "Уведомления выключены",
                            tint = NexoColors.TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (pinned) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Закреплён",
                            tint = NexoColors.TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = chat.lastMessage,
                    color = if (chat.hasMissedCall) NexoColors.DangerRed else NexoColors.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = chat.time,
                    color = if (chat.unreadCount > 0) NexoColors.Turquoise else NexoColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = if (chat.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal
                )
                Spacer(Modifier.height(8.dp))
                if (chat.unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                            .clip(CircleShape)
                            .background(NexoColors.Turquoise)
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = chat.unreadCount.toString(),
                            color = NexoColors.OnAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.DoneAll,
                        contentDescription = "Прочитано",
                        tint = NexoColors.SuccessGreen,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/** Меню чата по долгому нажатию: закрепить, заглушить, архив. */
@Composable
private fun ChatActionsDialog(
    chat: ChatPreview,
    pinned: Boolean,
    archived: Boolean,
    muted: Boolean,
    onPin: () -> Unit,
    onMute: () -> Unit,
    onArchive: () -> Unit,
    onDismiss: () -> Unit
) {
    @Composable
    fun Row2(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, onClick: () -> Unit) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 6.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = NexoColors.TextPrimary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(16.dp))
            Text(title, color = NexoColors.TextPrimary, fontSize = 16.sp)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NexoColors.GraphiteCard,
        shape = RoundedCornerShape(22.dp),
        title = { Text(chat.title, color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1) },
        text = {
            Column {
                if (!chat.isPinned) {
                    Row2(Icons.Rounded.PushPin, if (pinned) "Открепить чат" else "Закрепить чат", onPin)
                }
                Row2(
                    if (muted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                    if (muted) "Включить уведомления" else "Выключить уведомления",
                    onMute
                )
                if (!chat.isFamilyChat) {
                    Row2(Icons.Rounded.Archive, if (archived) "Вернуть из архива" else "В архив", onArchive)
                }
            }
        },
        confirmButton = {}
    )
}
