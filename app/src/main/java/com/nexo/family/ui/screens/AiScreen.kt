package com.nexo.family.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.model.AiChatItem
import com.nexo.family.model.AiTool
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.components.NexoEmptyState
import com.nexo.family.ui.components.SectionLabel
import com.nexo.family.ui.theme.NexoColors

@Composable
fun AiScreen(
    tools: List<AiTool>,
    messages: List<AiChatItem>,
    isThinking: Boolean = false,
    onSendPrompt: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val canSend = input.isNotBlank() && !isThinking

    fun submitPrompt() {
        val prompt = input.trim().take(2000)
        if (prompt.isNotEmpty() && !isThinking) {
            onSendPrompt(prompt)
            input = ""
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Семейный помощник", color = NexoColors.TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                        Box(Modifier.clip(CircleShape).background(NexoColors.TurquoiseDim).padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(NexoColors.Turquoise))
                                Text("AI ПОМОЩНИК", color = NexoColors.Turquoise, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text("Идеи, планы и полезные ответы для вашей семьи", color = NexoColors.TextSecondary, fontSize = 13.sp)
                }
            }

            item {
                NexoCard(borderColor = NexoColors.Purple.copy(alpha = 0.42f), containerColor = NexoColors.PurpleDim.copy(alpha = 0.28f)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                Modifier.size(52.dp).clip(RoundedCornerShape(17.dp))
                                    .background(Brush.linearGradient(listOf(NexoColors.Purple, NexoColors.Turquoise))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NexoColors.OnAccent, modifier = Modifier.size(27.dp))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("NEXO AI", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Text("Ваш семейный помощник", color = NexoColors.TextSecondary, fontSize = 12.sp)
                            }
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(21.dp))
                        }
                        HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.7f))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(15.dp))
                            Text("Личные чаты не используются без вашего выбора", color = NexoColors.TextSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }

            item { SectionLabel("Быстрые сценарии") }
            item {
                LazyRow(contentPadding = PaddingValues(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(tools, key = { it.id }) { tool ->
                        NexoCard(
                            modifier = Modifier.width(188.dp),
                            onClick = {
                                val prompt = tool.samplePrompt.trim()
                                if (!isThinking && prompt.isNotEmpty() && prompt.length <= 2000) {
                                    onSendPrompt(prompt)
                                }
                            }
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(NexoColors.PurpleDim), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NexoColors.Purple, modifier = Modifier.size(19.dp))
                                }
                                Text(tool.title, color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(tool.subtitle, color = NexoColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Запустить", color = NexoColors.Turquoise, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    SectionLabel("Диалог с помощником")
                    Text("${messages.size} сообщений", color = NexoColors.TextSecondary, fontSize = 10.sp)
                }
            }

            if (messages.isEmpty() && !isThinking) {
                item {
                    NexoEmptyState(icon = Icons.Rounded.AutoAwesome, title = "Начните диалог", subtitle = "Выберите быстрый сценарий или задайте свой вопрос")
                }
            }

            if (isThinking) {
                item {
                    Row(
                        Modifier.clip(RoundedCornerShape(16.dp)).background(NexoColors.GraphiteCard).padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NexoColors.Purple)
                        Spacer(Modifier.width(9.dp))
                        Text("NEXO AI формирует ответ…", color = NexoColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }

            items(messages, key = { it.id }) { message ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start) {
                    Column(
                        Modifier.widthIn(max = 310.dp)
                            .clip(RoundedCornerShape(
                                topStart = 19.dp, topEnd = 19.dp,
                                bottomStart = if (message.isUser) 19.dp else 6.dp,
                                bottomEnd = if (message.isUser) 6.dp else 19.dp
                            ))
                            .background(if (message.isUser) NexoColors.PurpleDim else NexoColors.GraphiteCard)
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                    ) {
                        if (!message.isUser) {
                            Text("NEXO AI", color = NexoColors.Turquoise, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(message.text, color = NexoColors.TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                        Spacer(Modifier.height(5.dp))
                        Text(message.time, color = NexoColors.TextSecondary, fontSize = 10.sp, modifier = Modifier.align(Alignment.End))
                    }
                }
            }
        }

        Surface(color = NexoColors.SurfaceBar, shadowElevation = 8.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(2000) },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitPrompt() }),
                    supportingText = { Text("${input.length}/2000", color = NexoColors.TextSecondary, fontSize = 10.sp) },
                    placeholder = { Text("Спросить NEXO AI…", color = NexoColors.TextSecondary, fontSize = 14.sp) },
                    shape = RoundedCornerShape(22.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = NexoColors.GraphiteCard,
                        unfocusedContainerColor = NexoColors.GraphiteCard,
                        focusedBorderColor = NexoColors.Purple,
                        unfocusedBorderColor = NexoColors.CardBorder,
                        focusedTextColor = NexoColors.TextPrimary,
                        unfocusedTextColor = NexoColors.TextPrimary
                    )
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.size(48.dp).clip(CircleShape)
                        .background(if (canSend) NexoColors.Purple else NexoColors.GraphiteCard),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = { submitPrompt() },
                        enabled = canSend
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Отправить",
                            tint = if (canSend) NexoColors.TextPrimary else NexoColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}
