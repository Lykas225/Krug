package com.nexo.family.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.ui.theme.NexoColors

@Composable
fun FavoritesHubScreen() {
    var open by remember { mutableStateOf(false) }
    if (open) FavoritesDialog(onClose = { open = false })
    Column(
        Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text("Избранное", color = NexoColors.TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("Личные заметки, ссылки и файлы, которые нужно сохранить.", color = NexoColors.TextSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(20.dp))
        FilledTonalButton(onClick = { open = true }, colors = ButtonDefaults.filledTonalButtonColors(containerColor = NexoColors.Turquoise.copy(alpha = 0.18f))) {
            Icon(Icons.Rounded.Bookmark, null, tint = NexoColors.Turquoise)
            Spacer(Modifier.width(8.dp))
            Text("Открыть сохранённое", color = NexoColors.TextPrimary)
        }
    }
}
