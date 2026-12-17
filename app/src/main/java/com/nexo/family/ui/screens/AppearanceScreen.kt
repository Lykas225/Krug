package com.nexo.family.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.ui.components.LinkifiedText
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.components.SectionLabel
import com.nexo.family.ui.theme.ChatPrefs
import com.nexo.family.ui.theme.NexoColors
import com.nexo.family.ui.theme.NexoThemeConfig
import com.nexo.family.ui.theme.ThemeManager

private enum class ColorTarget(val title: String, val subtitle: String, val allowAuto: Boolean = false) {
    ACCENT("Основной акцент", "Кнопки, ссылки, значки"),
    ACCENT2("Второй акцент", "Видеозвонок, голосовые, детали"),
    BACKGROUND("Фон", "Общий фон приложения"),
    CARD("Карточки и панели", "Списки, поле ввода"),
    TEXT("Цвет текста", "Основной текст"),
    BUBBLE_MINE("Мои сообщения", "Цвет моих пузырей в чате", true),
    BUBBLE_OTHER("Чужие сообщения", "Цвет пузырей собеседников", true)
}

private fun currentColor(cfg: NexoThemeConfig, t: ColorTarget): Color = when (t) {
    ColorTarget.ACCENT -> cfg.accent
    ColorTarget.ACCENT2 -> cfg.accent2
    ColorTarget.BACKGROUND -> cfg.background
    ColorTarget.CARD -> cfg.card
    ColorTarget.TEXT -> cfg.text
    ColorTarget.BUBBLE_MINE -> cfg.bubbleMine ?: NexoColors.BubbleMine
    ColorTarget.BUBBLE_OTHER -> cfg.bubbleOther ?: NexoColors.BubbleOther
}

private fun withColor(cfg: NexoThemeConfig, t: ColorTarget, c: Color?): NexoThemeConfig {
    val base = cfg.copy(presetId = "custom")
    return when (t) {
        ColorTarget.ACCENT -> base.copy(accent = c ?: cfg.accent)
        ColorTarget.ACCENT2 -> base.copy(accent2 = c ?: cfg.accent2)
        ColorTarget.BACKGROUND -> base.copy(background = c ?: cfg.background)
        ColorTarget.CARD -> base.copy(card = c ?: cfg.card)
        ColorTarget.TEXT -> base.copy(text = c ?: cfg.text)
        ColorTarget.BUBBLE_MINE -> base.copy(bubbleMine = c)
        ColorTarget.BUBBLE_OTHER -> base.copy(bubbleOther = c)
    }
}

@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val cfg = ThemeManager.config
    var editing by remember { mutableStateOf<ColorTarget?>(null) }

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
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = NexoColors.TextPrimary)
                    }
                    Text("Оформление и чаты", color = NexoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.55f))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { PreviewCard() }

            item {
                val activePreset = ThemeManager.presets.firstOrNull { it.id == cfg.presetId }
                NexoCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(cfg.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "К",
                                color = if (cfg.accent.luminance() > 0.45f) Color(0xFF0A101F) else Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Текущая палитра",
                                color = NexoColors.TextSecondary,
                                fontSize = 11.sp
                            )
                            Text(
                                activePreset?.title ?: "Свои цвета",
                                color = NexoColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Surface(
                            color = NexoColors.TurquoiseDim,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                "Активна",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                color = NexoColors.Turquoise,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            item { SectionLabel("Тема") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ThemeManager.presets, key = { it.id }) { preset ->
                        PresetChip(
                            title = preset.title,
                            c = preset.config,
                            selected = cfg.presetId == preset.id,
                            onClick = { ThemeManager.update(preset.config) }
                        )
                    }
                }
            }
            item {
                NexoCard {
                    SwitchSettingRow(
                        title = "Прозрачное стекло",
                        subtitle = "Полупрозрачные панели и карточки в едином стиле",
                        checked = cfg.glass,
                        onChecked = { ThemeManager.update(ThemeManager.config.copy(glass = it)) }
                    )
                }
            }

            item { SectionLabel("Фоны чатов") }
            item {
                NexoCard {
                    Column(
                        Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Градиенты можно выбрать в настройках конкретного чата. Новые фоны добавлены в общую галерею.",
                            color = NexoColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(WALLPAPER_PRESETS, key = { it.first }) { preset ->
                                Column(
                                    modifier = Modifier.width(104.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(76.dp)
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(Brush.verticalGradient(preset.second))
                                            .semantics {
                                                contentDescription = "Предпросмотр фона: ${preset.first}"
                                            }
                                    )
                                    Text(
                                        preset.first,
                                        color = NexoColors.TextPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { SectionLabel("Свои цвета") }
            item {
                NexoCard {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        ColorTarget.values().forEachIndexed { index, target ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = NexoColors.CardBorder.copy(alpha = 0.5f),
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                            ColorRow(
                                title = target.title,
                                subtitle = if (target.allowAuto && (if (target == ColorTarget.BUBBLE_MINE) cfg.bubbleMine else cfg.bubbleOther) == null) "${target.subtitle} • авто" else target.subtitle,
                                color = currentColor(cfg, target),
                                onClick = { editing = target }
                            )
                        }
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = { ThemeManager.reset() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Сбросить к цветам NEXO", color = NexoColors.TextPrimary)
                }
            }

            item { SectionLabel("Звонки") }
            item {
                NexoCard {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Text(
                            "Качество видео",
                            color = NexoColors.TextSecondary, fontSize = 12.sp,
                            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp)
                        )
                        VideoQualityRow(0, "HD • 720p", "Хорошая чёткость, оптимально для связи")
                        VideoQualityRow(1, "Full HD • 1080p", "Самая чёткая картинка, больше трафика и нагрузки")
                        VideoQualityRow(2, "Экономия • 360p", "Для слабого интернета")
                        HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchSettingRow(
                            title = "Мелодия звонка в беззвучном режиме",
                            subtitle = "Входящий звонок играет через громкость мультимедиа и вибрирует",
                            checked = ChatPrefs.ringtoneAlways,
                            onChecked = { ChatPrefs.updateRingtoneAlways(it) }
                        )
                        HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))
                        SwitchSettingRow(
                            title = "Зеркальное отражение моей камеры",
                            subtitle = "Выключено: вы видите себя так же, как вас видит собеседник",
                            checked = ChatPrefs.mirrorSelf,
                            onChecked = { ChatPrefs.updateMirrorSelf(it) }
                        )
                        HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Экран разговора как в Telegram", color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(
                                    if (ChatPrefs.callUiCrashed && !ChatPrefs.customCallUi)
                                        "Выключено автоматически: прошлый запуск не удался. Звонок идёт в стандартном окне Jitsi."
                                    else "Свои кнопки, таймер и аватар поверх звонка. Если выключить, будет стандартное окно Jitsi.",
                                    color = NexoColors.TextSecondary, fontSize = 12.sp
                                )
                            }
                            Switch(
                                checked = ChatPrefs.customCallUi,
                                onCheckedChange = { ChatPrefs.updateCustomCallUi(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = NexoColors.OnAccent,
                                    checkedTrackColor = NexoColors.Turquoise
                                )
                            )
                        }
                        Text(
                            "Если связь слабая, Jitsi может автоматически снижать качество. Настройка действует со следующего звонка.",
                            color = NexoColors.TextSecondary, fontSize = 12.sp,
                            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 12.dp)
                        )
                    }
                }
            }

            item { SectionLabel("Ссылки в чатах") }
            item {
                NexoCard {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Предпросмотр ссылок", color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(
                                    "Карточка с названием и картинкой страницы. Загружается на вашем телефоне: сайт увидит ваш адрес в сети.",
                                    color = NexoColors.TextSecondary, fontSize = 12.sp
                                )
                            }
                            Switch(
                                checked = ChatPrefs.linkPreviews,
                                onCheckedChange = { ChatPrefs.updateLinkPreviews(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = NexoColors.OnAccent,
                                    checkedTrackColor = NexoColors.Turquoise
                                )
                            )
                        }
                        HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))
                        Text(
                            "Как открывать ссылки",
                            color = NexoColors.TextSecondary, fontSize = 12.sp,
                            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp)
                        )
                        LinkModeRow(0, "В браузере по умолчанию", "Сразу откроется ваш основной браузер")
                        LinkModeRow(1, "Спрашивать, каким браузером", "Каждый раз показывать список браузеров")
                        LinkModeRow(2, "В окне приложения", "Страница откроется поверх чата и вернёт вас назад")
                    }
                }
            }


        }
    }

    val target = editing
    if (target != null) {
        val isAutoNow = (target == ColorTarget.BUBBLE_MINE && cfg.bubbleMine == null) ||
            (target == ColorTarget.BUBBLE_OTHER && cfg.bubbleOther == null)
        ColorPickerDialog(
            title = target.title,
            initial = currentColor(cfg, target),
            allowAuto = target.allowAuto && !isAutoNow,
            onDismiss = { editing = null },
            onPick = { c ->
                ThemeManager.update(withColor(ThemeManager.config, target, c))
                editing = null
            },
            onAuto = {
                ThemeManager.update(withColor(ThemeManager.config, target, null))
                editing = null
            }
        )
    }
}

@Composable
private fun SwitchSettingRow(title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(subtitle, color = NexoColors.TextSecondary, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = NexoColors.OnAccent,
                checkedTrackColor = NexoColors.Turquoise
            )
        )
    }
}

@Composable
private fun VideoQualityRow(mode: Int, title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { ChatPrefs.updateVideoQuality(mode) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = ChatPrefs.videoQuality == mode,
            onClick = { ChatPrefs.updateVideoQuality(mode) },
            colors = RadioButtonDefaults.colors(selectedColor = NexoColors.Turquoise, unselectedColor = NexoColors.TextSecondary)
        )
        Column(Modifier.weight(1f)) {
            Text(title, color = NexoColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = NexoColors.TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun LinkModeRow(mode: Int, title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { ChatPrefs.updateLinkMode(mode) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = ChatPrefs.linkMode == mode,
            onClick = { ChatPrefs.updateLinkMode(mode) },
            colors = RadioButtonDefaults.colors(selectedColor = NexoColors.Turquoise, unselectedColor = NexoColors.TextSecondary)
        )
        Column(Modifier.weight(1f)) {
            Text(title, color = NexoColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = NexoColors.TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun PreviewCard() {
    NexoCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Так выглядит чат", color = NexoColors.TextSecondary, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp))
                        .background(NexoColors.BubbleOther)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text("Привет! Смотри, что нашла 👋", color = NexoColors.TextPrimary, fontSize = 14.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp))
                        .background(NexoColors.BubbleMine)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    LinkifiedText(
                        text = "Класс! nexo.family/новости",
                        color = NexoColors.TextPrimary,
                        linkColor = NexoColors.Turquoise
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {},
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NexoColors.Turquoise, contentColor = NexoColors.OnAccent)
                ) { Text("Кнопка", fontWeight = FontWeight.Bold) }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(NexoColors.Purple)
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) { Text("Акцент 2", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun PresetChip(title: String, c: NexoThemeConfig, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(c.card)
            .border(
                BorderStroke(if (selected) 2.dp else 1.dp, if (selected) c.accent else c.text.copy(alpha = 0.18f)),
                RoundedCornerShape(16.dp)
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                this.selected = selected
                contentDescription = if (selected) "Тема $title, выбрана" else "Тема $title"
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.size(18.dp).clip(CircleShape).background(c.background).border(1.dp, c.text.copy(alpha = 0.25f), CircleShape))
            Box(Modifier.size(18.dp).clip(CircleShape).background(c.accent))
            Box(Modifier.size(18.dp).clip(CircleShape).background(c.accent2))
        }
        Spacer(Modifier.height(8.dp))
        Text(title, color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ColorRow(title: String, subtitle: String, color: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "$title. $subtitle"
                role = Role.Button
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, NexoColors.TextSecondary.copy(alpha = 0.5f), CircleShape)
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(subtitle, color = NexoColors.TextSecondary, fontSize = 12.sp)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = NexoColors.TextSecondary)
    }
}

private val QUICK_COLORS = listOf(
    0xFF2DD4BF, 0xFF38BDF8, 0xFF6366F1, 0xFF8B5CF6, 0xFFC084FC, 0xFFF472B6,
    0xFFF87171, 0xFFFB923C, 0xFFFACC15, 0xFF4ADE80, 0xFFFFFFFF, 0xFF0A101F
)

@Composable
private fun ColorPickerDialog(
    title: String,
    initial: Color,
    allowAuto: Boolean,
    onDismiss: () -> Unit,
    onPick: (Color) -> Unit,
    onAuto: () -> Unit
) {
    val initHsv = remember(initial) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) }
    }
    var hue by remember { mutableStateOf(initHsv[0]) }
    var sat by remember { mutableStateOf(initHsv[1]) }
    var value by remember { mutableStateOf(initHsv[2]) }

    fun current(): Color = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))
    fun hexOf(c: Color): String = "%06X".format(c.toArgb() and 0xFFFFFF)

    var hexText by remember { mutableStateOf(hexOf(initial)) }

    fun applyColor(c: Color) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(c.toArgb(), hsv)
        hue = hsv[0]
        sat = hsv[1]
        value = hsv[2]
        hexText = hexOf(c)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NexoColors.GraphiteCard,
        shape = RoundedCornerShape(22.dp),
        title = { Text(title, color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(current())
                        .border(1.dp, NexoColors.CardBorder, RoundedCornerShape(12.dp))
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    QUICK_COLORS.take(6).forEach { q ->
                        val quickColor = Color(q)
                        val isSelected = current().toArgb() == quickColor.toArgb()
                        Box(
                            Modifier
                                .weight(1f)
                                .height(28.dp)
                                .clip(CircleShape)
                                .background(quickColor)
                                .border(1.dp, NexoColors.CardBorder, CircleShape)
                                .clickable { applyColor(quickColor) }
                                .semantics {
                                    contentDescription = "Выбрать цвет ${hexOf(quickColor)}"
                                    role = Role.Button
                                    selected = isSelected
                                }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    QUICK_COLORS.drop(6).forEach { q ->
                        val quickColor = Color(q)
                        val isSelected = current().toArgb() == quickColor.toArgb()
                        Box(
                            Modifier
                                .weight(1f)
                                .height(28.dp)
                                .clip(CircleShape)
                                .background(quickColor)
                                .border(1.dp, NexoColors.CardBorder, CircleShape)
                                .clickable { applyColor(quickColor) }
                                .semantics {
                                    contentDescription = "Выбрать цвет ${hexOf(quickColor)}"
                                    role = Role.Button
                                    selected = isSelected
                                }
                        )
                    }
                }
                Text("Оттенок", color = NexoColors.TextSecondary, fontSize = 12.sp)
                Slider(
                    value = hue,
                    onValueChange = { hue = it; hexText = hexOf(current()) },
                    valueRange = 0f..360f,
                    colors = SliderDefaults.colors(thumbColor = NexoColors.Turquoise, activeTrackColor = NexoColors.Turquoise)
                )
                Text("Насыщенность", color = NexoColors.TextSecondary, fontSize = 12.sp)
                Slider(
                    value = sat,
                    onValueChange = { sat = it; hexText = hexOf(current()) },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = NexoColors.Turquoise, activeTrackColor = NexoColors.Turquoise)
                )
                Text("Яркость", color = NexoColors.TextSecondary, fontSize = 12.sp)
                Slider(
                    value = value,
                    onValueChange = { value = it; hexText = hexOf(current()) },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(thumbColor = NexoColors.Turquoise, activeTrackColor = NexoColors.Turquoise)
                )
                OutlinedTextField(
                    value = hexText,
                    onValueChange = { t ->
                        val clean = t.trimStart('#').uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                        hexText = clean
                        if (clean.length == 6) {
                            val v = clean.toLong(16)
                            val c = Color(0xFF000000L or v)
                            val hsv = FloatArray(3)
                            android.graphics.Color.colorToHSV(c.toArgb(), hsv)
                            hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    prefix = { Text("#", color = NexoColors.TextSecondary) },
                    label = { Text("Код цвета (HEX)") },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = NexoColors.TextPrimary,
                        unfocusedTextColor = NexoColors.TextPrimary,
                        focusedBorderColor = NexoColors.Turquoise,
                        unfocusedBorderColor = NexoColors.CardBorder,
                        focusedLabelColor = NexoColors.Turquoise,
                        unfocusedLabelColor = NexoColors.TextSecondary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onPick(current()) },
                colors = ButtonDefaults.buttonColors(containerColor = NexoColors.Turquoise, contentColor = NexoColors.OnAccent)
            ) { Text("Готово", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                if (allowAuto) {
                    TextButton(onClick = onAuto) { Text("Авто", color = NexoColors.Purple) }
                }
                TextButton(onClick = onDismiss) { Text("Отмена", color = NexoColors.TextSecondary) }
            }
        }
    )
}
