package com.nexo.family.ui.screens

import androidx.compose.foundation.background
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
    onRefresh: () -> Unit
) {
    val progress = (members.size.toFloat() / memberLimit.coerceAtLeast(1)).coerceIn(0f, 1f)
    val clipboard = LocalClipboardManager.current
    var copiedNotice by remember { mutableStateOf(false) }
    var memberPendingRemoval by remember { mutableStateOf<FamilyMember?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var memberSearch by remember { mutableStateOf("") }
    var memberFilter by remember { mutableStateOf("Все") }
    var onlineFirst by remember { mutableStateOf(true) }
    val filteredMembers = remember(members, memberSearch, memberFilter, onlineFirst) {
        members.asSequence()
            .filter { member ->
                when (memberFilter) {
                    "Онлайн" -> member.isOnline
                    "Не в сети" -> !member.isOnline
                    else -> true
                }
            }
            .filter { member ->
                val query = memberSearch.trim()
                query.isBlank() ||
                    member.name.contains(query, ignoreCase = true) ||
                    member.status.contains(query, ignoreCase = true) ||
                    member.role.label.contains(query, ignoreCase = true)
            }
            .let { sequence ->
                if (onlineFirst) sequence.sortedByDescending { it.isOnline }
                else sequence
            }
            .toList()
    }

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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
            }
        }
        item {
            NexoCard(borderColor = NexoColors.Turquoise.copy(alpha = 0.4f)) {
                Column(modifier = Modifier.padding(18.dp)) {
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
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(familyName, color = NexoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(3.dp))
                            Text("Закрытая семейная группа", color = NexoColors.TextSecondary, fontSize = 13.sp)
                        }
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Обновить", tint = NexoColors.Turquoise)
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Участников: ${members.size} из $memberLimit",
                            color = NexoColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Свободно мест: $freeSlots",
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

                    if (canManageInvites) {
                        Spacer(Modifier.height(16.dp))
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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Участники семьи", "${filteredMembers.size} из ${members.size}")
                OutlinedTextField(
                    value = memberSearch,
                    onValueChange = { memberSearch = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Поиск по имени, статусу или роли") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = NexoColors.TextSecondary)
                    },
                    trailingIcon = {
                        if (memberSearch.isNotEmpty()) {
                            IconButton(onClick = { memberSearch = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Очистить поиск")
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = NexoColors.TextPrimary,
                        unfocusedTextColor = NexoColors.TextPrimary,
                        focusedBorderColor = NexoColors.Turquoise,
                        unfocusedBorderColor = NexoColors.CardBorder,
                        focusedPlaceholderColor = NexoColors.TextSecondary,
                        unfocusedPlaceholderColor = NexoColors.TextSecondary,
                        cursorColor = NexoColors.Turquoise
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("Все", "Онлайн", "Не в сети").forEach { filter ->
                        FilterChip(
                            selected = memberFilter == filter,
                            onClick = { memberFilter = filter },
                            label = { Text(filter) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NexoColors.TurquoiseDim,
                                selectedLabelColor = NexoColors.Turquoise,
                                labelColor = NexoColors.TextSecondary
                            )
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { onlineFirst = !onlineFirst }) {
                        Icon(
                            if (onlineFirst) Icons.Rounded.Sort else Icons.Rounded.SortByAlpha,
                            contentDescription = if (onlineFirst) "Сначала онлайн" else "Исходный порядок",
                            tint = NexoColors.Turquoise
                        )
                    }
                }
            }
        }

        items(filteredMembers, key = { it.id }) { member ->
            var menuExpanded by remember { mutableStateOf(false) }
            val canEditMember = !member.isCurrentUser && member.role != MemberRole.OWNER && (
                currentUserRole == MemberRole.OWNER ||
                    (currentUserRole == MemberRole.ADMIN && member.role == MemberRole.MEMBER)
                )

            NexoCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexoAvatar(
                        initials = member.initials,
                        accentColor = member.avatarColor,
                        size = 52.dp,
                        isOnline = member.isOnline
                    )
                    Spacer(Modifier.width(14.dp))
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
                            fontSize = 11.sp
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
                                            onToggleAdminRole(member)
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

        if (filteredMembers.isEmpty()) {
            item {
                NexoEmptyState(
                    icon = if (members.isEmpty()) Icons.Rounded.Groups else Icons.Rounded.SearchOff,
                    title = if (members.isEmpty()) "В семье пока нет участников" else "Ничего не найдено",
                    subtitle = if (members.isEmpty()) "Пригласите близких по коду" else "Измените запрос или фильтр"
                )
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
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                modifier = Modifier.padding(14.dp),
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

                    val activeInvites = invites.filter { it.isActive }
                    if (activeInvites.isNotEmpty()) {
                        HorizontalDivider(color = NexoColors.CardBorder)
                        Text("Активные приглашения (${activeInvites.size}):", color = NexoColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        activeInvites.take(4).forEach { inv ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("До ${inv.expiresAt}", color = NexoColors.TextPrimary, fontSize = 12.sp)
                                    Text("Статус: ${inv.statusLabel}", color = NexoColors.SuccessGreen, fontSize = 11.sp)
                                }
                                TextButton(onClick = { onRevokeInvite(inv.id) }) {
                                    Text("Отозвать", color = NexoColors.DangerRed, fontSize = 12.sp, maxLines = 1, softWrap = false)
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
