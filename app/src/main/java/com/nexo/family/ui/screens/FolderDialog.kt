package com.nexo.family.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.model.ChatPreview
import com.nexo.family.ui.theme.ChatFolder
import com.nexo.family.ui.theme.NexoColors

/** Создание и редактирование папки чатов. */
@Composable
fun FolderDialog(
    initial: ChatFolder?,
    chats: List<ChatPreview>,
    onSave: (ChatFolder) -> Boolean,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var picked by remember { mutableStateOf(initial?.chatIds ?: emptySet()) }
    var nameError by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NexoColors.GraphiteCard,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                if (initial == null) "Новая папка" else "Папка",
                color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        if (it.length <= 20) {
                            name = it
                            nameError = false
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    isError = nameError,
                    supportingText = {
                        if (nameError) {
                            Text(
                                "Такое название уже есть или занято стандартной вкладкой.",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    label = { Text("Название") },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = NexoColors.TextPrimary,
                        unfocusedTextColor = NexoColors.TextPrimary,
                        focusedBorderColor = NexoColors.Turquoise,
                        unfocusedBorderColor = NexoColors.CardBorder,
                        focusedLabelColor = NexoColors.Turquoise,
                        unfocusedLabelColor = NexoColors.TextSecondary
                    )
                )
                Spacer(Modifier.height(8.dp))
                val selectedCount = chats.count { it.id in picked }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Чаты в папке", color = NexoColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("$selectedCount из ${chats.size} выбрано", color = NexoColors.TextSecondary, fontSize = 11.sp)
                    }
                    TextButton(
                        enabled = chats.isNotEmpty() && selectedCount != chats.size,
                        onClick = { picked = chats.map { it.id }.toSet() }
                    ) { Text("Все", color = NexoColors.Turquoise) }
                    TextButton(
                        enabled = selectedCount > 0,
                        onClick = { picked = emptySet() }
                    ) { Text("Снять", color = NexoColors.TextSecondary) }
                }
                if (chats.isEmpty()) {
                    Text(
                        "Пока нет доступных чатов для этой папки.",
                        color = NexoColors.TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        items(chats, key = { it.id }) { c ->
                            val on = c.id in picked
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { picked = if (on) picked - c.id else picked + c.id }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = on,
                                    onCheckedChange = { picked = if (on) picked - c.id else picked + c.id },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = NexoColors.Turquoise,
                                        checkmarkColor = NexoColors.OnAccent,
                                        uncheckedColor = NexoColors.TextSecondary
                                    )
                                )
                                Text(c.title, color = NexoColors.TextPrimary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    val saved = onSave(
                        ChatFolder(initial?.id ?: System.currentTimeMillis().toString(), name.trim(), picked)
                    )
                    nameError = !saved
                }
            ) { Text("Сохранить", color = if (name.isNotBlank()) NexoColors.Turquoise else NexoColors.TextSecondary, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Удалить", color = NexoColors.DangerRed) }
                }
                TextButton(onClick = onDismiss) { Text("Отмена", color = NexoColors.TextSecondary) }
            }
        }
    )
}
