package com.nexo.family.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.model.NexoTab
import com.nexo.family.ui.theme.NexoColors

@Composable
fun NexoTopBar(
    familyName: String,
    userDisplayName: String,
    onlineCount: Int,
    unreadNotifications: Int,
    onNotificationsClick: () -> Unit,
    onProfileClick: () -> Unit
) {
    Surface(
        color = NexoColors.DeepNavy,
        tonalElevation = 0.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(NexoColors.Turquoise, NexoColors.Purple)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "К",
                        color = NexoColors.OnAccent,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Круг",
                        color = NexoColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(NexoColors.SuccessGreen)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "$familyName  ·  $onlineCount в сети",
                            color = NexoColors.TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(NexoColors.GraphiteCard)
                        .clickable { onNotificationsClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = "Уведомления",
                        tint = NexoColors.TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                    if (unreadNotifications > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 7.dp, end = 7.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(NexoColors.DangerRed)
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                NexoAvatar(
                    initials = userDisplayName.trim().take(2).uppercase().ifEmpty { "?" },
                    accentColor = NexoColors.Turquoise,
                    size = 42.dp,
                    modifier = Modifier.clickable { onProfileClick() }
                )
            }
            HorizontalDivider(
                color = NexoColors.CardBorder.copy(alpha = 0.35f),
                thickness = 1.dp
            )
        }
    }
}

@Composable
fun NexoBottomBar(
    currentTab: NexoTab,
    onTabSelected: (NexoTab) -> Unit
) {
    Surface(
        color = NexoColors.SurfaceBar,
        tonalElevation = 8.dp
    ) {
        Column {
            HorizontalDivider(
                color = NexoColors.CardBorder.copy(alpha = 0.45f),
                thickness = 1.dp
            )
            NavigationBar(
                containerColor = NexoColors.SurfaceBar,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .navigationBarsPadding()
                    .height(76.dp)
            ) {
                val items: List<Pair<NexoTab, ImageVector>> = listOf(
                    NexoTab.CHATS to Icons.Rounded.ChatBubbleOutline,
                    NexoTab.FAMILY to Icons.Rounded.Groups,
                    NexoTab.EVENTS to Icons.Rounded.CalendarMonth,
                    NexoTab.GALLERY to Icons.Rounded.PhotoLibrary,
                    NexoTab.AI to Icons.Rounded.AutoAwesome
                )
                items.forEach { (tab, icon) ->
                    val selected = currentTab == tab
                    val activeColor = if (tab == NexoTab.AI) NexoColors.Purple else NexoColors.Turquoise
                    val indicatorColor = if (tab == NexoTab.AI) NexoColors.PurpleDim else NexoColors.TurquoiseDim
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onTabSelected(tab) },
                        icon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.title,
                                modifier = Modifier.size(if (selected) 24.dp else 22.dp)
                            )
                        },
                        label = {
                            val barDensity = androidx.compose.ui.platform.LocalDensity.current
                            androidx.compose.runtime.CompositionLocalProvider(
                                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                                    barDensity.density,
                                    minOf(barDensity.fontScale, 1.0f)
                                )
                            ) {
                                Text(
                                    text = tab.title,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = activeColor,
                            selectedTextColor = activeColor,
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
    val avatarBitmap = remember(avatarBytes) {
        avatarBytes?.let { bytes -> runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull() }
    }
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
    val shape = RoundedCornerShape(20.dp)
    val cardModifier = if (onClick != null) {
        modifier.clip(shape).clickable { onClick() }
    } else {
        modifier
    }
    Card(
        modifier = cardModifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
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
