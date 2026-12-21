package com.nexo.family.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nexo.family.data.MessagePayload
import com.nexo.family.data.Translator
import com.nexo.family.data.VoiceMediaHelper
import com.nexo.family.model.ChatMessage
import com.nexo.family.model.ChatPreview
import com.nexo.family.model.FamilyMember
import com.nexo.family.model.MessageKind
import com.nexo.family.ui.components.rememberDecodedImage
import com.nexo.family.ui.components.AnimatedGifView
import com.nexo.family.ui.components.LinkPreviewCard
import com.nexo.family.ui.components.NexoAvatar
import com.nexo.family.ui.components.NexoMediaPanel
import com.nexo.family.ui.components.firstLinkIn
import com.nexo.family.ui.components.imageAspect
import com.nexo.family.ui.components.isGifBytes
import com.nexo.family.ui.theme.ChatPrefs
import com.nexo.family.ui.theme.NexoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val GAME_INVITE_PREFIX = "krug://game-invite/"

private fun gameInviteSlug(text: String): String? {
    val slug = if (text.startsWith(GAME_INVITE_PREFIX)) {
        text.removePrefix(GAME_INVITE_PREFIX)
    } else {
        when (text.trim()) {
            "Приглашение в игру: Крестики-нолики" -> "tic_tac_toe"
            "Приглашение в игру: Шахматы" -> "chess"
            "Приглашение в игру: Шашки" -> "checkers"
            "Приглашение в игру: Морской бой" -> "battleship"
            else -> return null
        }
    }
    return slug.substringBefore('/').takeIf { it in setOf("tic_tac_toe", "chess", "checkers", "battleship") }
}

private fun gameInviteSessionId(text: String): String? {
    if (!text.startsWith(GAME_INVITE_PREFIX)) return null
    val id = text.removePrefix(GAME_INVITE_PREFIX).substringAfter('/', "")
    return id.takeIf { it.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}")) }
}

private fun gameInviteTitle(slug: String): String = when (slug) {
    "tic_tac_toe" -> "Крестики-нолики"
    "chess" -> "Шахматы"
    "checkers" -> "Шашки"
    "battleship" -> "Морской бой"
    else -> "Игра"
}


@Composable
fun ChatDetailScreen(
    chat: ChatPreview,
    messages: List<ChatMessage>,
    mediaCache: Map<String, ByteArray>,
    playingVoiceId: String?,
    voicePlaybackSpeed: Float,
    isUploadingMedia: Boolean,
    voiceHelper: VoiceMediaHelper,
    onBack: () -> Unit,
    onSendMessage: (String, MessagePayload.Reply?) -> Unit,
    onSendPhoto: (Uri) -> Unit,
    onSendFile: (Uri) -> Unit,
    onSendGif: (ByteArray) -> Unit = {},
    onSendVoice: (ByteArray, String) -> Unit,
    onSendCircle: (Uri) -> Unit,
    onToggleVoicePlay: (ChatMessage) -> Unit,
    onCycleVoiceSpeed: () -> Unit,
    onOpenFile: (ChatMessage) -> Unit,
    onEditMessage: (messageId: String, newText: String) -> Unit = { _, _ -> },
    onDeleteMessage: (messageId: String) -> Unit = {},
    onRetryMessage: (messageId: String) -> Unit = {},
    hasOlderMessages: Boolean = false,
    isLoadingOlderMessages: Boolean = false,
    onLoadOlderMessages: () -> Unit = {},
    onCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    chats: List<ChatPreview> = emptyList(),
    members: List<FamilyMember> = emptyList(),
    onForward: (String, List<ChatMessage>) -> Unit = { _, _ -> },
    onToggleReaction: (String, String) -> Unit = { _, _ -> },
    onTogglePin: (String) -> Unit = {},
    onRenameChat: (String, String) -> Unit = { _, _ -> },
    onSetChatAvatar: (String, Uri) -> Unit = { _, _ -> },
    onSaveChatBubbleColor: (String, String?) -> Unit = { _, _ -> },
    onOpenGame: (String) -> Unit = {},
    onOpenOnlineGame: (String, String) -> Unit = { _, _ -> },
    onCreateGameInvite: (String) -> Unit = {},
    onlineGameError: String? = null
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }
    var showAttachDialog by remember { mutableStateOf(false) }
    var showGifPicker by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var showChatActionsMenu by remember { mutableStateOf(false) }
    var showGameInviteDialog by remember { mutableStateOf(false) }
    var showTtlDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    val scheduleVm: com.nexo.family.viewmodel.NexoViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    var showPinnedDialog by remember { mutableStateOf(false) }
    var showEmoji by remember { mutableStateOf(false) }
    var showMediaPanel by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    var forwardList by remember { mutableStateOf<List<ChatMessage>?>(null) }
    val seenIds = remember { mutableSetOf<String>() }
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(260)) }
    var isRecording by remember { mutableStateOf(false) }
    var showCircle by remember { mutableStateOf(false) }
    if (showCircle) CircleRecorderDialog(onSend = onSendCircle, onDismiss = { showCircle = false })
    var menuMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var replyTo by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var pendingDelete by remember { mutableStateOf<List<ChatMessage>?>(null) }
    var highlightId by remember { mutableStateOf<String?>(null) }
    val selectionMode = selectedIds.isNotEmpty()
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val pinnedMsgs = remember(messages) { messages.filter { it.isPinned } }
    val rawMineBubbleColor = ChatPrefs.bubbleColors[chat.id]
    val mineBubbleColor = remember(chat.id, rawMineBubbleColor) {
        rawMineBubbleColor?.let {
            runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull()
        }
    }
    val jumpToMessage: (String) -> Unit = { id ->
        val idx = messages.indexOfFirst { it.id == id }
        if (idx >= 0) {
            scope.launch {
                listState.animateScrollToItem(idx)
                highlightId = id
                delay(1100)
                highlightId = null
            }
        }
    }
    BackHandler(enabled = selectionMode) { selectedIds = emptySet() }
    BackHandler(enabled = replyTo != null && !selectionMode) { replyTo = null }

    var searchMode by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchIndex by remember { mutableStateOf(0) }
    val translations = remember { mutableStateMapOf<String, String>() }
    val matches = remember(messages, searchQuery) {
        val query = searchQuery.trim()
        if (query.length < 2) {
            emptyList()
        } else {
            messages.filter { message ->
                message.text.contains(query, ignoreCase = true) ||
                    message.senderName.contains(query, ignoreCase = true) ||
                    (message.mediaName?.contains(query, ignoreCase = true) == true)
            }.map { it.id }
        }
    }
    val goToMatch: (Int) -> Unit = { i ->
        val id = matches.getOrNull(i)
        if (id != null) {
            val idx = messages.indexOfFirst { it.id == id }
            if (idx >= 0) {
                highlightId = id
                scope.launch { listState.animateScrollToItem(idx) }
            }
        }
    }
    LaunchedEffect(matches) {
        if (matches.isNotEmpty()) {
            searchIndex = matches.lastIndex
            goToMatch(searchIndex)
        } else {
            highlightId = null
        }
    }

    // When searching, fetch older pages until the full chat history has been checked.
    // The cursor guard prevents an endless retry if a page request fails.
    var lastSearchLoad by remember { mutableStateOf<Pair<String, Int>?>(null) }
    LaunchedEffect(searchMode, searchQuery, messages.size, hasOlderMessages, isLoadingOlderMessages) {
        val query = searchQuery.trim().lowercase()
        if (!searchMode || query.length < 2) {
            lastSearchLoad = null
            return@LaunchedEffect
        }
        val cursor = query to messages.size
        if (hasOlderMessages && !isLoadingOlderMessages && lastSearchLoad != cursor) {
            lastSearchLoad = cursor
            onLoadOlderMessages()
        }
    }
    BackHandler(enabled = searchMode && !selectionMode) {
        searchMode = false
        searchQuery = ""
        highlightId = null
    }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var recordSeconds by remember { mutableIntStateOf(0) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onSendPhoto(uri)
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onSendFile(uri)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (voiceHelper.startRecording()) {
                recordSeconds = 0
                isRecording = true
            }
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            while (isRecording) {
                delay(1000)
                recordSeconds += 1
            }
        }
    }

    // Read the latest recording state when this screen is disposed.
    // DisposableEffect(Unit) otherwise captures the initial value (usually false).
    val latestIsRecording = rememberUpdatedState(isRecording)
    DisposableEffect(Unit) {
        onDispose {
            if (latestIsRecording.value) {
                voiceHelper.stopRecording(deleteFile = true)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = enter.value
                translationX = (1f - enter.value) * 48.dp.toPx()
            }
            .background(NexoColors.DeepNavy)
    ) {
        // Chat Top Bar
        Surface(color = NexoColors.DeepNavy) {
            Column {
                if (searchMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            searchMode = false
                            searchQuery = ""
                            highlightId = null
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Закрыть поиск", tint = NexoColors.TextPrimary)
                        }
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("Текст, имя или название файла", color = NexoColors.TextSecondary) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = {
                                        searchQuery = ""
                                        highlightId = null
                                        searchIndex = 0
                                    }) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Очистить поиск",
                                            tint = NexoColors.TextSecondary
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = NexoColors.GraphiteCard,
                                unfocusedContainerColor = NexoColors.GraphiteCard,
                                focusedBorderColor = NexoColors.Turquoise.copy(alpha = 0.75f),
                                unfocusedBorderColor = NexoColors.CardBorder.copy(alpha = 0.45f),
                                focusedTextColor = NexoColors.TextPrimary,
                                unfocusedTextColor = NexoColors.TextPrimary
                            )
                        )
                        Text(
                            text = if (matches.isEmpty()) "0" else "${searchIndex + 1}/${matches.size}",
                            color = NexoColors.TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        IconButton(onClick = {
                            if (matches.isNotEmpty()) {
                                searchIndex = (searchIndex - 1 + matches.size) % matches.size
                                goToMatch(searchIndex)
                            }
                        }) {
                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Выше", tint = NexoColors.TextPrimary)
                        }
                        IconButton(onClick = {
                            if (matches.isNotEmpty()) {
                                searchIndex = (searchIndex + 1) % matches.size
                                goToMatch(searchIndex)
                            }
                        }) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Ниже", tint = NexoColors.TextPrimary)
                        }
                    }
                } else if (selectionMode) {
                    val picked = messages.filter { it.id in selectedIds }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Отменить выбор", tint = NexoColors.TextPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Выбрано: ${selectedIds.size}",
                                color = NexoColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            TextButton(
                                onClick = {
                                    val loadedIds = messages.filterNot { it.id.startsWith("temp_") }.map { it.id }.toSet()
                                    selectedIds = if (loadedIds.isNotEmpty() && selectedIds.containsAll(loadedIds)) {
                                        emptySet()
                                    } else {
                                        loadedIds
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    if (messages.isNotEmpty() && selectedIds.containsAll(messages.filterNot { it.id.startsWith("temp_") }.map { it.id })) "Снять выбор" else "Выбрать загруженные",
                                    color = NexoColors.Turquoise,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                        IconButton(onClick = {
                            val copied = picked.mapNotNull { message ->
                                when (message.kind) {
                                    MessageKind.TEXT -> (friendlyGameInviteText(message.text) ?: message.text).takeIf { it.isNotBlank() }
                                    MessageKind.PHOTO -> "[Фото]"
                                    MessageKind.VOICE -> "[Голосовое сообщение]"
                                    MessageKind.FILE -> "[Файл: ${message.mediaName ?: "без названия"}]"
                                }
                            }.joinToString("\n")
                            if (copied.isNotBlank()) {
                                clipboard.setText(AnnotatedString(copied))
                                Toast.makeText(context, "Скопировано: ${picked.size}", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "В выбранных сообщениях нет содержимого для копирования", Toast.LENGTH_SHORT).show()
                            }
                            selectedIds = emptySet()
                        }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Копировать", tint = NexoColors.TextPrimary)
                        }
                        IconButton(onClick = {
                            val shouldUnpin = picked.isNotEmpty() && picked.all { it.isPinned }
                            picked.filter { it.isPinned != !shouldUnpin }.forEach { onTogglePin(it.id) }
                            selectedIds = emptySet()
                            Toast.makeText(
                                context,
                                if (shouldUnpin) "Сообщения откреплены" else "Сообщения закреплены",
                                Toast.LENGTH_SHORT
                            ).show()
                        }) {
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = "Закрепить или открепить",
                                tint = if (picked.any { it.isPinned }) NexoColors.Turquoise else NexoColors.TextPrimary
                            )
                        }
                        IconButton(onClick = { forwardList = picked }) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Переслать", tint = NexoColors.TextPrimary)
                        }
                        val deletable = picked.filter { it.isMine && !it.id.startsWith("temp_") }
                        if (deletable.isNotEmpty()) {
                            IconButton(onClick = {
                                pendingDelete = deletable
                            }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Удалить", tint = NexoColors.DangerRed)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 4.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Назад",
                                tint = NexoColors.TextPrimary
                            )
                        }
                        NexoAvatar(
                            initials = chat.initials,
                            accentColor = chat.accentColor,
                            size = 34.dp,
                            isOnline = chat.isOnline,
                            avatarBytes = chat.avatarBytes
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f).clickable { showInfo = true }) {
                            Text(
                                text = chat.title,
                                color = NexoColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (chat.isFamilyChat) "Общий семейный чат" else if (chat.isOnline) "В сети" else "Личная переписка",
                                color = if (chat.isOnline) NexoColors.SuccessGreen else NexoColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showChatActionsMenu = true },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.MoreVert,
                                    contentDescription = "Действия чата",
                                    tint = NexoColors.TextPrimary
                                )
                            }
                            DropdownMenu(
                                expanded = showChatActionsMenu,
                                onDismissRequest = { showChatActionsMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Информация о чате") },
                                    leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                    onClick = { showChatActionsMenu = false; showInfo = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Поиск по переписке") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    onClick = { showChatActionsMenu = false; searchMode = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Общие медиа") },
                                    leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, contentDescription = null) },
                                    onClick = { showChatActionsMenu = false; showMediaPanel = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Исчезающие сообщения") },
                                    leadingIcon = { Icon(Icons.Rounded.Timer, contentDescription = null) },
                                    onClick = { showChatActionsMenu = false; showTtlDialog = true }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Пригласить в игру") },
                                    leadingIcon = { Icon(Icons.Rounded.SportsEsports, contentDescription = null) },
                                    onClick = { showChatActionsMenu = false; showGameInviteDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Аудиозвонок") },
                                    leadingIcon = { Icon(Icons.Rounded.Call, contentDescription = null) },
                                    onClick = { showChatActionsMenu = false; onCallClick() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Видеозвонок") },
                                    leadingIcon = { Icon(Icons.Rounded.Videocam, contentDescription = null) },
                                    onClick = { showChatActionsMenu = false; onVideoCallClick() }
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.38f))
            }
        }

        if (isUploadingMedia) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = NexoColors.Turquoise,
                trackColor = NexoColors.GraphiteCard
            )
        }

        var initialScrolled by remember { mutableStateOf(false) }
        var previousMessageCount by remember { mutableIntStateOf(messages.size) }
        var previousLastMessageId by remember { mutableStateOf(messages.lastOrNull()?.id) }
        LaunchedEffect(messages.size, messages.lastOrNull()?.id) {
            if (messages.isEmpty()) {
                previousMessageCount = 0
                previousLastMessageId = null
                return@LaunchedEffect
            }
            if (!initialScrolled) {
                listState.scrollToItem(messages.size - 1)
                initialScrolled = true
                previousMessageCount = messages.size
                previousLastMessageId = messages.last().id
                return@LaunchedEffect
            }

            // Prepending older history changes the count but keeps the last message.
            // Only treat a changed tail as a new message when the list did not shrink.
            val lastMessageChanged = messages.last().id != previousLastMessageId
            val isNewTail = lastMessageChanged && messages.size >= previousMessageCount
            previousMessageCount = messages.size
            previousLastMessageId = messages.last().id

            if (isNewTail) {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                if (lastVisible >= messages.size - 3 || messages.last().isMine) {
                    listState.animateScrollToItem(messages.size - 1)
                }
            }
        }
        var olderLoadArmed by remember { mutableStateOf(true) }
        var scrollAnchorId by remember { mutableStateOf<String?>(null) }
        var scrollAnchorOffset by remember { mutableIntStateOf(0) }
        var previousFirstMessageId by remember { mutableStateOf(messages.firstOrNull()?.id) }

        // Keep the first visible message anchored while an older page is prepended.
        LaunchedEffect(messages.firstOrNull()?.id, isLoadingOlderMessages) {
            val currentFirstId = messages.firstOrNull()?.id
            val previousFirstId = previousFirstMessageId
            val prependedHistory = currentFirstId != null && previousFirstId != null &&
                currentFirstId != previousFirstId
            if (prependedHistory && scrollAnchorId != null) {
                // Wait until the loading row is removed so message indices match the list.
                if (isLoadingOlderMessages) return@LaunchedEffect
                val anchorId = scrollAnchorId
                val anchorOffset = scrollAnchorOffset
                withFrameNanos { }
                val newIndex = messages.indexOfFirst { it.id == anchorId }
                if (newIndex >= 0) {
                    listState.scrollToItem(newIndex, -anchorOffset)
                }
                scrollAnchorId = null
            }
            previousFirstMessageId = currentFirstId
        }

        LaunchedEffect(listState.firstVisibleItemIndex, messages.size, hasOlderMessages, isLoadingOlderMessages) {
            if (listState.firstVisibleItemIndex > 1) olderLoadArmed = true
            if (listState.firstVisibleItemIndex <= 1 && olderLoadArmed && hasOlderMessages && !isLoadingOlderMessages) {
                val anchor = listState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                    val key = item.key?.toString()
                    key != null && key != "older_loading" && messages.any { it.id == key }
                }
                scrollAnchorId = anchor?.key?.toString()
                scrollAnchorOffset = anchor?.offset ?: 0
                olderLoadArmed = false
                onLoadOlderMessages()
            }
        }
        val showDown by remember { derivedStateOf { listState.canScrollForward } }

        if (pinnedMsgs.isNotEmpty()) {
            PinnedBanner(
                count = pinnedMsgs.size,
                snippet = replySnippet(pinnedMsgs.last()),
                onClick = { showPinnedDialog = true }
            )
        }

        // Messages list
        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Сообщений пока нет. Напишите первым!",
                    color = NexoColors.TextSecondary,
                    fontSize = 14.sp
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                ChatWallpaper(chat.id, Modifier.matchParentSize())
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    if (isLoadingOlderMessages) {
                        item(key = "older_loading") {
                            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NexoColors.Turquoise, strokeWidth = 2.dp)
                            }
                        }
                    }
                    itemsIndexed(
                        items = messages,
                        key = { _, message -> message.id },
                        contentType = { _, message -> message.kind }
                    ) { index, msg ->
                        val prev = messages.getOrNull(index - 1)
                        val next = messages.getOrNull(index + 1)
                        val newDay = prev == null || prev.dateLabel != msg.dateLabel
                        val isFirstInGroup = newDay || prev == null ||
                            prev.isMine != msg.isMine || prev.senderName != msg.senderName
                        val isLastInGroup = next == null || next.dateLabel != msg.dateLabel ||
                            next.isMine != msg.isMine || next.senderName != msg.senderName
                        val firstTime = remember(msg.id) { seenIds.add(msg.id) }
                        Column(Modifier.animateItem()) {
                            if (newDay && msg.dateLabel.isNotBlank()) DateChip(msg.dateLabel)
                            val inviteSlug = gameInviteSlug(msg.text)
                            val bubbleMessage = if (inviteSlug != null) {
                                msg.copy(text = "Приглашение в игру · " + gameInviteTitle(inviteSlug))
                            } else msg
                            MessageBubbleItem(
                                modifier = Modifier.padding(top = if (isFirstInGroup && !newDay) 8.dp else 2.dp),
                                animateIn = firstTime,
                                msg = bubbleMessage,
                                showSender = chat.isFamilyChat && !msg.isMine,
                                isFirstInGroup = isFirstInGroup,
                                isLastInGroup = isLastInGroup,
                                selectionMode = selectionMode,
                                selected = msg.id in selectedIds,
                                highlighted = highlightId == msg.id,
                                cachedBytes = msg.mediaPath?.let { mediaCache[it] },
                                isPlayingVoice = playingVoiceId == msg.id,
                                playbackSpeed = voicePlaybackSpeed,
                                voiceHelper = voiceHelper,
                                onToggleVoicePlay = { onToggleVoicePlay(msg) },
                                onCycleVoiceSpeed = onCycleVoiceSpeed,
                                onOpenFile = { onOpenFile(msg) },
                                onClick = {
                                    if (selectionMode) {
                                        selectedIds = if (msg.id in selectedIds) selectedIds - msg.id else selectedIds + msg.id
                                    }
                                },
                                onLongPress = {
                                    if (selectionMode) {
                                        selectedIds = if (msg.id in selectedIds) selectedIds - msg.id else selectedIds + msg.id
                                    } else {
                                        menuMessage = msg
                                    }
                                },
                                onSwipeReply = { replyTo = msg },
                                onReplyClick = jumpToMessage,
                                onReact = { emoji -> onToggleReaction(msg.id, emoji) },
                                translation = translations[msg.id],
                                mineBubbleColor = mineBubbleColor
                            )
                            if (inviteSlug != null) {
                                Box(
                                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                                    contentAlignment = if (msg.isMine) Alignment.CenterEnd else Alignment.CenterStart
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            val sessionId = gameInviteSessionId(msg.text)
                                            if (sessionId != null) onOpenOnlineGame(gameInviteTitle(inviteSlug), sessionId)
                                            else onOpenGame(gameInviteTitle(inviteSlug))
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = NexoColors.Turquoise.copy(alpha = 0.16f),
                                            contentColor = NexoColors.Turquoise
                                        )
                                    ) {
                                        Icon(Icons.Rounded.SportsEsports, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Открыть режим", fontSize = 12.sp)
                                    }
                                }
                            }
                            if (msg.deliveryStatus == com.nexo.family.model.MessageDeliveryStatus.FAILED) {
                                Row(
                                    modifier = Modifier.align(if (msg.isMine) Alignment.End else Alignment.Start)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onRetryMessage(msg.id) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = NexoColors.DangerRed, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Не отправлено · Повторить", color = NexoColors.DangerRed, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = showDown,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(14.dp),
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut()
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(NexoColors.GraphiteCard)
                            .border(1.dp, NexoColors.CardBorder, CircleShape)
                            .clickable { scope.launch { listState.animateScrollToItem(messages.size - 1) } },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Вниз", tint = NexoColors.Turquoise)
                    }
                }
            }
        }

        // Input Bar or Voice Recording Bar
        Surface(color = NexoColors.DeepNavy) {
            Column {
                HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.38f))
                if (isRecording) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(NexoColors.DangerRed)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Запись: %d:%02d".format(recordSeconds / 60, recordSeconds % 60),
                                color = NexoColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                isRecording = false
                                voiceHelper.stopRecording(deleteFile = true)
                            }) {
                                Text("Отмена", color = NexoColors.DangerRed)
                            }
                            Button(
                                onClick = {
                                    isRecording = false
                                    val result = voiceHelper.stopRecording(deleteFile = false)
                                    if (result != null) {
                                        onSendVoice(result.first, result.second)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NexoColors.Turquoise,
                                    contentColor = NexoColors.OnAccent
                                )
                            ) {
                                Text("Отправить", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    replyTo?.let { r ->
                        ReplyBar(
                            name = r.senderName,
                            snippet = replySnippet(r),
                            onClose = { replyTo = null }
                        )
                    }
                    if (showEmoji) {
                        EmojiPanel(
                            onPick = { e -> draft += e },
                            onSendSticker = { e ->
                                onSendMessage(e, null)
                                showEmoji = false
                            }
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { showAttachDialog = true }) {
                            Icon(Icons.Rounded.AttachFile, contentDescription = "Вложение", tint = NexoColors.TextSecondary)
                        }
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Сообщение…", color = NexoColors.TextSecondary, fontSize = 14.sp) },
                            trailingIcon = {
                                if (draft.isNotEmpty()) {
                                    IconButton(onClick = { draft = "" }) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Очистить черновик сообщения",
                                            tint = NexoColors.TextSecondary
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(24.dp),
                            maxLines = 4,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = NexoColors.GraphiteCard,
                                unfocusedContainerColor = NexoColors.GraphiteCard,
                                focusedBorderColor = NexoColors.Turquoise.copy(alpha = 0.75f),
                                unfocusedBorderColor = NexoColors.CardBorder.copy(alpha = 0.45f),
                                focusedTextColor = NexoColors.TextPrimary,
                                unfocusedTextColor = NexoColors.TextPrimary
                            )
                        )
                        IconButton(onClick = { showEmoji = !showEmoji }) {
                            Icon(
                                Icons.Rounded.EmojiEmotions,
                                contentDescription = "Эмодзи и стикеры",
                                tint = if (showEmoji) NexoColors.Turquoise else NexoColors.TextSecondary
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        AnimatedContent(
                            targetState = draft.isBlank(),
                            transitionSpec = {
                                (fadeIn(tween(160)) + scaleIn(initialScale = 0.6f)) togetherWith
                                    (fadeOut(tween(110)) + scaleOut(targetScale = 0.6f))
                            },
                            label = "SendMicSwap"
                        ) { isEmptyDraft ->
                            if (isEmptyDraft) Row {
                                IconButton(onClick = { showCircle = true }) {
                                    Icon(Icons.Rounded.RadioButtonChecked, contentDescription = "Кружочек", tint = NexoColors.Purple)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(NexoColors.PurpleDim),
                                    contentAlignment = Alignment.Center
                                ) {
                                    IconButton(onClick = {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) {
                                            if (voiceHelper.startRecording()) {
                                                recordSeconds = 0
                                                isRecording = true
                                            }
                                        } else {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }) {
                                        Icon(Icons.Rounded.Mic, contentDescription = "Голосовое", tint = NexoColors.Purple)
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(NexoColors.Turquoise),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        Modifier.fillMaxSize().pointerInput(draft) {
                                            androidx.compose.foundation.gestures.detectTapGestures(
                                                onTap = {
                                                    val quoted = replyTo?.let { MessagePayload.Reply(it.id, it.senderName, replySnippet(it)) }
                                                    onSendMessage(draft, quoted)
                                                    draft = ""
                                                    replyTo = null
                                                },
                                                // долгое нажатие — отправить позже
                                                onLongPress = { if (draft.isNotBlank()) showScheduleDialog = true }
                                            )
                                        },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = "Отправить (удерживайте, чтобы отправить позже)",
                                            tint = NexoColors.OnAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTtlDialog) {
        var current by remember { mutableStateOf(com.nexo.family.data.ChatTtlPrefs.seconds(chat.id)) }
        AlertDialog(
            onDismissRequest = { showTtlDialog = false },
            title = { Text("Исчезающие сообщения") },
            text = {
                Column {
                    Text("Сообщения, которые вы отправите в этот чат, будут удаляться через выбранное время. Действует на ваши сообщения.", fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    listOf("Выключено" to 0, "Через 1 час" to 3600, "Через 24 часа" to 86400, "Через 7 дней" to 604800).forEach { (label, seconds) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { current = seconds; com.nexo.family.data.ChatTtlPrefs.set(chat.id, seconds) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = current == seconds, onClick = { current = seconds; com.nexo.family.data.ChatTtlPrefs.set(chat.id, seconds) })
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTtlDialog = false }) { Text("Готово") } }
        )
    }

    if (showScheduleDialog) {
        fun at(hour: Int, plusDays: Long = 0): java.time.Instant {
            val zone = java.time.ZoneId.systemDefault()
            var moment = java.time.ZonedDateTime.now(zone).withHour(hour).withMinute(0).withSecond(0).withNano(0).plusDays(plusDays)
            if (moment.isBefore(java.time.ZonedDateTime.now(zone).plusMinutes(1))) moment = moment.plusDays(1)
            return moment.toInstant()
        }
        val now = java.time.Instant.now()
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            title = { Text("Отправить позже") },
            text = {
                Column {
                    listOf(
                        "Через 15 минут" to now.plusSeconds(900),
                        "Через час" to now.plusSeconds(3600),
                        "Сегодня в 20:00" to at(20),
                        "Завтра в 9:00" to at(9, 1)
                    ).forEach { (label, moment) ->
                        Text(
                            label,
                            Modifier.fillMaxWidth().clickable {
                                val quoted = replyTo?.let { MessagePayload.Reply(it.id, it.senderName, replySnippet(it)) }
                                scheduleVm.scheduleMessage(chat.id, draft, quoted, moment)
                                draft = ""
                                replyTo = null
                                showScheduleDialog = false
                            }.padding(vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showScheduleDialog = false }) { Text("Отмена") } }
        )
    }

    if (showGameInviteDialog) {
        AlertDialog(
            onDismissRequest = { showGameInviteDialog = false },
            containerColor = NexoColors.GraphiteCard,
            title = { Text("Пригласить в игру", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Все четыре игры доступны онлайн из личной переписки. Морской бой автоматически расставляет флот.", color = NexoColors.TextSecondary, fontSize = 12.sp)
                    if (!onlineGameError.isNullOrBlank()) {
                        Text(onlineGameError, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                    TextButton(
                        onClick = {
                            onCreateGameInvite("tic_tac_toe")
                            showGameInviteDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.SportsEsports, null, tint = NexoColors.Turquoise)
                        Spacer(Modifier.width(8.dp))
                        Text("Крестики-нолики", color = NexoColors.TextPrimary)
                    }
                    TextButton(
                        onClick = {
                            onCreateGameInvite("chess")
                            showGameInviteDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Extension, null, tint = NexoColors.Turquoise)
                        Spacer(Modifier.width(8.dp))
                        Text("Шахматы", color = NexoColors.TextPrimary)
                    }
                    TextButton(
                        onClick = {
                            onCreateGameInvite("checkers")
                            showGameInviteDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Dashboard, null, tint = NexoColors.Turquoise)
                        Spacer(Modifier.width(8.dp))
                        Text("Шашки", color = NexoColors.TextPrimary)
                    }
                    TextButton(
                        onClick = {
                            onCreateGameInvite("battleship")
                            showGameInviteDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Sailing, null, tint = NexoColors.Turquoise)
                        Spacer(Modifier.width(8.dp))
                        Text("Морской бой", color = NexoColors.TextPrimary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showGameInviteDialog = false }) {
                    Text("Закрыть", color = NexoColors.Turquoise)
                }
            }
        )
    }

    menuMessage?.let { target ->
        MessageActionsDialog(
            msg = target,
            canReply = !target.id.startsWith("temp_"),
            onDismiss = { menuMessage = null },
            onReply = {
                replyTo = target
                menuMessage = null
            },
            onCopy = {
                clipboard.setText(AnnotatedString(friendlyGameInviteText(target.text) ?: target.text))
                Toast.makeText(context, "Скопировано", Toast.LENGTH_SHORT).show()
                menuMessage = null
            },
            onEdit = {
                editingMessage = target
                menuMessage = null
            },
            onDelete = {
                menuMessage = null
                pendingDelete = listOf(target)
            },
            onSelect = {
                selectedIds = setOf(target.id)
                menuMessage = null
            },
            onForward = {
                forwardList = listOf(target)
                menuMessage = null
            },
            onTogglePin = {
                onTogglePin(target.id)
                menuMessage = null
            },
            onReact = { emoji ->
                onToggleReaction(target.id, emoji)
                menuMessage = null
            },
            isTranslated = translations.containsKey(target.id),
            canEdit = gameInviteSlug(target.text) == null,
            canTranslate = gameInviteSlug(target.text) == null,
            onTranslate = {
                menuMessage = null
                if (translations.containsKey(target.id)) {
                    translations.remove(target.id)
                } else {
                    scope.launch {
                        val result = Translator.translate(target.text)
                        if (result.isNullOrBlank()) {
                            Toast.makeText(context, "Не удалось перевести (нужен интернет)", Toast.LENGTH_SHORT).show()
                        } else {
                            translations[target.id] = result
                        }
                    }
                }
            }
        )
    }

    forwardList?.let { list ->
        ForwardDialog(
            chats = chats,
            onPick = { targetId ->
                onForward(targetId, list)
                forwardList = null
                selectedIds = emptySet()
            },
            onDismiss = { forwardList = null }
        )
    }

    pendingDelete?.let { targets ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = NexoColors.GraphiteCard,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    if (targets.size == 1) "Удалить сообщение?" else "Удалить сообщения?",
                    color = NexoColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    if (targets.size == 1) {
                        "Сообщение будет удалено из переписки. Это действие нельзя отменить."
                    } else {
                        "Будет удалено сообщений: ${targets.size}. Удаление нельзя отменить."
                    },
                    color = NexoColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        targets.forEach { onDeleteMessage(it.id) }
                        pendingDelete = null
                        selectedIds = emptySet()
                        Toast.makeText(
                            context,
                            if (targets.size == 1) "Сообщение удалено" else "Удаление запущено: ${targets.size}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text("Удалить", color = NexoColors.DangerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Отмена", color = NexoColors.TextSecondary)
                }
            }
        )
    }

    if (showInfo) {
        ChatInfoDialog(
            chat = chat,
            members = members,
            messages = messages,
            mediaCache = mediaCache,
            muted = ChatPrefs.mutedChats.contains(chat.id),
            onMutedChange = { ChatPrefs.updateChatMuted(chat.id, it) },
            onJump = jumpToMessage,
            onTogglePin = onTogglePin,
            onOpenFile = onOpenFile,
            onCall = onCallClick,
            onVideo = onVideoCallClick,
            onRename = { newTitle -> onRenameChat(chat.id, newTitle) },
            onChatAvatar = { uri -> onSetChatAvatar(chat.id, uri) },
            wallpaper = ChatPrefs.wallpapers[chat.id],
            bubbleColorHex = ChatPrefs.bubbleColors[chat.id],
            onBubbleColor = { hex -> onSaveChatBubbleColor(chat.id, hex) },
            onWallpaper = { spec ->
                if (spec == null) com.nexo.family.data.WallpaperStore.delete(context, chat.id)
                ChatPrefs.updateWallpaper(chat.id, spec)
            },
            onWallpaperPhoto = { uri ->
                scope.launch {
                    val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.nexo.family.data.WallpaperStore.saveFromUri(context, chat.id, uri)
                    }
                    if (ok) {
                        ChatPrefs.updateWallpaper(chat.id, "f:" + System.currentTimeMillis())
                    } else {
                        Toast.makeText(context, "Не удалось открыть фото", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { showInfo = false }
        )
    }

    if (showMediaPanel) {
        NexoMediaPanel(
            messages = messages,
            mediaCache = mediaCache,
            onOpenFile = onOpenFile,
            onJumpToMessage = jumpToMessage,
            onClose = { showMediaPanel = false }
        )
    }

    if (showPinnedDialog) {
        val pinnedItems = messages.filter { it.isPinned }.asReversed()
        AlertDialog(
            onDismissRequest = { showPinnedDialog = false },
            containerColor = NexoColors.GraphiteCard,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    "Закреплённые сообщения",
                    color = NexoColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (pinnedItems.isEmpty()) {
                        item(key = "empty_pinned") {
                            Text(
                                "Закреплённых сообщений нет",
                                color = NexoColors.TextSecondary,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                    itemsIndexed(pinnedItems, key = { _, message -> "pinned_${message.id}" }) { _, pinned ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(NexoColors.SurfaceBar)
                                .clickable {
                                    showPinnedDialog = false
                                    val targetIndex = messages.indexOfFirst { it.id == pinned.id }
                                    if (targetIndex >= 0) scope.launch {
                                        listState.animateScrollToItem(targetIndex)
                                        highlightId = pinned.id
                                        delay(1100)
                                        highlightId = null
                                    }
                                }
                                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = NexoColors.Turquoise,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (pinned.isMine) "Вы" else pinned.senderName,
                                    color = NexoColors.Turquoise,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    replySnippet(pinned),
                                    color = NexoColors.TextPrimary,
                                    fontSize = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onTogglePin(pinned.id) }) {
                                Icon(
                                    Icons.Rounded.PushPin,
                                    contentDescription = "Открепить",
                                    tint = NexoColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPinnedDialog = false }) {
                    Text("Закрыть", color = NexoColors.Turquoise)
                }
            }
        )
    }

    if (editingMessage != null) {
        val target = editingMessage!!
        var editDraft by remember(target.id) { mutableStateOf(target.text) }
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            containerColor = NexoColors.GraphiteCard,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Редактировать сообщение", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    singleLine = false,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idToEdit = target.id
                        val textToSave = editDraft
                        editingMessage = null
                        onEditMessage(idToEdit, textToSave)
                    },
                    enabled = editDraft.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NexoColors.Turquoise,
                        contentColor = NexoColors.OnAccent
                    )
                ) {
                    Text("Сохранить", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text("Отмена", color = NexoColors.TextSecondary)
                }
            }
        )
    }

    AttachMenu(
        visible = showAttachDialog,
        onDismiss = { showAttachDialog = false },
        onPhoto = { photoPicker.launch("image/*") },
        onFile = { filePicker.launch("*/*") },
        onGif = { showGifPicker = true },
        onAudio = onSendFile,
        onText = { onSendMessage(it, null) }
    )

    if (showGifPicker) {
        GifPickerDialog(
            apiKey = com.nexo.family.BuildConfig.GIPHY_API_KEY,
            onDismiss = { showGifPicker = false },
            onPick = { bytes -> onSendGif(bytes) }
        )
    }

}

private fun parseVoiceDurationMs(value: String?): Int {
    val parts = value?.split(":") ?: return 0
    return try {
        when (parts.size) {
            2 -> (parts[0].toInt() * 60 + parts[1].toInt()) * 1000
            3 -> (parts[0].toInt() * 3600 + parts[1].toInt() * 60 + parts[2].toInt()) * 1000
            else -> 0
        }.coerceAtLeast(0)
    } catch (_: NumberFormatException) {
        0
    }
}

private fun formatVoiceTime(milliseconds: Int): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0) / 1000)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

@Composable
private fun MessageBubbleItem(
    modifier: Modifier = Modifier,
    animateIn: Boolean = false,
    msg: ChatMessage,
    showSender: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    highlighted: Boolean,
    cachedBytes: ByteArray?,
    isPlayingVoice: Boolean,
    playbackSpeed: Float,
    voiceHelper: VoiceMediaHelper,
    onToggleVoicePlay: () -> Unit,
    onCycleVoiceSpeed: () -> Unit,
    onOpenFile: () -> Unit,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onSwipeReply: () -> Unit,
    onReplyClick: (String) -> Unit,
    onReact: (String) -> Unit,
    translation: String? = null,
    mineBubbleColor: Color? = null
) {
    val scope = rememberCoroutineScope()
    var voicePositionMs by remember(msg.id) { mutableStateOf(0) }
    var voiceDurationMs by remember(msg.id) { mutableStateOf(parseVoiceDurationMs(msg.voiceDuration)) }
    LaunchedEffect(msg.id, isPlayingVoice, voiceHelper) {
        if (isPlayingVoice) {
            while (true) {
                val actualDuration = voiceHelper.durationMs()
                if (actualDuration > 0) voiceDurationMs = actualDuration
                voicePositionMs = voiceHelper.currentPositionMs().coerceAtMost(voiceDurationMs)
                delay(150)
            }
        } else {
            voicePositionMs = 0
        }
    }
    val density = LocalDensity.current
    val triggerPx = with(density) { 56.dp.toPx() }
    val maxDragPx = with(density) { 80.dp.toPx() }
    val dragX = remember { Animatable(0f) }

    val baseColor = if (msg.isMine) (mineBubbleColor ?: NexoColors.BubbleMine) else NexoColors.BubbleOther
    val bubbleColor by animateColorAsState(
        targetValue = when {
            selected -> lerp(baseColor, NexoColors.Turquoise, 0.35f)
            highlighted -> lerp(baseColor, NexoColors.Turquoise, 0.5f)
            else -> baseColor
        },
        animationSpec = tween(250),
        label = "bubbleColor"
    )
    val appear = remember { Animatable(if (animateIn) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (appear.value < 1f) appear.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 380f))
    }

    val big = 16.dp
    val tail = if (isLastInGroup) 4.dp else big
    val bubbleShape = RoundedCornerShape(
        topStart = big,
        topEnd = big,
        bottomStart = if (msg.isMine) big else tail,
        bottomEnd = if (msg.isMine) tail else big
    )
    val maxBubble = (LocalConfiguration.current.screenWidthDp * 0.8f).dp
    val canSwipe = !selectionMode && !msg.id.startsWith("temp_")
    val quoteAccent = if (msg.isMine) NexoColors.Turquoise else NexoColors.Purple
    val stickerLike = msg.kind == MessageKind.TEXT && msg.replyToId == null && isEmojiOnly(msg.text)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (selectionMode) Modifier.clickable { onClick() } else Modifier)
    ) {
        val progress = (dragX.value / triggerPx).coerceIn(0f, 1f)
        if (progress > 0f) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Reply,
                contentDescription = null,
                tint = NexoColors.Turquoise.copy(alpha = progress),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 10.dp)
                    .size(22.dp)
                    .graphicsLayer {
                        scaleX = 0.6f + 0.4f * progress
                        scaleY = 0.6f + 0.4f * progress
                    }
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(dragX.value.roundToInt(), 0) }
                .graphicsLayer {
                    alpha = appear.value.coerceIn(0f, 1f)
                    val sc = 0.92f + 0.08f * appear.value
                    scaleX = sc
                    scaleY = sc
                    transformOrigin = TransformOrigin(if (msg.isMine) 1f else 0f, 1f)
                    translationY = (1f - appear.value) * 18.dp.toPx()
                }
                .pointerInput(msg.id, canSwipe) {
                    if (canSwipe) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    if (dragX.value >= triggerPx) onSwipeReply()
                                    dragX.animateTo(0f, spring())
                                }
                            },
                            onDragCancel = { scope.launch { dragX.animateTo(0f, spring()) } },
                            onHorizontalDrag = { change, amount ->
                                change.consume()
                                scope.launch { dragX.snapTo((dragX.value + amount).coerceIn(0f, maxDragPx)) }
                            }
                        )
                    }
                },
            verticalAlignment = Alignment.Bottom
        ) {
            if (selectionMode) {
                SelectDot(selected, Modifier.padding(end = 8.dp, bottom = 8.dp))
            }
            if (msg.isMine) Spacer(Modifier.weight(1f))
            Column(
                modifier = Modifier
                    .widthIn(max = maxBubble)
                    .animateContentSize()
                    .clip(bubbleShape)
                    .background(if (stickerLike && !selected && !highlighted) Color.Transparent else bubbleColor)
                    .pointerInput(msg.id, selectionMode) {
                        detectTapGestures(
                            onTap = { onClick() },
                            onLongPress = { onLongPress() }
                        )
                    }
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                if (showSender && isFirstInGroup) {
                    Text(
                        text = msg.senderName.trim(),
                        modifier = Modifier.fillMaxWidth(),
                        color = NexoColors.Turquoise,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                }

                if (stickerLike) {
                    Text(msg.text.trim(), fontSize = 44.sp, lineHeight = 52.sp)
                    Box(Modifier.align(Alignment.End)) { MessageMeta(msg) }
                } else {
                val editMedia = LocalMediaEdit.current
                val loadPhoto = LocalMediaLoader.current
                if (cachedBytes != null && msg.mediaName?.startsWith("circle_") != true &&
                    (msg.kind == MessageKind.PHOTO || (msg.kind == MessageKind.FILE && isGalleryVideo(msg.mediaName.orEmpty())))
                ) {
                    TextButton(onClick = {
                        editMedia(if (msg.kind == MessageKind.PHOTO) "photo.jpg" else msg.mediaName.orEmpty(), cachedBytes)
                    }) { Text("Изменить", color = NexoColors.TextPrimary, fontSize = 12.sp) }
                }
                when (msg.kind) {
                    MessageKind.PHOTO -> {
                        if (cachedBytes != null && isGifBytes(cachedBytes)) {
                            val aspect = remember(cachedBytes) { (imageAspect(cachedBytes) ?: 1f).coerceIn(0.8f, 2.0f) }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(aspect)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                AnimatedGifView(bytes = cachedBytes, modifier = Modifier.fillMaxSize())
                                Text(
                                    text = "GIF",
                                    color = NexoColors.OnAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(NexoColors.Turquoise.copy(alpha = 0.9f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else {
                            val bitmap = rememberDecodedImage(cachedBytes)
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap,
                                    contentDescription = msg.mediaName ?: "Фото",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 140.dp, max = 240.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(220.dp, 140.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(NexoColors.GraphiteElevated)
                                        .clickable { msg.mediaPath?.let { loadPhoto(it) } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (com.nexo.family.data.MediaPrefs.shouldAutoload()) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = NexoColors.Turquoise, strokeWidth = 2.dp)
                                    } else {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(Icons.Rounded.Download, "Загрузить", tint = NexoColors.Turquoise)
                                            Text("Нажмите, чтобы загрузить", color = NexoColors.TextSecondary, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MessageKind.FILE -> if (msg.mediaName?.startsWith("circle_") == true) {
                        CircleVideoPlayer(cachedBytes, msg.id, onLongPress)
                    } else if (isPlayable(msg.mediaName)) {
                        MediaAttachment(msg.id, msg.mediaPath, msg.mediaName.orEmpty(), cachedBytes, onLongPress)
                    } else {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(NexoColors.GraphiteElevated.copy(alpha = 0.65f))
                                .clickable { onOpenFile() }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = msg.mediaName ?: "Документ",
                                    color = NexoColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("Нажмите, чтобы открыть", color = NexoColors.Turquoise, fontSize = 11.sp)
                            }
                        }
                    }

                    MessageKind.VOICE -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(NexoColors.Purple.copy(alpha = 0.25f))
                                    .clickable(
                                        onClickLabel = if (isPlayingVoice) "Приостановить голосовое сообщение" else "Воспроизвести голосовое сообщение",
                                        role = Role.Button,
                                        onClick = { onToggleVoicePlay() }
                                    )
                                    .semantics {
                                        contentDescription = if (isPlayingVoice) "Приостановить голосовое сообщение" else "Воспроизвести голосовое сообщение"
                                        role = Role.Button
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPlayingVoice) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = NexoColors.Purple
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.widthIn(min = 150.dp, max = 230.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = formatVoiceTime(if (voiceDurationMs > 0) voiceDurationMs else parseVoiceDurationMs(msg.voiceDuration)),
                                        color = NexoColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    val speedLabel = if (playbackSpeed == 1.0f) "1×" else if (playbackSpeed == 1.5f) "1.5×" else "2×"
                                    Surface(
                                        color = NexoColors.GraphiteElevated,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .clickable(
                                                onClickLabel = "Изменить скорость воспроизведения, сейчас $speedLabel",
                                                role = Role.Button,
                                                onClick = { onCycleVoiceSpeed() }
                                            )
                                            .semantics {
                                                contentDescription = "Скорость воспроизведения $speedLabel. Изменить скорость"
                                                role = Role.Button
                                            }
                                    ) {
                                        Text(
                                            text = speedLabel,
                                            color = NexoColors.Turquoise,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (voiceDurationMs > 0) {
                                    Slider(
                                        value = voicePositionMs.coerceIn(0, voiceDurationMs).toFloat(),
                                        onValueChange = { value ->
                                            voicePositionMs = value.toInt()
                                            voiceHelper.seekTo(voicePositionMs)
                                        },
                                        valueRange = 0f..voiceDurationMs.toFloat(),
                                        enabled = isPlayingVoice,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(24.dp)
                                            .semantics {
                                                contentDescription = "Позиция голосового сообщения: ${formatVoiceTime(voicePositionMs)} из ${formatVoiceTime(voiceDurationMs)}"
                                            }
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(formatVoiceTime(voicePositionMs), color = NexoColors.TextSecondary, fontSize = 10.sp)
                                        Text(formatVoiceTime(voiceDurationMs), color = NexoColors.TextSecondary, fontSize = 10.sp)
                                    }
                                } else {
                                    Text(
                                        text = if (isPlayingVoice) "Загрузка аудио…" else "Голосовое сообщение",
                                        color = NexoColors.TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }

                    MessageKind.TEXT -> if (isPollText(msg.text)) {
                        PollBubble(msg.text, msg.reactions, onReact)
                    } else {
                        TextWithQuoteAndMeta(
                            msg = msg,
                            quoteAccent = quoteAccent,
                            onQuoteClick = { msg.replyToId?.let(onReplyClick) }
                        )
                        if (translation != null) {
                            Spacer(Modifier.height(4.dp))
                            HorizontalDivider(color = NexoColors.Turquoise.copy(alpha = 0.35f))
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = translation,
                                color = NexoColors.TextPrimary.copy(alpha = 0.88f),
                                fontSize = 14.sp,
                                fontStyle = FontStyle.Italic
                            )
                        }
                        if (ChatPrefs.linkPreviews) {
                            val link = remember(msg.text) { firstLinkIn(msg.text) }
                            if (link != null) {
                                Spacer(Modifier.height(6.dp))
                                LinkPreviewCard(link)
                            }
                        }
                    }
                }
                }

                if (msg.reactions.isNotEmpty() && !isPollText(msg.text)) {
                    ReactionChips(msg.reactions, onReact)
                }

                if (!stickerLike && msg.kind != MessageKind.TEXT) {
                    Spacer(Modifier.height(2.dp))
                    Box(Modifier.align(Alignment.End)) { MessageMeta(msg) }
                }
            }
            if (!msg.isMine) Spacer(Modifier.weight(1f))
        }
    }
}