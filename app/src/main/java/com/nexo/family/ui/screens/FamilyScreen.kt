package com.nexo.family.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.model.FamilyInvite
import com.nexo.family.model.FamilyMember
import com.nexo.family.model.MemberRole
import com.nexo.family.ui.components.NexoAvatar
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.components.NexoEmptyState
import com.nexo.family.ui.components.SectionLabel
import com.nexo.family.ui.theme.NexoColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyScreen(
    familyName: String,
    currentUserRole: MemberRole,
    members: List<FamilyMember>,
    invites: List<FamilyInvite>,
    memberLimit: Int,
    freeSlots: Int,
    canManageInvites: Boolean,
    showInviteDialog: Boolean,
    lastGeneratedInviteCode: String?,
    isLoading: Boolean,
    onOpenInviteDialog: () -> Unit,
    onCloseInviteDialog: () -> Unit,
    onGenerateInvite: () -> Unit,
    onRevokeInvite: (String) -> Unit,
    onToggleAdminRole: (FamilyMember) -> Unit,
    onRemoveMember: (FamilyMember) -> Unit,
    onStartDirectChat: (FamilyMember) -> Unit,
    onRefresh: () -> Unit,
    onOpenEvents: () -> Unit = {},
    onOpenFriends: () -> Unit = {}
) {
    val progress = (members.size.toFloat() / memberLimit.coerceAtLeast(1)).coerceIn(0f, 1f)
    val clipboard = LocalClipboardManager.current
    var copiedNotice by remember { mutableStateOf(false) }
    var memberPendingRemoval by remember { mutableStateOf<FamilyMember?>(null) }
    var memberPendingRoleChange by remember { mutableStateOf<FamilyMember?>(null) }
    var invitePendingRevocation by remember { mutableStateOf<FamilyInvite?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val refreshFamily = {
        if (!isRefreshing) {
            scope.launch {
                isRefreshing = true
                try {
                    onRefresh()
                    delay(600)
                } finally {
                    isRefreshing = false
                }
            }
        }
    }
    var memberSearch by remember { mutableStateOf("") }
    var memberFilter by remember { mutableStateOf("Все") }
    var onlineFirst by remember { mutableStateOf(true) }
    var inviteSearch by remember { mutableStateOf("") }
    var inviteFilter by remember { mutableStateOf("Все") }
    var newestInvitesFirst by remember { mutableStateOf(true) }
    val inviteFilters = listOf("Все", "Активные", "Использованные", "Отозванные")
    val visibleInvites = remember(invites, inviteSearch, inviteFilter, newestInvitesFirst) {
        val query = inviteSearch.trim().lowercase()
        invites
            .filter { invite ->
                val status = invite.statusLabel.lowercase()
                query.isBlank() ||
                    status.contains(query) ||
                    invite.createdAt.lowercase().contains(query) ||
                    invite.expiresAt.lowercase().contains(query)
            }
            .filter { invite ->
                when (inviteFilter) {
                    "Активные" -> invite.isActive
                    "Использованные" -> invite.statusLabel == "Использовано"
                    "Отозванные" -> invite.revokedAt != null
                    else -> true
                }
            }
            .sortedWith(
                if (newestInvitesFirst) compareByDescending<FamilyInvite> { it.createdAt }
                else compareBy<FamilyInvite> { it.createdAt }
            )
    }
    val memberFilters = listOf("Все", "В сети", "Админы", "Участники")
    val visibleMembers = remember(members, memberSearch, memberFilter, onlineFirst) {
        val query = memberSearch.trim().lowercase()
        members
            .filter { member ->
                query.isBlank() ||
                    member.name.lowercase().contains(query) ||
                    member.status.lowercase().contains(query) ||
                    member.role.label.lowercase().contains(query)
            }
            .filter { member ->
                when (memberFilter) {
                    "В сети" -> member.isOnline
                    "Админы" -> member.role == MemberRole.OWNER || member.role == MemberRole.ADMIN
                    "Участники" -> member.role == MemberRole.MEMBER
                    else -> true
                }
            }
            .sortedWith(
                compareByDescending<FamilyMember> { onlineFirst && it.isOnline }
                    .thenBy { it.name.lowercase() }
            )
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = refreshFamily,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Семья",
                    color = NexoColors.TextPrimary,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Участники, роли и приглашения в вашу группу",
                    color = NexoColors.TextSecondary,
                    fontSize = 13.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TextButton(
                        onClick = onOpenEvents,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = NexoColors.Turquoise)
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("События, покупки и задачи", fontSize = 12.sp)
                    }
                    TextButton(
                        onClick = onOpenFriends,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = NexoColors.Turquoise)
                    ) {
                        Icon(Icons.Rounded.PersonAddAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Друзья", fontSize = 12.sp)
                    }
                }
            }
        }
        item {
            NexoCard(borderColor = NexoColors.Turquoise.copy(alpha = 0.4f)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Brush.linearGradient(listOf(NexoColors.Turquoise, NexoColors.Purple))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, tint = NexoColors.OnAccent, modifier = Modifier.size(32.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(familyName, color = NexoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(3.dp))
                            Text("Закрытая семейная группа", color = NexoColors.TextSecondary, fontSize = 13.sp)
                        }
                        IconButton(
                            onClick = refreshFamily,
                            enabled = !isRefreshing
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = NexoColors.Turquoise,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Обновить", tint = NexoColors.Turquoise)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${members.size} / $memberLimit участников",
                            color = NexoColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Свободно: $freeSlots",
                            color = NexoColors.SuccessGreen,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        color = NexoColors.Turquoise,
                        trackColor = NexoColors.GraphiteElevated
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FamilyStatCard(
                            value = members.size.toString(),
                            label = "Участники",
                            modifier = Modifier.weight(1f)
                        )
                        FamilyStatCard(
                            value = members.count { it.isOnline }.toString(),
                            label = "В сети",
                            modifier = Modifier.weight(1f)
                        )
                        FamilyStatCard(
                            value = freeSlots.toString(),
                            label = "Свободно",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (canManageInvites) {
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onOpenInviteDialog,
                            enabled = freeSlots > 0,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NexoColors.Turquoise,
                                contentColor = NexoColors.OnAccent
                            )
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (freeSlots > 0) "Приглашения и коды доступа" else "Лимит 20 участников достигнут",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionLabel("Участники семьи", "${visibleMembers.size} из ${members.size}")
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = memberSearch,
                    onValueChange = { memberSearch = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text("Поиск по имени, роли или статусу") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = NexoColors.TextSecondary)
                    },
                    trailingIcon = {
                        if (memberSearch.isNotEmpty()) {
                            IconButton(onClick = { memberSearch = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Очистить поиск")
                            }
                        }
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    memberFilters.forEach { filter ->
                        FilterChip(
                            selected = memberFilter == filter,
                            onClick = { memberFilter = filter },
                            label = { Text(filter) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { onlineFirst = !onlineFirst }) {
                        Icon(Icons.Rounded.Sort, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (onlineFirst) "Сначала в сети" else "По имени")
                    }
                }
            }
        }

        items(visibleMembers, key = { it.id }) { member ->
            var menuExpanded by remember { mutableStateOf(false) }
            val canEditMember = !member.isCurrentUser && member.role != MemberRole.OWNER && (
                currentUserRole == MemberRole.OWNER ||
                    (currentUserRole == MemberRole.ADMIN && member.role == MemberRole.MEMBER)
                )

            NexoCard(
                borderColor = if (member.isOnline) {
                    NexoColors.Turquoise.copy(alpha = 0.24f)
                } else {
                    NexoColors.CardBorder
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexoAvatar(
                        initials = member.initials,
                        accentColor = member.avatarColor,
                        size = 46.dp,
                        isOnline = member.isOnline
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = member.name,
                                color = NexoColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(8.dp))
                            RoleBadge(role = member.role)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = member.status,
                            color = if (member.isOnline) NexoColors.SuccessGreen else NexoColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "В группе с ${member.joinedDate}",
                            color = NexoColors.TextSecondary.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }

                    if (!member.isCurrentUser) {
                        IconButton(onClick = { onStartDirectChat(member) }) {
                            Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "Написать", tint = NexoColors.Turquoise)
                        }
                    }

                    if (canEditMember) {
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Управление", tint = NexoColors.TextSecondary)
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                containerColor = NexoColors.GraphiteElevated
                            ) {
                                if (currentUserRole == MemberRole.OWNER) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (member.role == MemberRole.ADMIN) "Снять права админа" else "Назначить админом",
                                                color = NexoColors.TextPrimary
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            memberPendingRoleChange = member
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Удалить из семьи", color = NexoColors.DangerRed) },
                                    onClick = {
                                        menuExpanded = false
                                        memberPendingRemoval = member
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (visibleMembers.isEmpty()) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NexoEmptyState(
                        icon = if (members.isEmpty()) Icons.Rounded.Groups else Icons.Rounded.SearchOff,
                        title = if (members.isEmpty()) "В семье пока нет участников" else "Ничего не найдено",
                        subtitle = if (members.isEmpty()) "Пригласите близких по коду" else "Измените запрос или выберите другой фильтр"
                    )
                    if (members.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                memberSearch = ""
                                memberFilter = "Все"
                            }
                        ) {
                            Icon(Icons.Rounded.FilterAltOff, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Сбросить поиск и фильтр")
                        }
                    }
                }
            }
        }
    }
    }

    if (showInviteDialog) {
        AlertDialog(
            onDismissRequest = {
                copiedNotice = false
                onCloseInviteDialog()
            },
            containerColor = NexoColors.GraphiteCard,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text("Одноразовые приглашения", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Код действует 24 часа и срабатывает ровно один раз. Сервер автоматически проверяет лимит в 20 участников.",
                        color = NexoColors.TextSecondary,
                        fontSize = 13.sp
                    )

                    if (!lastGeneratedInviteCode.isNullOrBlank()) {
                        Surface(
                            color = NexoColors.TurquoiseDim.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Новый код приглашения:", color = NexoColors.TextSecondary, fontSize = 11.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = lastGeneratedInviteCode,
                                    color = NexoColors.Turquoise,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.sp
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(lastGeneratedInviteCode))
                                        copiedNotice = true
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (copiedNotice) "Скопировано!" else "Скопировать код")
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            copiedNotice = false
                            onGenerateInvite()
                        },
                        enabled = !isLoading && freeSlots > 0,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NexoColors.Turquoise,
                            contentColor = NexoColors.OnAccent
                        )
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = NexoColors.OnAccent,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Создаём код…", fontWeight = FontWeight.Bold)
                        } else {
                            Text("Создать одноразовый код", fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider(color = NexoColors.CardBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "История приглашений",
                            color = NexoColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${invites.size} всего",
                            color = NexoColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    OutlinedTextField(
                        value = inviteSearch,
                        onValueChange = { inviteSearch = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        placeholder = { Text("Поиск по статусу или дате") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = NexoColors.TextSecondary)
                        },
                        trailingIcon = {
                            if (inviteSearch.isNotEmpty()) {
                                IconButton(onClick = { inviteSearch = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Очистить поиск")
                                }
                            }
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        inviteFilters.forEach { filter ->
                            FilterChip(
                                selected = inviteFilter == filter,
                                onClick = { inviteFilter = filter },
                                label = { Text(filter, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { newestInvitesFirst = !newestInvitesFirst }) {
                            Icon(Icons.Rounded.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (newestInvitesFirst) "Сначала новые" else "Сначала старые", fontSize = 11.sp)
                        }
                    }
                    if (visibleInvites.isEmpty()) {
                        NexoEmptyState(
                            icon = Icons.Rounded.ConfirmationNumber,
                            title = if (invites.isEmpty()) "Приглашений пока нет" else "Ничего не найдено",
                            subtitle = if (invites.isEmpty()) "Создайте одноразовый код для близких" else "Измените запрос или фильтр"
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 280.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            visibleInvites.forEach { inv ->
                                val statusColor = when {
                                inv.revokedAt != null -> NexoColors.DangerRed
                                inv.uses >= inv.maxUses -> NexoColors.TextSecondary
                                else -> NexoColors.SuccessGreen
                            }
                            Surface(
                                color = NexoColors.GraphiteElevated,
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            "Создано: ${inv.createdAt}",
                                            color = NexoColors.TextPrimary,
                                            fontSize = 11.sp
                                        )
                                        Text(
                                            "Истекает: ${inv.expiresAt}",
                                            color = NexoColors.TextSecondary,
                                            fontSize = 11.sp
                                        )
                                        Text(
                                            "${inv.uses} из ${inv.maxUses} использований",
                                            color = NexoColors.TextSecondary,
                                            fontSize = 10.sp
                                        )
                                        Text(
                                            inv.statusLabel,
                                            color = statusColor,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (inv.isActive) {
                                        TextButton(onClick = { invitePendingRevocation = inv }) {
                                            Text(
                                                "Отозвать",
                                                color = NexoColors.DangerRed,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    copiedNotice = false
                    onCloseInviteDialog()
                }) {
                    Text("Закрыть", color = NexoColors.Turquoise, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    memberPendingRoleChange?.let { member ->
        val promote = member.role == MemberRole.MEMBER
        AlertDialog(
            onDismissRequest = { memberPendingRoleChange = null },
            containerColor = NexoColors.GraphiteCard,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    if (promote) "Назначить администратором?" else "Снять права администратора?",
                    color = NexoColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    if (promote) "Участник «${member.name}» получит права администратора семьи. Продолжить?"
                    else "Участник «${member.name}» потеряет права администратора. Продолжить?",
                    color = NexoColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    memberPendingRoleChange = null
                    onToggleAdminRole(member)
                }) {
                    Text("Подтвердить", color = NexoColors.Turquoise, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { memberPendingRoleChange = null }) {
                    Text("Отмена", color = NexoColors.TextSecondary)
                }
            }
        )
    }

    invitePendingRevocation?.let { invite ->
        AlertDialog(
            onDismissRequest = { invitePendingRevocation = null },
            containerColor = NexoColors.GraphiteCard,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text("Отозвать приглашение?", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Код будет деактивирован. Использований: ${invite.uses} из ${invite.maxUses}. Это действие нельзя отменить.",
                    color = NexoColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    invitePendingRevocation = null
                    onRevokeInvite(invite.id)
                }) {
                    Text("Отозвать", color = NexoColors.DangerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { invitePendingRevocation = null }) {
                    Text("Отмена", color = NexoColors.Turquoise)
                }
            }
        )
    }

    memberPendingRemoval?.let { member ->
        AlertDialog(
            onDismissRequest = { memberPendingRemoval = null },
            containerColor = NexoColors.GraphiteCard,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text("Удалить участника?", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Участник «${member.name}» потеряет доступ к семейной группе и её общему чату. Это действие нельзя отменить автоматически.",
                    color = NexoColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        memberPendingRemoval = null
                        onRemoveMember(member)
                    }
                ) {
                    Text("Удалить", color = NexoColors.DangerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { memberPendingRemoval = null }) {
                    Text("Отмена", color = NexoColors.Turquoise)
                }
            }
        )
    }

}

@Composable
private fun RoleBadge(role: MemberRole) {
    val (bg, fg) = when (role) {
        MemberRole.OWNER -> NexoColors.TurquoiseDim to NexoColors.Turquoise
        MemberRole.ADMIN -> NexoColors.PurpleDim to NexoColors.Purple
        MemberRole.MEMBER -> NexoColors.GraphiteElevated to NexoColors.TextSecondary
    }
    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
        Text(
            text = role.label,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}


@Composable
private fun FamilyStatCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = NexoColors.GraphiteElevated,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            NexoColors.CardBorder.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                color = NexoColors.TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                color = NexoColors.TextSecondary,
                fontSize = 10.sp,
                maxLines = 1
            )
        }
    }
}

