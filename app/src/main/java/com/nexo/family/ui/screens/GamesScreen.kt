package com.nexo.family.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.theme.NexoColors

private data class GameInfo(val title: String, val subtitle: String, val players: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
fun GamesScreen() {
    val games = listOf(
        GameInfo("Крестики-нолики", "Быстрая партия на двоих", "2 игрока", Icons.Rounded.Grid3x3),
        GameInfo("Шахматы", "Классическая стратегия", "2 игрока", Icons.Rounded.Extension),
        GameInfo("Шашки", "Простая игра для компании", "2 игрока", Icons.Rounded.Dashboard),
        GameInfo("Морской бой", "Найди корабли соперника", "2 игрока", Icons.Rounded.Sailing)
    )
    var selectedGame by remember { mutableStateOf<String?>(null) }
    var unavailableGame by remember { mutableStateOf<String?>(null) }

    unavailableGame?.let { game ->
        AlertDialog(
            onDismissRequest = { unavailableGame = null },
            containerColor = NexoColors.GraphiteCard,
            title = { Text(game, color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Эта игра пока не подключена. Сейчас доступна локальная партия в крестики-нолики. Остальные игры будут добавлены отдельными этапами.", color = NexoColors.TextSecondary) },
            confirmButton = { TextButton(onClick = { unavailableGame = null }) { Text("Понятно", color = NexoColors.Turquoise) } }
        )
    }

    if (selectedGame == "Крестики-нолики") {
        TicTacToeGame(onBack = { selectedGame = null })
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Игры", color = NexoColors.TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("Настольные игры для семьи и друзей", color = NexoColors.TextSecondary, fontSize = 13.sp)
        }
        item {
            NexoCard(containerColor = NexoColors.Turquoise.copy(alpha = 0.12f), borderColor = NexoColors.Turquoise.copy(alpha = 0.45f)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Groups, null, tint = NexoColors.Turquoise, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Играй вместе", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Приглашения друзьям и семейные партии появятся в следующих этапах", color = NexoColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }
        items(games.size) { index ->
            val game = games[index]
            NexoCard(onClick = { if (game.title == "Крестики-нолики") selectedGame = game.title else unavailableGame = game.title }) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(NexoColors.Turquoise.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Icon(game.icon, null, tint = NexoColors.Turquoise, modifier = Modifier.size(25.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(game.title, color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(game.subtitle, color = NexoColors.TextSecondary, fontSize = 12.sp)
                        Text(game.players, color = NexoColors.Turquoise, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = NexoColors.TextSecondary)
                }
            }
        }
        item {
            Text("Партии по приглашению из чата, синхронизация ходов и история игр будут подключены отдельным этапом.", color = NexoColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun TicTacToeGame(onBack: () -> Unit) {
    var cells by remember { mutableStateOf(List(9) { "" }) }
    var xTurn by remember { mutableStateOf(true) }
    val lines = listOf(
        listOf(0,1,2), listOf(3,4,5), listOf(6,7,8),
        listOf(0,3,6), listOf(1,4,7), listOf(2,5,8),
        listOf(0,4,8), listOf(2,4,6)
    )
    val winner = lines.firstNotNullOfOrNull { line ->
        val mark = cells[line[0]]
        if (mark.isNotEmpty() && line.all { cells[it] == mark }) mark else null
    }
    val draw = winner == null && cells.all { it.isNotEmpty() }
    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Назад", tint = NexoColors.TextPrimary) }
            Text("Крестики-нолики", color = NexoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(28.dp))
        Text(when { winner != null -> "Победили: $winner"; draw -> "Ничья"; else -> "Ход: ${if (xTurn) "X" else "O"}" }, color = NexoColors.Turquoise, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (row in 0..2) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (col in 0..2) {
                        val index = row * 3 + col
                        Box(
                            Modifier.size(92.dp).clip(RoundedCornerShape(16.dp))
                                .background(NexoColors.GraphiteCard)
                                .clickable(enabled = winner == null && !draw && cells[index].isEmpty()) {
                                    cells = cells.toMutableList().also { it[index] = if (xTurn) "X" else "O" }
                                    xTurn = !xTurn
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(cells[index], color = if (cells[index] == "X") NexoColors.Turquoise else NexoColors.Purple, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Button(onClick = { cells = List(9) { "" }; xTurn = true }, colors = ButtonDefaults.buttonColors(containerColor = NexoColors.Turquoise)) {
            Text("Новая партия", color = NexoColors.OnAccent)
        }
        Text("Локальная демонстрационная партия на одном устройстве", color = NexoColors.TextSecondary, fontSize = 11.sp)
    }
}
