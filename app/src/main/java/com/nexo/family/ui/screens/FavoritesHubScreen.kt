package com.nexo.family.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.data.FavoritesSync
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.theme.NexoColors

@Composable
fun FavoritesHubScreen() {
    val context = LocalContext.current
    val favorites = remember { FavoritesSync(context) }
    var open by remember { mutableStateOf(false) }
    var refreshVersion by remember { mutableIntStateOf(0) }
    val files = remember(refreshVersion) { favorites.files() }
    val notesCount = files.count { it.name.endsWith(".note") }
    val attachmentsCount = files.size - notesCount

    if (open) {
        FavoritesDialog(onClose = {
            open = false
            refreshVersion++
        })
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                "Избранное",
                color = NexoColors.TextPrimary,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Личное место для заметок, ссылок и важных файлов.",
                color = NexoColors.TextSecondary,
                fontSize = 13.sp
            )
        }

        NexoCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = NexoColors.Turquoise.copy(alpha = 0.09f),
            borderColor = NexoColors.Turquoise.copy(alpha = 0.32f),
            onClick = { open = true }
        ) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(NexoColors.Turquoise.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Bookmark,
                        contentDescription = null,
                        tint = NexoColors.Turquoise,
                        modifier = Modifier.size(27.dp)
                    )
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        "Все сохранённое",
                        color = NexoColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (files.isEmpty()) "Пока ничего не сохранено" else "${files.size} элементов",
                        color = NexoColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = "Открыть избранное",
                    tint = NexoColors.Turquoise
                )
            }
        }

        Text(
            "СОДЕРЖИМОЕ",
            color = NexoColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NexoCard(modifier = Modifier.weight(1f)) {
                Column(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Description, null, tint = NexoColors.Turquoise, modifier = Modifier.size(22.dp))
                    Text("$notesCount", color = NexoColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Заметки", color = NexoColors.TextSecondary, fontSize = 12.sp)
                }
            }
            NexoCard(modifier = Modifier.weight(1f)) {
                Column(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AttachFile, null, tint = NexoColors.Purple, modifier = Modifier.size(22.dp))
                    Text("$attachmentsCount", color = NexoColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Файлы", color = NexoColors.TextSecondary, fontSize = 12.sp)
                }
            }
        }

        NexoCard(modifier = Modifier.fillMaxWidth(), onClick = { open = true }) {
            Row(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.AddCircleOutline, null, tint = NexoColors.Turquoise, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    "Добавить заметку или файл",
                    color = NexoColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Rounded.ChevronRight, null, tint = NexoColors.TextSecondary)
            }
        }
    }
}
