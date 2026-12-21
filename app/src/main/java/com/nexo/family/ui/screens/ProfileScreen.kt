package com.nexo.family.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.BuildConfig
import com.nexo.family.model.MemberRole
import com.nexo.family.ui.components.NexoAvatar
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.components.SectionLabel
import com.nexo.family.ui.theme.NexoColors

@Composable
fun ProfileScreen(
    displayName: String,
    email: String,
    role: MemberRole,
    biometricEnabled: Boolean,
    pinEnabled: Boolean,
    onBack: () -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onTogglePin: (Boolean) -> Unit,
    onRefreshServer: () -> Unit,
    onSignOut: () -> Unit,
    onCheckUpdate: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onActionInfo: (String, String) -> Unit
) {
    val initials = displayName.trim().take(2).uppercase().ifEmpty { "ВЫ" }
    var showAppearance by remember { mutableStateOf(false) }
    var showSignOutConfirmation by remember { mutableStateOf(false) }
    if (showAppearance) {
        AppearanceScreen(onBack = { showAppearance = false })
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NexoColors.DeepNavy)
    ) {
        Surface(color = NexoColors.SurfaceBar) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = NexoColors.TextPrimary)
                    }
                    Text(
                        "Профиль и настройки",
                        modifier = Modifier.semantics { heading() },
                        color = NexoColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.55f))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NexoCard {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "МОЙ ПРОФИЛЬ",
                                color = NexoColors.TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            )
                            Spacer(Modifier.weight(1f))
                            Surface(
                                color = NexoColors.TurquoiseDim,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    "v${BuildConfig.VERSION_NAME}",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    color = NexoColors.Turquoise,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NexoAvatar(
                                initials = initials,
                                accentColor = NexoColors.Turquoise,
                                size = 68.dp,
                            )
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    displayName,
                                    color = NexoColors.TextPrimary,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    email.ifEmpty { "Аккаунт Supabase" },
                                    color = NexoColors.Turquoise,
                                    fontSize = 13.sp
                                )
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    color = NexoColors.GraphiteElevated,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        "Роль: ${role.label}",
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        color = NexoColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { SectionLabel("Внешний вид и чаты") }

            item {
                NexoCard {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        SettingActionRow(
                            icon = Icons.Rounded.Palette,
                            title = "Оформление и чаты",
                            subtitle = "Цвета, ссылки, предпросмотр, GIF",
                            tint = NexoColors.Turquoise,
                            onClick = { showAppearance = true }
                        )
                    }
                }
            }

            item { SectionLabel("Уведомления") }

            item {
                NexoCard {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        SettingActionRow(
                            icon = Icons.Rounded.NotificationsActive,
                            title = "Настройки уведомлений",
                            subtitle = "Звук, вибрация, отображение и разрешения Android",
                            tint = NexoColors.Turquoise,
                            onClick = onOpenNotificationSettings
                        )
                        Text(
                            "Доставка сообщений и звонков работает отдельно. Здесь открываются только системные настройки уведомлений этого приложения.",
                            color = NexoColors.TextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(start = 54.dp, end = 16.dp, top = 0.dp, bottom = 12.dp)
                        )
                    }
                }
            }

            item { SectionLabel("Безопасность семьи") }

            item { EncryptionCard() }

            item { SosCard() }

            item { CallHistoryCard() }

            item { DevicesCard() }

            item { SimpleModeCard() }

            item { SectionLabel("Чаты") }

            item { ChatSettingsCard() }

            item { SectionLabel("Данные и память") }

            item { DataSettingsCard() }

            item { ArchiveCard() }

            item { SectionLabel("Безопасность и вход") }

            item {
                NexoCard {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        SettingSwitchRow(
                            icon = Icons.Rounded.Fingerprint,
                            title = "Биометрическая блокировка",
                            subtitle = "Вход по отпечатку или лицу",
                            checked = biometricEnabled,
                            onCheckedChange = onToggleBiometric
                        )
                        HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))
                        SettingSwitchRow(
                            icon = Icons.Rounded.Key,
                            title = "PIN-код приложения",
                            subtitle = "Дополнительная защита экрана",
                            checked = pinEnabled,
                            onCheckedChange = onTogglePin
                        )
                    }
                }
            }

            item { SectionLabel("Аккаунт и сервер") }

            item {
                NexoCard {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        SettingActionRow(
                            icon = Icons.Rounded.Sync,
                            title = "Обновить данные с сервера",
                            subtitle = "Синхронизировать семью, участников и чаты",
                            onClick = onRefreshServer
                        )
                        HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))
                        SettingActionRow(
                            icon = Icons.Rounded.SystemUpdate,
                            title = "Проверить обновления",
                            subtitle = "Текущая сборка v${BuildConfig.VERSION_NAME}",
                            onClick = onCheckUpdate
                        )
                        HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))
                        SettingActionRow(
                            icon = Icons.Rounded.Lock,
                            title = "Сквозное шифрование (E2EE)",
                            subtitle = "Активно: AES-256-GCM шифрование сообщений на устройстве",
                            onClick = {
                                onActionInfo(
                                    "Сквозное шифрование E2EE",
                                    "Все новые сообщения и метаданные вложений шифруются на устройстве алгоритмом AES-256-GCM (формат ENC1) перед отправкой в Supabase."
                                )
                            }
                        )
                        HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))
                        SettingActionRow(
                            icon = Icons.AutoMirrored.Rounded.Logout,
                            title = "Выйти из аккаунта",
                            subtitle = "Завершить текущую сессию на этом устройстве",
                            tint = NexoColors.DangerRed,
                            onClick = { showSignOutConfirmation = true }
                        )
                    }
                }
            }
        }

        if (showSignOutConfirmation) {
            AlertDialog(
                onDismissRequest = { showSignOutConfirmation = false },
                containerColor = NexoColors.GraphiteCard,
                shape = RoundedCornerShape(22.dp),
                title = {
                    Text(
                        "Выйти из аккаунта?",
                        color = NexoColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        "Сессия на этом устройстве будет завершена. Для следующего входа потребуется авторизация.",
                        color = NexoColors.TextSecondary
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showSignOutConfirmation = false
                            onSignOut()
                        }
                    ) {
                        Text("Выйти", color = NexoColors.DangerRed, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSignOutConfirmation = false }) {
                        Text("Отмена", color = NexoColors.TextSecondary)
                    }
                }
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = NexoColors.Turquoise, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(subtitle, color = NexoColors.TextSecondary, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { contentDescription = title },
            colors = SwitchDefaults.colors(
                checkedThumbColor = NexoColors.OnAccent,
                checkedTrackColor = NexoColors.Turquoise
            )
        )
    }
}

@Composable
private fun SettingActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: androidx.compose.ui.graphics.Color = NexoColors.Purple,
    onClick: () -> Unit
) {
    Surface(
        color = NexoColors.GraphiteCard,
        onClick = onClick,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(subtitle, color = NexoColors.TextSecondary, fontSize = 12.sp)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = NexoColors.TextSecondary)
        }
    }
}
