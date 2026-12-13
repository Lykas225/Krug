package com.nexo.family.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.ui.theme.NexoColors

private val EMOJI_CATEGORIES: List<Pair<String, List<String>>> = listOf(
    "😀" to listOf(
        "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣", "😊", "😇", "🙂", "😉", "😍", "🥰", "😘", "😗",
        "😋", "😛", "😜", "🤪", "🤗", "🤔", "😐", "😶", "🙄", "😏", "😴", "🥱", "😌", "😔", "😢", "😭",
        "😤", "😡", "🤯", "😳", "🥺", "😱", "😨", "😰", "🤒", "🤢", "🥳", "😎", "🤓", "🫡", "🙃", "😬"
    ),
    "👍" to listOf(
        "👍", "👎", "👌", "✌️", "🤞", "🤟", "🤘", "🤙", "👏", "🙌", "🙏", "🤝", "💪", "👋", "🖐️", "✋",
        "👀", "🫶", "🤲", "☝️", "👆", "👇", "👉", "👈", "✍️", "🤌", "🫰", "🦾"
    ),
    "❤️" to listOf(
        "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "🤎", "💔", "❤️‍🔥", "💕", "💞", "💓", "💗", "💖",
        "💘", "💝", "💋", "🌹", "🎁", "🎉", "🎂", "🥂", "🍾", "✨", "🌟", "💯"
    ),
    "👨‍👩‍👧" to listOf(
        "👨‍👩‍👧", "👨‍👩‍👧‍👦", "👩‍👧", "👨‍👧", "👶", "👧", "👦", "👩", "👨", "👵", "👴", "🧑", "🏠", "🚗", "✈️", "🏖️",
        "🎄", "🎅", "🐶", "🐱", "🐰", "🐻", "🦊", "🐼", "🦁", "🐸", "🐵", "🐧"
    ),
    "🍕" to listOf(
        "🍕", "🍔", "🍟", "🌭", "🍿", "🍩", "🍪", "🍰", "🍫", "🍎", "🍌", "🍓", "🍇", "🍉", "🥗", "🍜",
        "🍣", "🥘", "☕", "🍵", "🍺", "🍷", "🥤", "🍳", "🥞", "🧀", "🥐", "🍞"
    ),
    "⚽" to listOf(
        "⚽", "🏀", "🏈", "🎾", "🏐", "🎱", "🏆", "🥇", "🎮", "🎧", "🎬", "📷", "📞", "💻", "📱", "💡",
        "🔥", "💥", "⭐", "☀️", "🌙", "⚡", "🌈", "☔", "❄️", "🌊", "🍀", "🎵"
    )
)

/** Панель эмодзи над полем ввода. Нажатие вставляет эмодзи в текст, «Стикеры» отправляют крупный эмодзи сразу. */
@Composable
fun EmojiPanel(
    onPick: (String) -> Unit,
    onSendSticker: (String) -> Unit
) {
    var tab by remember { mutableStateOf(0) }
    val stickersTab = EMOJI_CATEGORIES.size
    Column(
        Modifier
            .fillMaxWidth()
            .height(260.dp)
            .background(NexoColors.SurfaceBar)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EMOJI_CATEGORIES.forEachIndexed { i, (icon, _) ->
                Text(
                    text = icon,
                    fontSize = 20.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (tab == i) NexoColors.GraphiteElevated else NexoColors.SurfaceBar)
                        .clickable { tab = i }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "Стикеры",
                color = if (tab == stickersTab) NexoColors.OnAccent else NexoColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (tab == stickersTab) NexoColors.Turquoise else NexoColors.GraphiteCard)
                    .clickable { tab = stickersTab }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        if (tab == stickersTab) {
            val stickers = EMOJI_CATEGORIES.flatMap { it.second }.distinct().take(40)
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                contentPadding = PaddingValues(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(stickers) { e ->
                    Box(
                        Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp)).clickable { onSendSticker(e) },
                        contentAlignment = Alignment.Center
                    ) { Text(e, fontSize = 36.sp) }
                }
            }
        } else {
            val list = EMOJI_CATEGORIES[tab.coerceIn(0, EMOJI_CATEGORIES.lastIndex)].second
            LazyVerticalGrid(
                columns = GridCells.Fixed(8),
                contentPadding = PaddingValues(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(list) { e ->
                    Box(
                        Modifier.aspectRatio(1f).clip(RoundedCornerShape(8.dp)).clickable { onPick(e) },
                        contentAlignment = Alignment.Center
                    ) { Text(e, fontSize = 24.sp) }
                }
            }
        }
    }
}
