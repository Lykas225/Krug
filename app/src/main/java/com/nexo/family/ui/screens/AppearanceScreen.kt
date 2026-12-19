package com.nexo.family.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexo.family.ui.components.LinkifiedText
import com.nexo.family.ui.components.NexoCard
import com.nexo.family.ui.components.SectionLabel
import com.nexo.family.ui.theme.ChatPrefs
import com.nexo.family.ui.theme.NexoColors
import com.nexo.family.ui.theme.NexoThemeConfig
import com.nexo.family.ui.theme.ThemeManager
import com.nexo.family.ui.theme.ThemeMode
import com.nexo.family.ui.theme.ThemePalette
import com.nexo.family.ui.theme.ThemeStyle

private enum class AppearanceGroup(val title: String) {
    THEME("Тема"),
    SKIN("Мой скин"),
    CHATS("Чаты"),
    CALLS("Звонки")
}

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
    var selectedGroup by remember { mutableStateOf(AppearanceGroup.THEME) }
    var selectedPalette by remember { mutableStateOf(ThemeManager.activePalette) }
    val cfg = ThemeManager.paletteConfig(selectedPalette)
    var editing by remember { mutableStateOf<ColorTarget?>(null) }
    var editingTime by remember { mutableStateOf<ThemeTimeTarget?>(null) }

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
                    Column {
                        Text("Оформление", color = NexoColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("Настрой внешний вид «Круга»", color = NexoColors.TextSecondary, fontSize = 12.sp)
                    }
                }
                HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.55f))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (selectedGroup != AppearanceGroup.THEME) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(AppearanceGroup.values().toList(), key = { it.name }) { group ->
                            FilterChip(selected = selectedGroup == group, onClick = { selectedGroup = group }, label = { Text(group.title, fontSize = 12.sp) })
                        }
                    }
                }
            }
            if (selectedGroup == AppearanceGroup.THEME) {
            item { SectionLabel("Стиль оформления") }
            item {
                NexoCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Выберите стиль интерфейса", color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ThemeStylePreviewCard(
                                title = "Обычный",
                                subtitle = "Чёткие поверхности",
                                glass = false,
                                selected = ThemeManager.style == ThemeStyle.STANDARD,
                                modifier = Modifier.weight(1f),
                                onClick = { ThemeManager.updateStyle(ThemeStyle.STANDARD) }
                            )
                            ThemeStylePreviewCard(
                                title = "Матовый iOS",
                                subtitle = "Плоский и аккуратный",
                                glass = false,
                                selected = ThemeManager.style != ThemeStyle.STANDARD,
                                modifier = Modifier.weight(1f),
                                onClick = { ThemeManager.updateStyle(ThemeStyle.IOS_MATTE) }
                            )
                        }
                        
                        HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.5f))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Скругление карточек", color = NexoColors.TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text("${ThemeManager.cardCornerRadius} dp", color = NexoColors.Turquoise, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                        Slider(
                            value = ThemeManager.cardCornerRadius.toFloat(),
                            onValueChange = { ThemeManager.updateCardCornerRadius(it.toInt()) },
                            valueRange = 12f..28f,
                            steps = 7,
                            colors = SliderDefaults.colors(
                                thumbColor = NexoColors.Turquoise,
                                activeTrackColor = NexoColors.Turquoise
                            )
                        )
                        Text("Изменяет форму карточек и стандартных поверхностей по всему приложению.", color = NexoColors.TextSecondary, fontSize = 11.sp)
                    }
                }
            }
            item { SectionLabel("Режим освещения") }
            item {
                NexoCard {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeModeTile(
                                symbol = "◷",
                                title = "Автоматически",
                                subtitle = "По расписанию",
                                selected = ThemeManager.mode == ThemeMode.SCHEDULED,
                                modifier = Modifier.weight(1f),
                                onClick = { ThemeManager.updateMode(ThemeMode.SCHEDULED) }
                            )
                            ThemeModeTile(
                                symbol = "☀",
                                title = "Всегда дневная",
                                subtitle = "Светлая тема",
                                selected = ThemeManager.mode == ThemeMode.DAY_ONLY,
                                modifier = Modifier.weight(1f),
                                onClick = { ThemeManager.updateMode(ThemeMode.DAY_ONLY) }
                            )
                            ThemeModeTile(
                                symbol = "☾",
                                title = "Всегда ночная",
                                subtitle = "Тёмная тема",
                                selected = ThemeManager.mode == ThemeMode.NIGHT_ONLY,
                                modifier = Modifier.weight(1f),
                                onClick = { ThemeManager.updateMode(ThemeMode.NIGHT_ONLY) }
                            )
                        }
                        if (ThemeManager.mode == ThemeMode.SCHEDULED) {
                            HorizontalDivider(color = NexoColors.CardBorder.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Начало дня", color = NexoColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                    Text("Когда включать светлую палитру", color = NexoColors.TextSecondary, fontSize = 11.sp)
                                }
                                TimeChoiceButton(ThemeManager.dayStartMinute) {
                                    editingTime = ThemeTimeTarget.DAY_START
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Начало ночи", color = NexoColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                    Text("Когда включать тёмную палитру", color = NexoColors.TextSecondary, fontSize = 11.sp)
                                }
                                TimeChoiceButton(ThemeManager.nightStartMinute) {
                                    editingTime = ThemeTimeTarget.NIGHT_START
                                }
                            }
                            Text(
                                "Время берётся с телефона. Сейчас активно: " +
                                    if (ThemeManager.activePalette == ThemePalette.DAY) "день" else "ночь",
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                color = NexoColors.Turquoise,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            item { SectionLabel("Цветовая палитра") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ThemeManager.presets.chunked(6).forEach { rowPresets ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    rowPresets.forEach { preset ->
                        val swatch = preset.configFor(ThemeManager.activePalette).accent
                        val selected = ThemeManager.config.presetId == preset.id
                        Box(
                            Modifier.size(if (selected) 42.dp else 36.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .then(if (selected) Modifier.border(3.dp, Color.White, CircleShape) else Modifier)
                                .clickable { ThemeManager.updatePalette(ThemeManager.activePalette, preset.configFor(ThemeManager.activePalette)) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                    }
                    }
            }
            item {
                Button(
                    onClick = { selectedPalette = ThemeManager.activePalette; selectedGroup = AppearanceGroup.SKIN },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NexoColors.Turquoise, contentColor = NexoColors.OnAccent)
                ) { Text("Настроить свой скин", fontWeight = FontWeight.SemiBold) }
            }

            }
            if (selectedGroup == AppearanceGroup.SKIN) {
            item { SectionLabel("Мой скин") }
            item {
                NexoCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Выберите, какую палитру настраивать", color = NexoColors.TextSecondary, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ThemeStyleButton(
                                title = "День",
                                subtitle = "Светлая",
                                selected = selectedPalette == ThemePalette.DAY,
                                modifier = Modifier.weight(1f),
                                onClick = { selectedPalette = ThemePalette.DAY }
                            )
                            ThemeStyleButton(
                                title = "Ночь",
                                subtitle = "Тёмная",
                                selected = selectedPalette == ThemePalette.NIGHT,
                                modifier = Modifier.weight(1f),
                                onClick = { selectedPalette = ThemePalette.NIGHT }
                            )
                        }
                        Text(
                            "У дневной и ночной темы свои цвета. Настройки сохраняются отдельно.",
                            color = NexoColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
            item { SectionLabel("Цветовая основа") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ThemeManager.presets, key = { it.id }) { preset ->
                        val presetConfig = preset.configFor(selectedPalette)
                        PresetChip(
                            title = preset.title,
                            c = presetConfig,
                            selected = cfg.presetId == preset.id,
                            onClick = { ThemeManager.updatePalette(selectedPalette, presetConfig) }
                        )
                    }
                }
            }
            }
            if (selectedGroup == AppearanceGroup.CHATS) {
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

            }
            if (selectedGroup == AppearanceGroup.SKIN) {
            item { SectionLabel("Тонкая настройка цветов") }
            item { SectionLabel("Шрифты и текст") }
            item {
                NexoCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Гарнитура", color = NexoColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                        val fonts = listOf("system" to "Системный", "serif" to "С засечками", "mono" to "Моноширинный", "rounded" to "Рукописный")
                        fonts.chunked(2).forEach { line ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                line.forEach { (id, label) ->
                                    FilterChip(selected = ThemeManager.fontFamilyId == id, onClick = { ThemeManager.updateFontFamily(id) }, label = { Text(label, fontSize = 12.sp) }, modifier = Modifier.weight(1f))
                                }
                                if (line.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        Text("Размер текста · ${(ThemeManager.fontSizeScale * 100).toInt()}%", color = NexoColors.TextSecondary, fontSize = 12.sp)
                        Slider(value = ThemeManager.fontSizeScale, onValueChange = ThemeManager::updateFontSize, valueRange = 0.85f..1.25f)
                        Text("Толщина · ${ThemeManager.fontWeightValue}", color = NexoColors.TextSecondary, fontSize = 12.sp)
                        Slider(value = ThemeManager.fontWeightValue.toFloat(), onValueChange = { ThemeManager.updateFontWeight(it.toInt()) }, valueRange = 300f..800f, steps = 4)
                        Text("Высота строки · ${(ThemeManager.lineHeightScale * 100).toInt()}%", color = NexoColors.TextSecondary, fontSize = 12.sp)
                        Slider(value = ThemeManager.lineHeightScale, onValueChange = ThemeManager::updateLineHeight, valueRange = 0.9f..1.3f)
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(NexoColors.GraphiteElevated).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Предпросмотр текста", color = NexoColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight(ThemeManager.fontWeightValue))
                            Text("Так будут выглядеть сообщения и подписи в приложении.", color = NexoColors.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp * ThemeManager.lineHeightScale)
                        }
                        TextButton(onClick = { ThemeManager.updateFontFamily("system"); ThemeManager.updateFontSize(1f); ThemeManager.updateFontWeight(500); ThemeManager.updateLineHeight(1f) }) { Text("Сбросить настройки текста") }
                    }
                }
            }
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
                    onClick = { ThemeManager.resetPalette(selectedPalette) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (selectedPalette == ThemePalette.DAY) "Сбросить дневную палитру" else "Сбросить ночную палитру", color = NexoColors.TextPrimary)
                }
            }

            }
            if (selectedGroup == AppearanceGroup.CALLS) {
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

            }
            if (selectedGroup == AppearanceGroup.CHATS) {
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
    }

    val timeTarget = editingTime
    if (timeTarget != null) {
        val initialMinute = if (timeTarget == ThemeTimeTarget.DAY_START) ThemeManager.dayStartMinute else ThemeManager.nightStartMinute
        val otherMinute = if (timeTarget == ThemeTimeTarget.DAY_START) ThemeManager.nightStartMinute else ThemeManager.dayStartMinute
        ThemeTimeDialog(
            title = if (timeTarget == ThemeTimeTarget.DAY_START) "Начало дня" else "Начало ночи",
            initialMinute = initialMinute,
            otherMinute = otherMinute,
            onDismiss = { editingTime = null },
            onSave = { minute ->
                if (timeTarget == ThemeTimeTarget.DAY_START) ThemeManager.updateDayStartMinute(minute)
                else ThemeManager.updateNightStartMinute(minute)
                editingTime = null
            }
        )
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
                ThemeManager.updatePalette(selectedPalette, withColor(cfg, target, c))
                editing = null
            },
            onAuto = {
                ThemeManager.updatePalette(selectedPalette, withColor(cfg, target, null))
                editing = null
            }
        )
    }
}

private enum class ThemeTimeTarget { DAY_START, NIGHT_START }

private fun formatThemeTime(minute: Int): String =
    "%02d:%02d".format(minute / 60, minute % 60)

private fun parseThemeTime(value: String): Int? {
    if (!value.matches(Regex("^(?:[01]\\d|2[0-3]):[0-5]\\d$"))) return null
    val parts = value.split(":")
    return parts[0].toInt() * 60 + parts[1].toInt()
}

@Composable
private fun ThemeModeTile(
    symbol: String,
    title: String,
    subtitle: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) NexoColors.TurquoiseDim else NexoColors.GraphiteElevated)
            .border(1.dp, if (selected) NexoColors.Turquoise else NexoColors.CardBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(symbol, color = if (selected) NexoColors.Turquoise else NexoColors.TextSecondary, fontSize = 22.sp)
        Spacer(Modifier.height(5.dp))
        Text(title, color = if (selected) NexoColors.Turquoise else NexoColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = NexoColors.TextSecondary, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun ThemeStylePreviewCard(
    title: String,
    subtitle: String,
    glass: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) NexoColors.TurquoiseDim else NexoColors.GraphiteElevated)
            .border(1.dp, if (selected) NexoColors.Turquoise else NexoColors.CardBorder, shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    if (glass) Brush.linearGradient(
                        listOf(NexoColors.GraphiteCard, NexoColors.TurquoiseDim, NexoColors.GraphiteElevated)
                    ) else Brush.linearGradient(
                        listOf(NexoColors.GraphiteCard, NexoColors.GraphiteCard)
                    )
                )
                .padding(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier.fillMaxWidth(0.58f).height(15.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(NexoColors.Turquoise.copy(alpha = if (glass) 0.28f else 0.95f))
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Box(
                        Modifier.fillMaxWidth(0.68f).height(19.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(NexoColors.Purple.copy(alpha = if (glass) 0.30f else 0.90f))
                    )
                }
            }
        }
        Text(title, color = if (selected) NexoColors.Turquoise else NexoColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = NexoColors.TextSecondary, fontSize = 10.sp, maxLines = 1)
        if (selected) {
            Text("✓ Выбрано", color = NexoColors.Turquoise, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ThemeModeRow(
    mode: ThemeMode,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = NexoColors.Turquoise, unselectedColor = NexoColors.TextSecondary)
        )
        Column(Modifier.weight(1f)) {
            Text(title, color = NexoColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = NexoColors.TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ThemeStyleButton(
    title: String,
    subtitle: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) NexoColors.TurquoiseDim else NexoColors.GraphiteElevated)
            .border(
                1.dp,
                if (selected) NexoColors.Turquoise else NexoColors.CardBorder,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Text(title, color = if (selected) NexoColors.Turquoise else NexoColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = NexoColors.TextSecondary, fontSize = 10.sp)
    }
}

@Composable
private fun TimeChoiceButton(minute: Int, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        color = NexoColors.TurquoiseDim,
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            formatThemeTime(minute),
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
            color = NexoColors.Turquoise,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun ThemeTimeDialog(
    title: String,
    initialMinute: Int,
    otherMinute: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var value by remember(title, initialMinute) { mutableStateOf(formatThemeTime(initialMinute)) }
    val parsed = parseThemeTime(value)
    val duplicate = parsed == otherMinute
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NexoColors.GraphiteCard,
        title = { Text(title, color = NexoColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Введите время в формате 24 часа.", color = NexoColors.TextSecondary, fontSize = 12.sp)
                OutlinedTextField(
                    value = value,
                    onValueChange = { raw -> value = raw.filter { it.isDigit() || it == ':' }.take(5) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    label = { Text("Часы:минуты") },
                    placeholder = { Text("07:00") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = NexoColors.TextPrimary,
                        unfocusedTextColor = NexoColors.TextPrimary,
                        focusedBorderColor = NexoColors.Turquoise,
                        unfocusedBorderColor = NexoColors.CardBorder
                    )
                )
                if (parsed == null) {
                    Text("Укажите время от 00:00 до 23:59.", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                } else if (duplicate) {
                    Text("Начало дня и ночи должны отличаться.", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { parsed?.takeIf { !duplicate }?.let(onSave) },
                enabled = parsed != null && !duplicate,
                colors = ButtonDefaults.buttonColors(containerColor = NexoColors.Turquoise, contentColor = NexoColors.OnAccent)
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена", color = NexoColors.TextSecondary) }
        }
    )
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

private fun previewBlend(start: Color, end: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * t,
        green = start.green + (end.green - start.green) * t,
        blue = start.blue + (end.blue - start.blue) * t,
        alpha = start.alpha + (end.alpha - start.alpha) * t
    )
}

@Composable
private fun MessagePreviewCard(config: NexoThemeConfig, glass: Boolean, transparency: Int) {
    val isLight = config.background.luminance() > 0.5f
    val bubbleMine = config.bubbleMine
        ?: previewBlend(config.card, config.accent, if (isLight) 0.16f else 0.34f)
    val bubbleOther = config.bubbleOther ?: config.card
    val surfaceAlpha = if (glass) 1f - transparency.coerceIn(8, 40) / 100f else 1f
    val mutedText = previewBlend(config.text, config.background, 0.42f)
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(config.background)
            .border(1.dp, previewBlend(config.card, config.text, if (glass) 0.22f else 0.12f), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Предпросмотр чата", color = config.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Изменения палитры видны сразу", color = mutedText, fontSize = 11.sp)
            }
            Box(
                Modifier.size(9.dp).clip(CircleShape).background(config.accent)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(previewBlend(config.background, config.card, 0.12f))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Column(
                    Modifier
                        .widthIn(max = 270.dp)
                        .clip(RoundedCornerShape(topStart = 17.dp, topEnd = 17.dp, bottomStart = 5.dp, bottomEnd = 17.dp))
                        .background(bubbleOther.copy(alpha = surfaceAlpha))
                        .padding(horizontal = 13.dp, vertical = 9.dp)
                ) {
                    Text("Алина", color = config.accent2, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    Text("Привет! Как тебе новое оформление? 👋", color = config.text, fontSize = 13.sp)
                    Text("14:32", color = mutedText, fontSize = 9.sp, modifier = Modifier.align(Alignment.End))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Column(
                    Modifier
                        .widthIn(max = 270.dp)
                        .clip(RoundedCornerShape(topStart = 17.dp, topEnd = 17.dp, bottomStart = 17.dp, bottomEnd = 5.dp))
                        .background(bubbleMine.copy(alpha = surfaceAlpha))
                        .padding(horizontal = 13.dp, vertical = 9.dp)
                ) {
                    Text("Да, теперь можно подобрать всё под себя!", color = config.text, fontSize = 13.sp)
                    Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("14:33", color = mutedText, fontSize = 9.sp)
                        Text("✓✓", color = config.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                    .background(config.card.copy(alpha = surfaceAlpha))
                    .border(1.dp, mutedText.copy(alpha = 0.25f), RoundedCornerShape(13.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) { Text("Сообщение…", color = mutedText, fontSize = 12.sp) }
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(config.accent),
                contentAlignment = Alignment.Center
            ) { Text("➤", color = if (config.accent.luminance() > 0.45f) Color(0xFF0A101F) else Color.White, fontSize = 15.sp) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Акценты", color = mutedText, fontSize = 10.sp)
            Box(Modifier.size(9.dp).clip(CircleShape).background(config.accent))
            Box(Modifier.size(9.dp).clip(CircleShape).background(config.accent2))
            Spacer(Modifier.weight(1f))
            Text(if (glass) "Стекло · $transparency%" else "Обычный стиль", color = mutedText, fontSize = 10.sp)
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
                Text("Палитра — проведите пальцем для выбора", color = NexoColors.TextSecondary, fontSize = 12.sp)
                Canvas(
                    Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(12.dp))
                        .pointerInput(hue) {
                            fun select(x: Float, y: Float) {
                                sat = (x / size.width).coerceIn(0f, 1f)
                                value = (1f - y / size.height).coerceIn(0f, 1f)
                                hexText = hexOf(current())
                            }
                            detectTapGestures { select(it.x, it.y) }
                        }
                        .pointerInput(hue) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                sat = (change.position.x / size.width).coerceIn(0f, 1f)
                                value = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                                hexText = hexOf(current())
                            }
                        }
                ) {
                    val pureHue = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                    drawRect(Brush.horizontalGradient(listOf(Color.White, pureHue)))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    val x = sat * size.width
                    val y = (1f - value) * size.height
                    drawCircle(Color.White, radius = 9.dp.toPx(), center = androidx.compose.ui.geometry.Offset(x, y), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
                    drawCircle(Color.Black, radius = 11.dp.toPx(), center = androidx.compose.ui.geometry.Offset(x, y), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
                }
                Text("Быстрые оттенки", color = NexoColors.TextSecondary, fontSize = 12.sp)
                val expandedColors = listOf(
                    0xFFE53935, 0xFFD81B60, 0xFF8E24AA, 0xFF5E35B1, 0xFF3949AB, 0xFF1E88E5,
                    0xFF039BE5, 0xFF00ACC1, 0xFF00897B, 0xFF43A047, 0xFF7CB342, 0xFFC0CA33,
                    0xFFFDD835, 0xFFFFB300, 0xFFFB8C00, 0xFFF4511E, 0xFF795548, 0xFF757575,
                    0xFF546E7A, 0xFF263238, 0xFFFF8A80, 0xFFFF80AB, 0xFFB388FF, 0xFF8C9EFF,
                    0xFF82B1FF, 0xFF80D8FF, 0xFF84FFFF, 0xFFA7FFEB, 0xFFB9F6CA, 0xFFCCFF90
                )
                expandedColors.chunked(10).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { raw ->
                            val swatch = Color(raw)
                            Box(Modifier.weight(1f).height(25.dp).clip(CircleShape).background(swatch).border(1.dp, NexoColors.CardBorder, CircleShape).clickable { applyColor(swatch) })
                        }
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
