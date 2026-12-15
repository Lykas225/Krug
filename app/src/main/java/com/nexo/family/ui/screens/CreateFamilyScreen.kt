package com.nexo.family.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.theme.NexoColors

@Composable
fun CreateFamilyScreen(
    userEmail: String,
    isLoading: Boolean,
    errorMessage: String?,
    onCreateFamily: (displayName: String, familyName: String) -> Unit,
    onRedeemInvite: (code: String, displayName: String) -> Unit,
    onRefreshCheck: () -> Unit,
    onSignOut: () -> Unit
) {
    var displayName by remember { mutableStateOf("") }
    var familyName by remember { mutableStateOf("NEXO Family") }
    var inviteCode by remember { mutableStateOf("") }
    var joinDisplayName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NexoColors.DeepNavy)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(NexoColors.Turquoise, NexoColors.Purple))),
                contentAlignment = Alignment.Center
            ) {
                Text("К", color = NexoColors.OnAccent, fontSize = 23.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Круг", color = NexoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Семейное пространство", color = NexoColors.TextSecondary, fontSize = 11.sp)
            }
            TextButton(onClick = onSignOut) {
                Text("Выйти", color = NexoColors.DangerRed, fontSize = 12.sp, maxLines = 1, softWrap = false)
            }
        }

        NexoCard(
            borderColor = NexoColors.Turquoise.copy(alpha = 0.35f),
            containerColor = NexoColors.GraphiteCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(NexoColors.PurpleDim.copy(alpha = 0.55f), NexoColors.GraphiteCard))),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ВАШ АККАУНТ", color = NexoColors.Turquoise, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Text("Добро пожаловать", color = NexoColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("Выберите, как начать пользоваться семейным пространством.", color = NexoColors.TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                }
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(userEmail, color = NexoColors.TextSecondary, fontSize = 11.sp, maxLines = 1)
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Surface(
                color = NexoColors.DangerRed.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = NexoColors.DangerRed, modifier = Modifier.size(19.dp))
                    Text(errorMessage, color = NexoColors.DangerRed, fontSize = 13.sp)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ПРИСОЕДИНИТЬСЯ", color = NexoColors.Turquoise, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Box(Modifier.weight(1f).height(1.dp).background(NexoColors.CardBorder))
        }

        NexoCard(borderColor = NexoColors.Purple.copy(alpha = 0.48f)) {
            Column(
                modifier = Modifier.padding(17.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(43.dp).clip(RoundedCornerShape(14.dp)).background(NexoColors.PurpleDim),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.MarkEmailRead, contentDescription = null, tint = NexoColors.Purple, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Вступить в семью", color = NexoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text("Введите код, который вам отправили", color = NexoColors.TextSecondary, fontSize = 11.sp)
                    }
                }

                OutlinedTextField(
                    value = inviteCode,
                    onValueChange = { value ->
                        inviteCode = value.uppercase()
                            .filter { it.isLetterOrDigit() || it == '-' }
                            .take(32)
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Код приглашения") },
                    placeholder = { Text("NEXO-XXXXX-XXXXX", color = NexoColors.TextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(15.dp)
                )

                OutlinedTextField(
                    value = joinDisplayName,
                    onValueChange = { if (it.length <= 60) joinDisplayName = it },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Ваше имя в семье") },
                    placeholder = { Text("Например: Мама", color = NexoColors.TextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(15.dp)
                )

                Button(
                    onClick = { onRedeemInvite(inviteCode.trim().uppercase(), joinDisplayName.trim()) },
                    enabled = !isLoading && inviteCode.trim().length >= 8 && joinDisplayName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(49.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NexoColors.Purple, contentColor = NexoColors.TextPrimary)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(19.dp), strokeWidth = 2.5.dp, color = NexoColors.TextPrimary)
                    } else {
                        Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Вступить по приглашению", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("СОЗДАТЬ НОВУЮ", color = NexoColors.Turquoise, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Box(Modifier.weight(1f).height(1.dp).background(NexoColors.CardBorder))
        }

        NexoCard(borderColor = NexoColors.Turquoise.copy(alpha = 0.42f)) {
            Column(
                modifier = Modifier.padding(17.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(43.dp).clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(NexoColors.Turquoise, NexoColors.Purple))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, tint = NexoColors.OnAccent, modifier = Modifier.size(23.dp))
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Создать свою семью", color = NexoColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text("Вы станете владельцем семейной группы", color = NexoColors.TextSecondary, fontSize = 11.sp)
                    }
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { if (it.length <= 60) displayName = it },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Ваше имя в семье") },
                    placeholder = { Text("Например: Алексей", color = NexoColors.TextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(15.dp)
                )

                OutlinedTextField(
                    value = familyName,
                    onValueChange = { if (it.length <= 80) familyName = it },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Название семьи") },
                    placeholder = { Text("NEXO Family", color = NexoColors.TextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(15.dp)
                )

                Button(
                    onClick = { onCreateFamily(displayName.trim(), familyName.trim()) },
                    enabled = !isLoading && displayName.isNotBlank() && familyName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(49.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NexoColors.Turquoise, contentColor = NexoColors.OnAccent)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(19.dp), strokeWidth = 2.5.dp, color = NexoColors.OnAccent)
                    } else {
                        Icon(Icons.Rounded.AddHome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Создать семейную группу", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
                Text("Можно пригласить близких после создания семьи.", color = NexoColors.TextSecondary, fontSize = 11.sp)
            }
        }

        OutlinedButton(
            onClick = onRefreshCheck,
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = NexoColors.TextSecondary)
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            Text("Проверить статус семьи", fontSize = 13.sp)
        }
    }
}
