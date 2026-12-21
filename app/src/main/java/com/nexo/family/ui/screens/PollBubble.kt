package com.nexo.family.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.model.ReactionGroup
import com.nexo.family.ui.theme.NexoColors

private val keycaps = listOf("1️⃣", "2️⃣", "3️⃣", "4️⃣", "5️⃣", "6️⃣", "7️⃣", "8️⃣", "9️⃣")

private class PollOption(val number: Int, val text: String)

private fun parsePoll(text: String): Pair<String, List<PollOption>>? {
    val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.size < 3 || !lines[0].startsWith("📊")) return null
    val options = lines.drop(1).mapNotNull { line ->
        val match = Regex("^(\\d)\\.\\s+(.+)$").find(line) ?: return@mapNotNull null
        PollOption(match.groupValues[1].toInt(), match.groupValues[2])
    }
    return if (options.size >= 2) lines[0].removePrefix("📊").trim() to options else null
}

fun isPollText(text: String): Boolean = parsePoll(text) != null

/** Опрос с голосованием: голос — это реакция-цифра, один голос на человека. */
@Composable
fun PollBubble(text: String, reactions: List<ReactionGroup>, onReact: (String) -> Unit) {
    val (title, options) = parsePoll(text) ?: return
    val total = options.sumOf { option -> reactions.firstOrNull { it.emoji == keycaps[option.number - 1] }?.count ?: 0 }
    Column(Modifier.widthIn(min = 220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("📊 $title", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        options.forEach { option ->
            val emoji = keycaps[option.number - 1]
            val group = reactions.firstOrNull { it.emoji == emoji }
            val votes = group?.count ?: 0
            val mine = group?.mine == true
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (mine) NexoColors.Turquoise.copy(alpha = 0.18f) else NexoColors.GraphiteElevated)
                    .border(1.dp, if (mine) NexoColors.Turquoise else NexoColors.CardBorder, RoundedCornerShape(10.dp))
                    .clickable {
                        // один голос: снимаем свои остальные голоса и ставим этот
                        reactions.filter { it.mine && it.emoji in keycaps && it.emoji != emoji }.forEach { onReact(it.emoji) }
                        onReact(emoji)
                    }
                    .padding(10.dp)
            ) {
                Row {
                    Text(option.text, Modifier.weight(1f), color = NexoColors.TextPrimary, fontSize = 14.sp)
                    Text(if (mine) "✓ $votes" else "$votes", color = NexoColors.TextSecondary, fontSize = 13.sp)
                }
                if (total > 0) {
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(progress = { votes.toFloat() / total }, modifier = Modifier.fillMaxWidth().height(4.dp), color = NexoColors.Turquoise)
                }
            }
        }
        Text("Проголосовало: $total · нажмите вариант, чтобы выбрать", color = NexoColors.TextSecondary, fontSize = 11.sp)
    }
}
