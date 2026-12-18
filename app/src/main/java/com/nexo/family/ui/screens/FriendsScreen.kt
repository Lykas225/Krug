package com.nexo.family.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PersonAddAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.model.FriendContact
import com.nexo.family.model.FriendRequest
import com.nexo.family.ui.components.NexoAvatar
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.components.NexoEmptyState
import com.nexo.family.ui.components.SectionLabel
import com.nexo.family.ui.theme.NexoColors

@Composable
fun FriendsScreen(
    friends: List<FriendContact>,
    requests: List<FriendRequest>,
    isLoading: Boolean,
    infoMessage: String?,
    onBack: () -> Unit,
    onSendRequest: (String) -> Unit,
    onRespond: (String, Boolean) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onStartChat: (String, String) -> Unit,
    onRefresh: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var friendToRemove: FriendContact? by remember { mutableStateOf(null) }

    Column(
        modifier = Modifier.fillMaxSize().background(NexoColors.DeepNavy)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад", tint = NexoColors.TextPrimary)
            }
            Column(Modifier.weight(1f)) {
                Text("Друзья", color = NexoColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("Личные чаты за пределами семьи", color = NexoColors.TextSecondary, fontSize = 12.sp)
            }
            IconButton(onClick = onRefresh, enabled = !isLoading) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Обновить", tint = NexoColors.Turquoise)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NexoCard {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PersonAddAlt, contentDescription = null, tint = NexoColors.Turquoise)
                            Spacer(Modifier.width(8.dp))
                            Text("Добавить друга", color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            "Введите точный email аккаунта. Адрес не показывается другим пользователям.",
                            color = NexoColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it.take(254) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            enabled = !isLoading,
                            placeholder = { Text("friend@example.com", fontSize = 13.sp) },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = NexoColors.TextPrimary,
                                unfocusedTextColor = NexoColors.TextPrimary,
                                focusedBorderColor = NexoColors.Turquoise,
                                unfocusedBorderColor = NexoColors.CardBorder,
                                cursorColor = NexoColors.Turquoise
                            )
                        )
                        Button(
                            onClick = {
                                onSendRequest(email.trim())
                                email = ""
                            },
                            enabled = !isLoading && email.contains("@") && email.substringAfter("@").contains("."),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NexoColors.Turquoise,
                                contentColor = NexoColors.OnAccent
                            )
                        ) {
                            Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(7.dp))
                            Text("Отправить запрос", fontWeight = FontWeight.Bold)
                        }
                        if (!infoMessage.isNullOrBlank()) {
                            Text(infoMessage, color = NexoColors.Turquoise, fontSize = 12.sp)
                        }
                    }
                }
            }

            val incoming = requests.filter { it.direction == "incoming" }
            val outgoing = requests.filter { it.direction == "outgoing" }

            if (incoming.isNotEmpty()) {
                item { SectionLabel("Входящие запросы", incoming.size.toString()) }
                items(incoming, key = { it.id }) { request ->
                    NexoCard {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NexoAvatar(
                                    initials = request.peerName.trim().take(2).uppercase().ifEmpty { "Д" },
                                    accentColor = NexoColors.Turquoise,
                                    size = 38.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(request.peerName, color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Хочет добавить вас в друзья", color = NexoColors.TextSecondary, fontSize = 11.sp)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onRespond(request.id, true) },
                                    enabled = !isLoading,
                                    colors = ButtonDefaults.buttonColors(containerColor = NexoColors.Turquoise, contentColor = NexoColors.OnAccent)
                                ) { Text("Принять") }
                                TextButton(onClick = { onRespond(request.id, false) }, enabled = !isLoading) {
                                    Text("Отклонить", color = NexoColors.TextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            if (outgoing.isNotEmpty()) {
                item { SectionLabel("Ожидают ответа", outgoing.size.toString()) }
                items(outgoing, key = { it.id }) { request ->
                    NexoCard {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            NexoAvatar(
                                initials = request.peerName.trim().take(2).uppercase().ifEmpty { "Д" },
                                accentColor = NexoColors.Purple,
                                size = 36.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(request.peerName, color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                                Text("Запрос отправлен", color = NexoColors.TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            item {
                SectionLabel("Мои друзья", friends.size.toString())
            }

            if (friends.isEmpty()) {
                item {
                    NexoEmptyState(
                        icon = Icons.Rounded.PersonAddAlt,
                        title = "Пока нет друзей",
                        subtitle = "Добавьте человека по точному email, чтобы начать личную переписку."
                    )
                }
            } else {
                items(friends, key = { it.id }) { friend ->
                    NexoCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NexoAvatar(
                                initials = friend.name.trim().take(2).uppercase().ifEmpty { "Д" },
                                accentColor = Color(0xFF38BDF8),
                                size = 40.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(friend.name, color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Друг", color = NexoColors.TextSecondary, fontSize = 11.sp)
                            }
                            TextButton(onClick = { onStartChat(friend.id, friend.name) }, enabled = !isLoading) {
                                Text("Написать", color = NexoColors.Turquoise, fontSize = 12.sp)
                            }
                            TextButton(onClick = { friendToRemove = friend }, enabled = !isLoading) {
                                Text("Удалить", color = NexoColors.DangerRed, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    friendToRemove?.let { friend ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { friendToRemove = null },
            title = { Text("Удалить друга?") },
            text = {
                Text(
                    "Личный чат станет недоступен обоим, активные звонки завершатся, а доступ к вашим фото будет отозван. Сообщения и файлы, сохранённые другим человеком вне приложения, удалить удалённо нельзя."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isLoading,
                    onClick = {
                        onRemoveFriend(friend.id)
                        friendToRemove = null
                    }
                ) { Text("Удалить", color = NexoColors.DangerRed) }
            },
            dismissButton = {
                TextButton(onClick = { friendToRemove = null }) { Text("Отмена") }
            },
            containerColor = NexoColors.GraphiteCard
        )
    }
}
