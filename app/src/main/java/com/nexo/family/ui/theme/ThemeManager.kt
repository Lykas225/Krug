package com.nexo.family.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import java.time.LocalTime

enum class ThemeMode { SCHEDULED, DAY_ONLY, NIGHT_ONLY }
enum class ThemeStyle { STANDARD, IOS_MATTE }
enum class ThemePalette { DAY, NIGHT }

/** Цветовая основа одного времени суток. Дневная и ночная палитры хранятся отдельно. */
data class NexoThemeConfig(
    val presetId: String,
    val accent: Color,
    val accent2: Color,
    val background: Color,
    val card: Color,
    val text: Color,
    val bubbleMine: Color? = null,
    val bubbleOther: Color? = null,
    val glass: Boolean = true
)

data class NexoPreset(
    val id: String,
    val title: String,
    val dayConfig: NexoThemeConfig,
    val nightConfig: NexoThemeConfig
) {
    fun configFor(palette: ThemePalette): NexoThemeConfig =
        if (palette == ThemePalette.DAY) dayConfig else nightConfig
}

object ThemeManager {
    private const val PREFS = "nexo_theme_v1"
    private var prefs: SharedPreferences? = null

    private fun palette(
        id: String,
        accent: Long,
        accent2: Long,
        dayBackground: Long,
        dayCard: Long,
        dayText: Long,
        nightBackground: Long,
        nightCard: Long,
        nightText: Long
    ) = NexoPreset(
        id = id,
        title = when (id) {
            "nexo" -> "Синий"
            "ocean" -> "Океан"
            "indigo" -> "Индиго"
            "violet" -> "Фиолетовый"
            "emerald" -> "Изумруд"
            "coral" -> "Коралловый"
            "ios-blue" -> "Лазурный"
            "ios-indigo" -> "Индиго iOS"
            "ios-purple" -> "Пурпурный"
            "ios-pink" -> "Розовый"
            "ios-red" -> "Красный"
            "ios-orange" -> "Оранжевый"
            "ios-yellow" -> "Жёлтый"
            "ios-green" -> "Зелёный"
            "ios-mint" -> "Мятный"
            "ios-teal" -> "Бирюзовый"
            "ios-brown" -> "Коричневый"
            "ios-graphite" -> "Графит"
            else -> "Индиго"
        },
        dayConfig = NexoThemeConfig(
            id, Color(accent), Color(accent2), Color(dayBackground), Color(dayCard), Color(dayText),
            glass = true
        ),
        nightConfig = NexoThemeConfig(
            id, Color(accent), Color(accent2), Color(nightBackground), Color(nightCard), Color(nightText),
            glass = true
        )
    )

    /** Три лаконичные цветовые основы. Для каждой есть готовые день и ночь. */
    val presets: List<NexoPreset> = listOf(
        palette(
            "nexo", 0xFF1769D2, 0xFF45A5E8,
            0xFFF1F6FC, 0xFFFFFFFF, 0xFF10243B,
            0xFF070B16, 0xFF121A2B, 0xFFF4F7FF
        ),
        palette(
            "ocean", 0xFF168BC4, 0xFF53C2E8,
            0xFFEDF8FD, 0xFFFFFFFF, 0xFF12364A,
            0xFF061A2B, 0xFF102B45, 0xFFF1F8FF
        ),
        palette(
            "indigo", 0xFF6554C0, 0xFF9B8BF2,
            0xFFF4F2FC, 0xFFFFFFFF, 0xFF292344,
            0xFF100D20, 0xFF29213F, 0xFFF7F4FF
        ),
        palette(
            "violet", 0xFF8A4DE8, 0xFFB18AF4,
            0xFFF7F2FF, 0xFFFFFFFF, 0xFF302044,
            0xFF171020, 0xFF2A1D3A, 0xFFF8F2FF
        ),
        palette(
            "emerald", 0xFF18A879, 0xFF55C9A0,
            0xFFF0FAF5, 0xFFFFFFFF, 0xFF173B2F,
            0xFF081B16, 0xFF142D25, 0xFFF0FFF8
        ),
        palette(
            "coral", 0xFFEA6A75, 0xFFFFA18B,
            0xFFFFF4F2, 0xFFFFFFFF, 0xFF47252B,
            0xFF211216, 0xFF382027, 0xFFFFF4F5
        ),
        palette(
            "ios-blue", 0xFF0A84FF, 0xFF64D2FF,
            0xFFF2F2F7, 0xFFFFFFFF, 0xFF1C1C1E,
            0xFF000000, 0xFF1C1C1E, 0xFFFFFFFF
        ),
        palette(
            "ios-indigo", 0xFF5E5CE6, 0xFF9B9AF2,
            0xFFF2F2F7, 0xFFFFFFFF, 0xFF1C1C1E,
            0xFF000000, 0xFF1C1C1E, 0xFFFFFFFF
        ),
        palette(
            "ios-purple", 0xFFBF5AF2, 0xFFDA8FFF,
            0xFFF2F2F7, 0xFFFFFFFF, 0xFF1C1C1E,
            0xFF000000, 0xFF1C1C1E, 0xFFFFFFFF
        ),
        palette(
            "ios-pink", 0xFFFF375F, 0xFFFF8FA3,
            0xFFF2F2F7, 0xFFFFFFFF, 0xFF1C1C1E,
            0xFF000000, 0xFF1C1C1E, 0xFFFFFFFF
        ),
        palette(
            "ios-red", 0xFFFF453A, 0xFFFF8A80,
            0xFFF2F2F7, 0xFFFFFFFF, 0xFF1C1C1E,
            0xFF000000, 0xFF1C1C1E, 0xFFFFFFFF
        ),
        palette(
            "ios-orange", 0xFFFF9F0A, 0xFFFFC15E,
            0xFFF2F2F7, 0xFFFFFFFF, 0xFF1C1C1E,
            0xFF000000, 0xFF1C1C1E, 0xFFFFFFFF
        ),
        palette(
            "ios-yellow", 0xFFFFD60A, 0xFFFFE580,
            0xFFF2F2F7, 0xFFFFFFFF, 0xFF1C1C1E,
            0xFF000000, 0xFF1C1C1E, 0xFFFFFFFF
        ),
        palette(
            "ios-green", 0xFF30D158, 0xFF8BE5A3,
            0xFFF2F2F7, 0xFFFFFFFF, 0xFF1C1C1E,
            0xFF000000, 0xFF1C1C1E, 0xFFFFFFFF
        ),
        palette(
            "ios-mint", 0xFF00C7BE, 0xFF7FE6E0,
            0xFFF2F2F7, 0xFFFFFFFF, 0xFF1C1C1E,
            0xFF000000, 0xFF1C1C1E, 0xFFFFFFFF
        ),
        palette(
            "ios-teal", 0xFF40C8E0, 0xFF8BE3F0,
            0xFFF2F2F7, 0xFFFFFFFF, 0xFF1C1C1E,
            0xFF000000, 0xFF1C1C1E, 0xFFFFFFFF
        ),
        palette(
            "ios-brown", 0xFFA2845E, 0xFFC9B08A,
            0xFFF2F2F7, 0xFFFFFFFF, 0xFF1C1C1E,
            0xFF000000, 0xFF1C1C1E, 0xFFFFFFFF
        ),
        palette(
            "ios-graphite", 0xFF8E8E93, 0xFFC7C7CC,
            0xFFF2F2F7, 0xFFFFFFFF, 0xFF1C1C1E,
            0xFF000000, 0xFF1C1C1E, 0xFFFFFFFF
        )
    )

    val defaultDay: NexoThemeConfig get() = presets.first().dayConfig
    val defaultNight: NexoThemeConfig get() = presets.first().nightConfig

    var dayConfig by mutableStateOf(defaultDay)
        private set
    var nightConfig by mutableStateOf(defaultNight)
        private set
    var config by mutableStateOf(defaultNight)
        private set

    var mode by mutableStateOf(ThemeMode.SCHEDULED)
        private set
    var style by mutableStateOf(ThemeStyle.IOS_MATTE)
        private set
    var glassTransparency by mutableStateOf(18)
        private set
    var cardCornerRadius by mutableStateOf(20)
        private set
    var dayStartMinute by mutableStateOf(7 * 60)
        private set
    var nightStartMinute by mutableStateOf(19 * 60)
        private set
    var activePalette by mutableStateOf(ThemePalette.NIGHT)
        private set

    var fontFamilyId by mutableStateOf("system")
        private set
    var fontSizeScale by mutableStateOf(1f)
        private set
    var fontWeightValue by mutableStateOf(500)
        private set
    var lineHeightScale by mutableStateOf(1f)
        private set

    fun updateFontFamily(id: String) {
        fontFamilyId = id
        prefs?.edit()?.putString("font_family", id)?.apply()
    }
    fun updateFontSize(value: Float) {
        fontSizeScale = value.coerceIn(0.85f, 1.25f)
        prefs?.edit()?.putFloat("font_size_scale", fontSizeScale)?.apply()
    }
    fun updateFontWeight(value: Int) {
        fontWeightValue = value.coerceIn(300, 800)
        prefs?.edit()?.putInt("font_weight", fontWeightValue)?.apply()
    }
    fun updateLineHeight(value: Float) {
        lineHeightScale = value.coerceIn(0.9f, 1.3f)
        prefs?.edit()?.putFloat("line_height_scale", lineHeightScale)?.apply()
    }

    fun paletteConfig(target: ThemePalette): NexoThemeConfig =
        if (target == ThemePalette.DAY) dayConfig else nightConfig

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        ChatPrefs.init(context)

        mode = p.getString("appearance_mode", ThemeMode.SCHEDULED.name)
            ?.let { saved -> ThemeMode.values().firstOrNull { it.name == saved } }
            ?: ThemeMode.SCHEDULED
        style = p.getString("appearance_style", null)
            ?.let { saved -> if (saved == "GLASS") ThemeStyle.IOS_MATTE else ThemeStyle.values().firstOrNull { it.name == saved } }
            ?: ThemeStyle.IOS_MATTE
        glassTransparency = p.getInt("glass_transparency", 18).coerceIn(8, 40)
        fontFamilyId = p.getString("font_family", "system") ?: "system"
        fontSizeScale = p.getFloat("font_size_scale", 1f).coerceIn(0.85f, 1.25f)
        fontWeightValue = p.getInt("font_weight", 500).coerceIn(300, 800)
        lineHeightScale = p.getFloat("line_height_scale", 1f).coerceIn(0.9f, 1.3f)
        cardCornerRadius = p.getInt("card_corner_radius", 20).coerceIn(12, 28)
        dayStartMinute = p.getInt("day_start_minute", 7 * 60).coerceIn(0, 1439)
        nightStartMinute = p.getInt("night_start_minute", 19 * 60).coerceIn(0, 1439)
        if (dayStartMinute == nightStartMinute) nightStartMinute = (dayStartMinute + 60) % 1440

        val savedDay = readPalette(p, "day")
        val savedNight = readPalette(p, "night")
        if (savedDay != null && savedNight != null) {
            dayConfig = savedDay
            nightConfig = savedNight
        } else {
            migrateLegacyPalette(p)
            savePalette(ThemePalette.DAY, dayConfig)
            savePalette(ThemePalette.NIGHT, nightConfig)
        }
        refreshByTime()
    }

    private fun readPalette(p: SharedPreferences, prefix: String): NexoThemeConfig? {
        val key = "${prefix}_accent"
        if (!p.contains(key)) return null
        fun color(name: String, fallback: Color): Color =
            if (p.contains("${prefix}_${name}")) Color(p.getInt("${prefix}_${name}", fallback.toArgb())) else fallback
        fun optionalColor(name: String): Color? =
            if (p.contains("${prefix}_${name}")) Color(p.getInt("${prefix}_${name}", 0)) else null
        val fallback = if (prefix == "day") defaultDay else defaultNight
        return NexoThemeConfig(
            presetId = p.getString("${prefix}_preset", "custom") ?: "custom",
            accent = color("accent", fallback.accent),
            accent2 = color("accent2", fallback.accent2),
            background = color("background", fallback.background),
            card = color("card", fallback.card),
            text = color("text", fallback.text),
            bubbleMine = optionalColor("bubble_mine"),
            bubbleOther = optionalColor("bubble_other"),
            glass = false
        )
    }

    /** Переносит прежнюю единственную тему в соответствующий профиль день/ночь. */
    private fun migrateLegacyPalette(p: SharedPreferences) {
        val oldPreset = p.getString("preset", "") ?: ""
        val oldConfig = if (p.contains("accent")) {
            fun color(key: String, fallback: Color) =
                if (p.contains(key)) Color(p.getInt(key, fallback.toArgb())) else fallback
            NexoThemeConfig(
                presetId = if (oldPreset in presets.map { it.id }) oldPreset else "custom",
                accent = color("accent", defaultNight.accent),
                accent2 = color("accent2", defaultNight.accent2),
                background = color("background", defaultNight.background),
                card = color("card", defaultNight.card),
                text = color("text", defaultNight.text),
                bubbleMine = if (p.contains("bubbleMine")) Color(p.getInt("bubbleMine", 0)) else null,
                bubbleOther = if (p.contains("bubbleOther")) Color(p.getInt("bubbleOther", 0)) else null
            )
        } else {
            presets.firstOrNull { it.id == oldPreset }?.nightConfig ?: defaultNight
        }

        if (oldConfig.background.luminance() > 0.5f) {
            dayConfig = oldConfig
            nightConfig = defaultNight
        } else {
            dayConfig = defaultDay
            nightConfig = oldConfig
        }
    }

    private fun savePalette(target: ThemePalette, value: NexoThemeConfig) {
        val prefix = if (target == ThemePalette.DAY) "day" else "night"
        val editor = prefs?.edit() ?: return
        editor.putString("${prefix}_preset", value.presetId)
            .putInt("${prefix}_accent", value.accent.toArgb())
            .putInt("${prefix}_accent2", value.accent2.toArgb())
            .putInt("${prefix}_background", value.background.toArgb())
            .putInt("${prefix}_card", value.card.toArgb())
            .putInt("${prefix}_text", value.text.toArgb())
        if (value.bubbleMine != null) editor.putInt("${prefix}_bubble_mine", value.bubbleMine.toArgb())
        else editor.remove("${prefix}_bubble_mine")
        if (value.bubbleOther != null) editor.putInt("${prefix}_bubble_other", value.bubbleOther.toArgb())
        else editor.remove("${prefix}_bubble_other")
        editor.apply()
    }

    private fun persistAppearance() {
        prefs?.edit()
            ?.putString("appearance_mode", mode.name)
            ?.putString("appearance_style", style.name)
            ?.putInt("glass_transparency", glassTransparency)
            ?.putInt("card_corner_radius", cardCornerRadius)
            ?.putInt("day_start_minute", dayStartMinute)
            ?.putInt("night_start_minute", nightStartMinute)
            ?.putBoolean("glass", false)
            ?.apply()
    }

    fun updateMode(value: ThemeMode) {
        mode = value
        persistAppearance()
        refreshByTime()
    }

    fun updateStyle(value: ThemeStyle) {
        style = value
        persistAppearance()
        refreshByTime()
    }

    fun updateGlassTransparency(value: Int) {
        glassTransparency = value.coerceIn(8, 40)
        persistAppearance()
        refreshByTime()
    }

    fun updateCardCornerRadius(value: Int) {
        cardCornerRadius = value.coerceIn(12, 28)
        persistAppearance()
    }

    fun updateDayStartMinute(value: Int) {
        val safe = value.coerceIn(0, 1439)
        if (safe == nightStartMinute) return
        dayStartMinute = safe
        persistAppearance()
        refreshByTime()
    }

    fun updateNightStartMinute(value: Int) {
        val safe = value.coerceIn(0, 1439)
        if (safe == dayStartMinute) return
        nightStartMinute = safe
        persistAppearance()
        refreshByTime()
    }

    fun refreshByTime(now: LocalTime = LocalTime.now()) {
        val minute = now.hour * 60 + now.minute
        val isDay = when (mode) {
            ThemeMode.DAY_ONLY -> true
            ThemeMode.NIGHT_ONLY -> false
            ThemeMode.SCHEDULED -> isDaytimeBySchedule(minute, dayStartMinute, nightStartMinute)
        }
        val target = if (isDay) ThemePalette.DAY else ThemePalette.NIGHT
        activePalette = target
        val selected = if (target == ThemePalette.DAY) dayConfig else nightConfig
        applyConfig(selected)
    }

    fun updatePalette(target: ThemePalette, newConfig: NexoThemeConfig) {
        val normalized = newConfig.copy(glass = false)
        if (target == ThemePalette.DAY) dayConfig = normalized else nightConfig = normalized
        savePalette(target, normalized)
        if (activePalette == target) applyConfig(normalized)
    }

    /** Совместимость с существующими вызовами: меняет активную палитру. */
    fun update(newConfig: NexoThemeConfig) = updatePalette(activePalette, newConfig)

    fun resetPalette(target: ThemePalette) {
        updatePalette(target, if (target == ThemePalette.DAY) defaultDay else defaultNight)
    }

    fun reset() = resetPalette(activePalette)

    private fun applyConfig(value: NexoThemeConfig) {
        val glass = false
        val alpha = if (glass) 1f - glassTransparency / 100f else 1f
        val c = value.copy(glass = glass)
        config = c

        val bg = c.background
        val text = c.text
        NexoColors.DeepNavy = bg
        NexoColors.SurfaceBar = lerp(bg, text, 0.035f).copy(alpha = alpha)
        NexoColors.GraphiteCard = c.card.copy(alpha = alpha)
        NexoColors.GraphiteElevated = lerp(c.card, text, 0.065f).copy(alpha = (alpha + 0.08f).coerceAtMost(1f))
        NexoColors.CardBorder = lerp(c.card, text, if (glass) 0.22f else 0.12f)
        NexoColors.Turquoise = c.accent
        NexoColors.TurquoiseDim = lerp(bg, c.accent, 0.20f)
        NexoColors.Purple = c.accent2
        NexoColors.PurpleDim = lerp(bg, c.accent2, 0.18f)
        NexoColors.TextPrimary = text
        NexoColors.TextSecondary = lerp(text, bg, 0.42f)
        NexoColors.OnAccent = if (c.accent.luminance() > 0.45f) Color(0xFF0A101F) else Color.White
        val isLight = bg.luminance() > 0.5f
        NexoColors.BubbleMine = c.bubbleMine ?: lerp(c.card, c.accent, if (isLight) 0.16f else 0.34f)
        NexoColors.BubbleOther = c.bubbleOther ?: c.card
        NexoColors.IsLight = isLight
        NexoColors.GlassMode = glass
    }
}

/** Настройки чатов: ссылки, предпросмотр, GIF. */
object ChatPrefs {
    private const val PREFS = "nexo_chat_prefs_v1"
    private var prefs: SharedPreferences? = null
    var linkMode by mutableStateOf(0)
        private set
    var linkPreviews by mutableStateOf(true)
        private set
    var giphyKey by mutableStateOf("")
        private set
    var customCallUi by mutableStateOf(true)
        private set
    var callUiCrashed by mutableStateOf(false)
        private set
    var pinnedChats by mutableStateOf(setOf<String>())
        private set
    var archivedChats by mutableStateOf(setOf<String>())
        private set
    var wallpapers by mutableStateOf(mapOf<String, String>())
        private set
    var bubbleColors by mutableStateOf(mapOf<String, String>())
        private set
    var folders by mutableStateOf(listOf<ChatFolder>())
        private set
    var mutedChats by mutableStateOf(setOf<String>())
    var recentEmojis by mutableStateOf<List<String>>(emptyList())
        private set
    var mirrorSelf by mutableStateOf(false)
        private set
    var ringtoneAlways by mutableStateOf(true)
        private set
    var videoQuality by mutableStateOf(0)
        private set

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        linkMode = p.getInt("linkMode", 0)
        linkPreviews = p.getBoolean("linkPreviews", true)
        giphyKey = p.getString("giphyKey", "") ?: ""
        videoQuality = p.getInt("videoQuality", 0)
        pinnedChats = p.getStringSet("pinnedChats", emptySet())?.toSet() ?: emptySet()
        archivedChats = p.getStringSet("archivedChats", emptySet())?.toSet() ?: emptySet()
        wallpapers = try {
            val o = org.json.JSONObject(p.getString("wallpapers", "{}") ?: "{}")
            o.keys().asSequence().associateWith { o.optString(it) }
        } catch (_: Exception) { emptyMap() }
        bubbleColors = try {
            val o = org.json.JSONObject(p.getString("bubbleColors", "{}") ?: "{}")
            o.keys().asSequence().associateWith { o.optString(it) }
        } catch (_: Exception) { emptyMap() }
        saveFolders(loadFolders(p.getString("folders", "") ?: ""))
        mutedChats = p.getStringSet("mutedChats", emptySet())?.toSet() ?: emptySet()
        recentEmojis = try {
            val recent = org.json.JSONArray(p.getString("recentEmojis", "[]") ?: "[]")
            (0 until recent.length())
                .mapNotNull { recent.optString(it).takeIf(String::isNotBlank) }
                .distinct()
                .take(24)
        } catch (_: Exception) {
            emptyList()
        }
        mirrorSelf = p.getBoolean("mirrorSelf", false)
        ringtoneAlways = p.getBoolean("ringtoneAlways", true)
        customCallUi = p.getBoolean("customCallUi", true)
        callUiCrashed = p.getBoolean("callUiCrashed", false)
        if (p.getBoolean("callLaunching", false)) {
            customCallUi = false
            callUiCrashed = true
            p.edit().putBoolean("customCallUi", false).putBoolean("callUiCrashed", true).putBoolean("callLaunching", false).commit()
        }
    }

    private fun loadFolders(raw: String): List<ChatFolder> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            normalizeChatFolders((0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val ids = o.optJSONArray("chats")
                ChatFolder(o.optString("id"), o.optString("name"),
                    (0 until (ids?.length() ?: 0)).map { ids!!.getString(it) }.toSet())
            })
        } catch (_: Exception) { emptyList() }
    }

    private fun saveFolders(list: List<ChatFolder>) {
        val normalized = normalizeChatFolders(list)
        folders = normalized
        val arr = org.json.JSONArray()
        normalized.forEach { f ->
            arr.put(org.json.JSONObject().put("id", f.id).put("name", f.name).put("chats", org.json.JSONArray(f.chatIds.toList())))
        }
        prefs?.edit()?.putString("folders", arr.toString())?.apply()
    }

    fun saveFolder(folder: ChatFolder): Boolean {
        if (!isChatFolderNameAvailable(folder.name, folders, folder.id)) return false
        val exists = folders.any { it.id == folder.id }
        saveFolders(if (exists) folders.map { if (it.id == folder.id) folder else it } else folders + folder)
        return folders.any { it.id == folder.id }
    }
    fun deleteFolder(id: String) = saveFolders(folders.filter { it.id != id })
    fun updateChatPinned(chatId: String, pinned: Boolean) {
        pinnedChats = if (pinned) pinnedChats + chatId else pinnedChats - chatId
        prefs?.edit()?.putStringSet("pinnedChats", pinnedChats.toSet())?.apply()
    }
    fun updateChatArchived(chatId: String, archived: Boolean) {
        archivedChats = if (archived) archivedChats + chatId else archivedChats - chatId
        prefs?.edit()?.putStringSet("archivedChats", archivedChats.toSet())?.apply()
    }
    fun updateWallpaper(chatId: String, spec: String?) {
        wallpapers = if (spec == null) wallpapers - chatId else wallpapers + (chatId to spec)
        val o = org.json.JSONObject()
        wallpapers.forEach { (k, v) -> o.put(k, v) }
        prefs?.edit()?.putString("wallpapers", o.toString())?.apply()
    }
    fun updateChatBubbleColor(chatId: String, colorHex: String?) {
        bubbleColors = if (colorHex == null) bubbleColors - chatId else bubbleColors + (chatId to colorHex)
        val o = org.json.JSONObject()
        bubbleColors.forEach { (k, v) -> o.put(k, v) }
        prefs?.edit()?.putString("bubbleColors", o.toString())?.apply()
    }
    fun rememberEmoji(emoji: String) {
        if (emoji.isBlank()) return
        recentEmojis = (listOf(emoji) + recentEmojis.filterNot { it == emoji }).take(24)
        val recent = org.json.JSONArray()
        recentEmojis.forEach { recent.put(it) }
        prefs?.edit()?.putString("recentEmojis", recent.toString())?.apply()
    }
    fun isChatMuted(chatId: String): Boolean = chatId in mutedChats
    fun updateChatMuted(chatId: String, muted: Boolean) {
        mutedChats = if (muted) mutedChats + chatId else mutedChats - chatId
        prefs?.edit()?.putStringSet("mutedChats", mutedChats.toSet())?.apply()
    }
    fun updateMirrorSelf(enabled: Boolean) {
        mirrorSelf = enabled
        prefs?.edit()?.putBoolean("mirrorSelf", enabled)?.apply()
    }
    fun updateRingtoneAlways(enabled: Boolean) {
        ringtoneAlways = enabled
        prefs?.edit()?.putBoolean("ringtoneAlways", enabled)?.apply()
    }
    fun updateCustomCallUi(enabled: Boolean) {
        customCallUi = enabled
        if (enabled) callUiCrashed = false
        prefs?.edit()?.putBoolean("customCallUi", enabled)?.apply {
            if (enabled) putBoolean("callUiCrashed", false)
        }?.apply()
    }
    fun markCallLaunching(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("callLaunching", true).commit()
    }
    fun markCallShown(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("callLaunching", false).apply()
    }
    fun updateVideoQuality(mode: Int) {
        videoQuality = mode
        prefs?.edit()?.putInt("videoQuality", mode)?.apply()
    }
    fun updateLinkMode(mode: Int) {
        linkMode = mode
        prefs?.edit()?.putInt("linkMode", mode)?.apply()
    }
    fun updateLinkPreviews(enabled: Boolean) {
        linkPreviews = enabled
        prefs?.edit()?.putBoolean("linkPreviews", enabled)?.apply()
    }
    fun updateGiphyKey(key: String) {
        giphyKey = key.trim()
        prefs?.edit()?.putString("giphyKey", giphyKey)?.apply()
    }
}

/** Папка чатов: название и набор чатов. */
data class ChatFolder(val id: String, val name: String, val chatIds: Set<String>)
