package com.nexo.family.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.model.NexoTab
import com.nexo.family.ui.theme.NexoColors
import com.nexo.family.ui.theme.ThemeManager

@Composable
fun NexoTopBar(
    familyName: String,
    userDisplayName: String,
    onlineCount: Int,
    unreadNotifications: Int,
    onNotificationsClick: () -> Unit,
    onProfileClick: () -> Unit
,
    onNewChat: () -> Unit = {}) {
    Surface(color = NexoColors.DeepNavy, tonalElevation = 0.dp) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Groups, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(34.dp))
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Круг", maxLines = 1, color = NexoColors.TextPrimary, fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp)
                    Spacer(Modifier.height(1.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(NexoColors.SuccessGreen))
                        Spacer(Modifier.width(6.dp))
                        Text("${onlineCount.coerceAtLeast(0)} в сети", color = NexoColors.TextSecondary,
                            fontSize = 11.sp, maxLines = 1)
                    }
                }
                Box(
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                        .background(NexoColors.GraphiteCard)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Открыть уведомления",
                            onClick = onNotificationsClick
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadNotifications > 0) {
                                Badge(containerColor = NexoColors.DangerRed) {
                                    Text(
                                        text = if (unreadNotifications > 99) "99+" else unreadNotifications.toString(),
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsNone,
                            contentDescription = if (unreadNotifications > 0) {
                                "Уведомления, непрочитанных: ${if (unreadNotifications > 99) "более 99" else unreadNotifications}"
                            } else {
                                "Уведомления, новых нет"
                            },
                            tint = NexoColors.TextPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(NexoColors.Turquoise)
                        .clickable(role = Role.Button, onClickLabel = "Новый чат", onClick = onNewChat),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Add, "Новый чат", tint = NexoColors.OnAccent, modifier = Modifier.size(24.dp)) }
            }
            HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.35f), thickness = 1.dp)
        }
    }
}

@Composable
fun NexoBottomBar(currentTab: NexoTab, onTabSelected: (NexoTab) -> Unit) {
    Surface(color = NexoColors.SurfaceBar, tonalElevation = 8.dp) {
        Column {
            HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.45f), thickness = 1.dp)
            NavigationBar(
                containerColor = NexoColors.SurfaceBar,
                tonalElevation = 0.dp,
                modifier = Modifier.navigationBarsPadding().height(64.dp)
            ) {
                val items: List<Pair<NexoTab, ImageVector>> = listOf(
                    NexoTab.CHATS to Icons.Rounded.ChatBubbleOutline,
                    NexoTab.FAMILY to Icons.Rounded.Groups,
                    NexoTab.MEDIA to Icons.Rounded.PhotoLibrary,
                    NexoTab.GAMES to Icons.Rounded.SportsEsports,
                    NexoTab.SETTINGS to Icons.Rounded.Person
                ).filter { !com.nexo.family.data.SimplePrefs.enabled || it.first in setOf(NexoTab.CHATS, NexoTab.FAMILY, NexoTab.SETTINGS) }
                items.forEach { (tab, icon) ->
                    val activeTab = when (currentTab) {
                        NexoTab.EVENTS -> NexoTab.FAMILY
                        NexoTab.GALLERY -> NexoTab.MEDIA
                        else -> currentTab
                    }
                    val selected = activeTab == tab
                    val activeColor = NexoColors.Turquoise
                    val indicatorColor = NexoColors.TurquoiseDim
                    NavigationBarItem(
                        selected = selected, onClick = { onTabSelected(tab) },
                        icon = {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) indicatorColor else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = if (selected) "${tab.title}, выбрано" else tab.title,
                                    modifier = Modifier.size(if (selected) 23.dp else 21.dp)
                                )
                            }
                        },
                        label = {
                            Text(when (tab) { NexoTab.FAVORITES -> "Избр."; NexoTab.SETTINGS -> "Настр."; else -> tab.title }, fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1, softWrap = false)
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = activeColor, selectedTextColor = activeColor,
                            indicatorColor = indicatorColor,
                            unselectedIconColor = NexoColors.TextSecondary.copy(alpha = 0.78f),
                            unselectedTextColor = NexoColors.TextSecondary.copy(alpha = 0.78f)
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun NexoAvatar(
    initials: String,
    accentColor: Color,
    size: Dp = 52.dp,
    isOnline: Boolean = false,
    modifier: Modifier = Modifier,
    avatarBytes: ByteArray? = null
) {
    val avatarBitmap = rememberDecodedImage(avatarBytes)
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.18f))
                .border(1.5.dp, accentColor.copy(alpha = 0.65f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (avatarBitmap != null) {
                Image(
                    bitmap = avatarBitmap,
                    contentDescription = "Аватар чата",
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(
                    text = initials,
                    color = accentColor,
                    fontSize = (size.value * 0.34f).sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(size * 0.27f)
                    .clip(CircleShape)
                    .background(NexoColors.DeepNavy)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(NexoColors.SuccessGreen)
            )
        }
    }
}

@Composable
fun NexoCard(
    modifier: Modifier = Modifier,
    borderColor: Color = NexoColors.CardBorder.copy(alpha = 0.7f),
    containerColor: Color = NexoColors.GraphiteCard,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(ThemeManager.cardCornerRadius.dp)
    val glass = NexoColors.GlassMode
    val surfaceModifier = if (glass) {
        modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.075f),
                        containerColor,
                        Color.White.copy(alpha = 0.025f)
                    )
                )
            )
    } else {
        modifier
    }
    val cardModifier = if (onClick != null) {
        surfaceModifier.clip(shape).clickable { onClick() }
    } else {
        surfaceModifier
    }
    val cardBorder = if (glass) {
        BorderStroke(
            1.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.38f),
                    borderColor.copy(alpha = 0.50f),
                    Color.White.copy(alpha = 0.10f)
                )
            )
        )
    } else {
        BorderStroke(1.dp, borderColor)
    }
    Card(
        modifier = cardModifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = if (glass) Color.Transparent else containerColor),
        border = cardBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = if (glass) 3.dp else 0.dp),
        content = content
    )
}

@Composable
fun SectionLabel(title: String, trailing: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            color = NexoColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp
        )
        if (trailing != null) {
            Text(
                text = trailing,
                color = NexoColors.Turquoise,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/** Единое пустое состояние: иконка в круге + заголовок + подпись. */
@Composable
fun NexoEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(NexoColors.GraphiteCard.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NexoColors.Turquoise,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            color = NexoColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = NexoColors.TextSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}
