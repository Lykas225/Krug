package com.nexo.family.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.model.ChatMessage
import com.nexo.family.model.ChatPreview
import com.nexo.family.model.ReactionGroup
import com.nexo.family.ui.components.NexoAvatar
import com.nexo.family.model.MessageKind
import com.nexo.family.ui.components.LinkifiedText
import com.nexo.family.ui.theme.NexoColors

/** Короткая подпись сообщения для цитаты и панели ответа. */
fun friendlyGameInviteText(text: String): String? {
    val slug = when {
        text.startsWith("krug://game-invite/") ->
            text.removePrefix("krug://game-invite/")
        text.trim() == "Приглашение в игру: Крестики-нолики" -> "tic_tac_toe"
        text.trim() == "Приглашение в игру: Шахматы" -> "chess"
        text.trim() == "Приглашение в игру: Шашки" -> "checkers"
        text.trim() == "Приглашение в игру: Морской бой" -> "battleship"
        else -> return null
    }
    if (slug !in setOf("tic_tac_toe", "chess", "checkers", "battleship")) return null
    val game = when (slug) {
        "tic_tac_toe" -> "Крестики-нолики"
        "chess" -> "Шахматы"
        "checkers" -> "Шашки"
        "battleship" -> "Морской бой"
        else -> return null
    }
    return "Приглашение в игру · $game"
}

fun replySnippet(m: ChatMessage): String = when (m.kind) {
    MessageKind.TEXT -> (friendlyGameInviteText(m.text) ?: m.text).replace('\n', ' ').trim().take(140)
    MessageKind.PHOTO -> if ((m.mediaMime ?: "").contains("gif")) "GIF" else "📷 Фото"
    MessageKind.VOICE -> "🎤 Голосовое сообщение"
    MessageKind.FILE -> "📎 " + (m.mediaName ?: "Файл")
}

@Composable
fun DateChip(label: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(Modifier.weight(1f).height(1.dp).background(NexoColors.CardBorder.copy(alpha = 0.72f)))
        Text(
            text = label,
            color = NexoColors.TextPrimary.copy(alpha = 0.9f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .clip(RoundedCornerShape(50))
                .background(NexoColors.GraphiteCard)
                .border(1.dp, NexoColors.CardBorder, RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        )
        Box(Modifier.weight(1f).height(1.dp).background(NexoColors.CardBorder.copy(alpha = 0.72f)))
    }
}

/** Панель «Ответить: …» над полем ввода. */
@Composable
fun ReplyBar(name: String, snippet: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(NexoColors.GraphiteCard.copy(alpha = 0.92f))
            .border(1.dp, NexoColors.CardBorder, RoundedCornerShape(16.dp))
            .padding(start = 10.dp, end = 5.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
                .background(NexoColors.Turquoise.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(9.dp))
        Box(Modifier.width(3.dp).height(36.dp).clip(RoundedCornerShape(2.dp)).background(NexoColors.Turquoise))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text("Ответить: $name", color = NexoColors.Turquoise, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(snippet, color = NexoColors.TextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        androidx.compose.material3.IconButton(onClick = onClose) {
            Icon(Icons.Rounded.Close, contentDescription = "Отменить ответ", tint = NexoColors.TextSecondary)
        }
    }
}

/** Кружок выбора сообщения (режим «Выбрать»). */
@Composable
fun SelectDot(selected: Boolean, modifier: Modifier = Modifier) {
    val fill by animateColorAsState(if (selected) NexoColors.Turquoise else Color.Transparent)
    val stroke by animateColorAsState(if (selected) NexoColors.Turquoise else NexoColors.TextSecondary.copy(alpha = 0.72f))
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(fill)
            .border(2.dp, stroke, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = NexoColors.OnAccent, modifier = Modifier.size(15.dp))
    }
}

/** Время, пометка «изм.» и галочки доставки. */
@Composable
fun MessageMeta(msg: ChatMessage) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (msg.isEdited) Text("изм. ", color = NexoColors.TextSecondary, fontSize = 10.sp)
        Text(msg.time, color = NexoColors.TextSecondary, fontSize = 10.sp)
        if (msg.isMine) {
            Spacer(Modifier.width(3.dp))
            when (msg.deliveryStatus) {
                com.nexo.family.model.MessageDeliveryStatus.SENDING -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Отправка", tint = NexoColors.TextSecondary, modifier = Modifier.size(12.dp))
                com.nexo.family.model.MessageDeliveryStatus.FAILED -> Icon(Icons.Rounded.Close, contentDescription = "Не отправлено", tint = NexoColors.DangerRed, modifier = Modifier.size(12.dp))
                com.nexo.family.model.MessageDeliveryStatus.SENT -> {
                    if (msg.readByCount > 0) {
                        Icon(Icons.Rounded.DoneAll, contentDescription = if (msg.isRead) "Прочитано всеми" else "Прочитано частью участников", tint = if (msg.isRead) NexoColors.Turquoise else NexoColors.TextSecondary, modifier = Modifier.size(14.dp))
                        if (msg.readRecipientCount > 1) Text("${msg.readByCount}/${msg.readRecipientCount}", color = NexoColors.TextSecondary, fontSize = 9.sp)
                    } else {
                        Icon(Icons.Rounded.Check, contentDescription = "Отправлено", tint = NexoColors.TextSecondary, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
    }
}
/**
 * Текст сообщения с цитатой и временем в одной строке, если оно помещается (как в Telegram).
 * Если сообщение короткое, пузырь по ширине совпадает с текстом.
 */
@Composable
fun TextWithQuoteAndMeta(
    msg: ChatMessage,
    quoteAccent: Color,
    onQuoteClick: () -> Unit
) {
    var lastLineRight by remember(msg.id, msg.text) { mutableIntStateOf(0) }
    val hasReply = msg.replyToId != null

    Layout(
        content = {
            // 0 — фон цитаты (растягивается на всю ширину пузыря)
            Box(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(quoteAccent.copy(alpha = 0.16f))
                    .drawBehind {
                        drawRect(quoteAccent, size = Size(3.dp.toPx(), size.height))
                    }
                    .clickable(enabled = hasReply, onClick = onQuoteClick)
            )
            // 1 — содержимое цитаты
            Box {
                if (hasReply) {
                    Column(Modifier.padding(start = 10.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)) {
                        Text(
                            msg.replyName.orEmpty(),
                            color = quoteAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            msg.replyText.orEmpty(),
                            color = NexoColors.TextPrimary.copy(alpha = 0.8f), fontSize = 12.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            // 2 — текст сообщения
            LinkifiedText(
                text = msg.text,
                color = NexoColors.TextPrimary,
                linkColor = NexoColors.Turquoise,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                onTextLayout = { r ->
                    val right = kotlin.math.ceil(r.getLineRight(r.lineCount - 1)).toInt()
                    if (right != lastLineRight) lastLineRight = right
                }
            )
            // 3 — время
            Box { MessageMeta(msg) }
        }
    ) { measurables, constraints ->
        val gap = 8.dp.roundToPx()
        val quoteGap = if (hasReply) 4.dp.roundToPx() else 0
        val maxW = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0)

        val quoteP = measurables[1].measure(loose)
        val textP = measurables[2].measure(loose)
        val metaP = measurables[3].measure(Constraints())

        val fitsOnLastLine = lastLineRight + gap + metaP.width <= maxW
        val textBlockW = if (fitsOnLastLine) {
            maxOf(textP.width, lastLineRight + gap + metaP.width)
        } else {
            maxOf(textP.width, metaP.width)
        }
        val contentW = minOf(maxW, maxOf(textBlockW, quoteP.width))
        val bgP = measurables[0].measure(
            Constraints.fixed(if (hasReply) contentW else 0, if (hasReply) quoteP.height else 0)
        )

        val textTop = quoteP.height + quoteGap
        val textH = if (fitsOnLastLine) textP.height else textP.height + metaP.height
        val height = textTop + textH

        layout(contentW, height) {
            bgP.placeRelative(0, 0)
            quoteP.placeRelative(0, 0)
            textP.placeRelative(0, textTop)
            metaP.placeRelative(contentW - metaP.width, height - metaP.height)
        }
    }
}

private data class MenuAction(val icon: ImageVector, val title: String, val tint: Color, val onClick: () -> Unit)

val QUICK_REACTIONS = listOf("👍", "❤️", "😂", "😮", "🔥", "😢")

/** Меню сообщения по долгому нажатию: реакции и действия. */
@Composable
fun MessageActionsDialog(
    msg: ChatMessage,
    canReply: Boolean,
    onDismiss: () -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSelect: () -> Unit,
    onReact: (String) -> Unit,
    isTranslated: Boolean = false,
    canEdit: Boolean = true,
    canTranslate: Boolean = true,
    onTranslate: () -> Unit = {}
) {
    val actions = buildList {
        if (canReply) add(MenuAction(Icons.AutoMirrored.Rounded.Reply, "Ответить", NexoColors.TextPrimary, onReply))
        if (msg.kind == MessageKind.TEXT) add(MenuAction(Icons.Rounded.ContentCopy, "Копировать", NexoColors.TextPrimary, onCopy))
        if (msg.kind == MessageKind.TEXT && canTranslate) add(
            MenuAction(
                Icons.Rounded.Translate,
                if (isTranslated) "Скрыть перевод" else "Перевести",
                NexoColors.TextPrimary,
                onTranslate
            )
        )
        if (canReply) add(MenuAction(Icons.AutoMirrored.Rounded.Send, "Переслать", NexoColors.TextPrimary, onForward))
        if (canReply) add(
            MenuAction(
                Icons.Rounded.PushPin,
                if (msg.isPinned) "Открепить" else "Закрепить",
                NexoColors.TextPrimary,
                onTogglePin
            )
        )
        if (msg.isMine && msg.kind == MessageKind.TEXT && canEdit) add(MenuAction(Icons.Rounded.Edit, "Изменить", NexoColors.TextPrimary, onEdit))
        add(MenuAction(Icons.Rounded.CheckBox, "Выбрать", NexoColors.TextPrimary, onSelect))
        if (msg.isMine) add(MenuAction(Icons.Rounded.Delete, "Удалить", NexoColors.DangerRed, onDelete))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NexoColors.GraphiteCard,
        shape = RoundedCornerShape(22.dp),
        title = null,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (canReply) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        QUICK_REACTIONS.forEach { e ->
                            val mine = msg.reactions.firstOrNull { it.emoji == e }?.mine == true
                            Text(
                                text = e,
                                fontSize = 24.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (mine) NexoColors.Turquoise.copy(alpha = 0.3f) else Color.Transparent)
                                    .clickable { onReact(e) }
                                    .padding(6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    replySnippet(msg),
                    color = NexoColors.TextSecondary, fontSize = 13.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NexoColors.GraphiteElevated.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
                actions.forEach { a ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .clickable { a.onClick() }
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                                .background(a.tint.copy(alpha = if (a.tint == NexoColors.DangerRed) 0.12f else 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(a.icon, contentDescription = null, tint = a.tint, modifier = Modifier.size(19.dp))
                        }
                        Spacer(Modifier.width(13.dp))
                        Text(a.title, color = a.tint, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        },
        confirmButton = {}
    )
}

/** Реакции под сообщением. */
@Composable
fun ReactionChips(reactions: List<ReactionGroup>, onReact: (String) -> Unit) {
    Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        reactions.take(6).forEach { r ->
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (r.mine) NexoColors.Turquoise.copy(alpha = 0.22f) else NexoColors.GraphiteCard.copy(alpha = 0.94f))
                    .border(1.dp, if (r.mine) NexoColors.Turquoise else NexoColors.CardBorder, RoundedCornerShape(14.dp))
                    .clickable { onReact(r.emoji) }
                    .defaultMinSize(minHeight = 32.dp)
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(r.emoji, fontSize = 13.sp)
                if (r.count > 1) {
                    Spacer(Modifier.width(3.dp))
                    Text("${r.count}", color = NexoColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** Плашка «Закреплённое сообщение» под шапкой чата. */
@Composable
fun PinnedBanner(count: Int, snippet: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NexoColors.GraphiteCard.copy(alpha = 0.96f))
            .border(width = 1.dp, color = NexoColors.CardBorder, shape = RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(width = 30.dp, height = 30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(NexoColors.Turquoise.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.PushPin, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (count > 1) "Закреплённое сообщение ($count)" else "Закреплённое сообщение",
                color = NexoColors.Turquoise, fontSize = 12.sp, fontWeight = FontWeight.Bold
            )
            Text(snippet, color = NexoColors.TextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = NexoColors.TextSecondary, modifier = Modifier.size(19.dp))
    }
}

/** Выбор чата для пересылки. */
@Composable
fun ForwardDialog(chats: List<ChatPreview>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NexoColors.GraphiteCard,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Переслать в…", color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                if (chats.isEmpty()) {
                    Text("Нет доступных чатов", color = NexoColors.TextSecondary)
                }
                chats.forEach { c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(c.id) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NexoAvatar(initials = c.initials, accentColor = c.accentColor, size = 38.dp, isOnline = false)
                        Spacer(Modifier.width(12.dp))
                        Text(c.title, color = NexoColors.TextPrimary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = NexoColors.TextSecondary) } }
    )
}


/** Сообщение из 1–3 эмодзи показывается крупно, без пузыря (как стикер). */
fun isEmojiOnly(text: String): Boolean {
    val t = text.trim()
    if (t.isEmpty() || t.length > 24) return false
    var count = 0
    var i = 0
    while (i < t.length) {
        val cp = t.codePointAt(i)
        i += Character.charCount(cp)
        when {
            cp == 0x200D || cp == 0xFE0F || cp == 0x20E3 || cp == 0x20 || cp in 0x1F3FB..0x1F3FF -> Unit
            cp in 0x1F300..0x1FAFF || cp in 0x2600..0x27BF || cp in 0x2B00..0x2BFF ||
                cp in 0x1F000..0x1F2FF || cp in 0x2190..0x21FF || cp in 0x2300..0x23FF -> count++
            else -> return false
        }
    }
    return count in 1..3
}
