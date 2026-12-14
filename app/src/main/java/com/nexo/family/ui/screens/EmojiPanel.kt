package com.nexo.family.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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

/** Панель эмодзи: недавние элементы, тематические категории и быстрые стикеры. */
@Composable
fun EmojiPanel(
    onPick: (String) -> Unit,
    onSendSticker: (String) -> Unit
) {
    var tab by remember { mutableStateOf(0) }
    var recentEmojis by remember { mutableStateOf<List<String>>(emptyList()) }
    val stickersTab = EMOJI_CATEGORIES.size + 1
    val stickers = remember { EMOJI_CATEGORIES.flatMap { it.second }.distinct().take(40) }

    fun rememberEmoji(emoji: String) {
        recentEmojis = (listOf(emoji) + recentEmojis.filterNot { it == emoji }).take(24)
    }

    Column(
        Modifier
            .fillMaxWidth()
            .height(260.dp)
            .background(NexoColors.SurfaceBar)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val recentSelected = tab == 0
            Text(
                text = "🕘 Недавние",
                color = if (recentSelected) NexoColors.OnAccent else NexoColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (recentSelected) NexoColors.Turquoise else NexoColors.GraphiteCard)
                    .clickable { tab = 0 }
                    .semantics {
                        contentDescription = "Недавние эмодзи"
                        role = Role.Button
                        selected = recentSelected
                    }
                    .padding(horizontal = 9.dp, vertical = 7.dp)
            )
            EMOJI_CATEGORIES.forEachIndexed { i, (icon, _) ->
                val selectedTab = tab == i + 1
                Text(
                    text = icon,
                    fontSize = 20.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selectedTab) NexoColors.GraphiteElevated else NexoColors.SurfaceBar)
                        .clickable { tab = i + 1 }
                        .semantics {
                            contentDescription = "Категория эмодзи $icon"
                            role = Role.Button
                            selected = selectedTab
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            val stickersSelected = tab == stickersTab
            Text(
                text = "Стикеры",
                color = if (stickersSelected) NexoColors.OnAccent else NexoColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (stickersSelected) NexoColors.Turquoise else NexoColors.GraphiteCard)
                    .clickable { tab = stickersTab }
                    .semantics {
                        contentDescription = "Стикеры"
                        role = Role.Button
                        selected = stickersSelected
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        val isStickerTab = tab == stickersTab
        val currentList = when {
            isStickerTab -> stickers
            tab == 0 -> recentEmojis
            else -> EMOJI_CATEGORIES[(tab - 1).coerceIn(0, EMOJI_CATEGORIES.lastIndex)].second
        }

        if (tab == 0 && recentEmojis.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Здесь появятся недавно использованные эмодзи",
                    color = NexoColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (isStickerTab) 5 else 8),
                contentPadding = PaddingValues(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(currentList, key = { it }) { emoji ->
                    Box(
                        Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(if (isStickerTab) 12.dp else 8.dp))
                            .clickable {
                                rememberEmoji(emoji)
                                if (isStickerTab) onSendSticker(emoji) else onPick(emoji)
                            }
                            .semantics {
                                contentDescription = if (isStickerTab) "Стикер $emoji" else "Эмодзи $emoji"
                                role = Role.Button
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(emoji, fontSize = if (isStickerTab) 36.sp else 24.sp)
                    }
                }
            }
        }
    }
}
