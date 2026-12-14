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

/** Набор базовых цветов темы. Остальные оттенки вычисляются автоматически. */
data class NexoThemeConfig(
    val presetId: String,
    val accent: Color,
    val accent2: Color,
    val background: Color,
    val card: Color,
    val text: Color,
    val bubbleMine: Color? = null,   // null = автоматически
    val bubbleOther: Color? = null
)

data class NexoPreset(val id: String, val title: String, val config: NexoThemeConfig)

object ThemeManager {
    private const val PREFS = "nexo_theme_v1"
    private var prefs: SharedPreferences? = null

    private fun preset(
        id: String, title: String,
        accent: Long, accent2: Long, bg: Long, card: Long, text: Long
    ) = NexoPreset(
        id, title,
        NexoThemeConfig(id, Color(accent), Color(accent2), Color(bg), Color(card), Color(text))
    )

    val presets: List<NexoPreset> = listOf(
        preset("nexo", "NEXO Midnight", 0xFF4F8CFF, 0xFF9B7BFF, 0xFF080F1E, 0xFF14233C, 0xFFF4F7FF),
        preset("ocean", "Океан", 0xFF38BDF8, 0xFF6366F1, 0xFF081426, 0xFF10233F, 0xFFF1F5F9),
        preset("forest", "Лес", 0xFF4ADE80, 0xFFFACC15, 0xFF08150F, 0xFF12261B, 0xFFF0FDF4),
        preset("sunset", "Закат", 0xFFFB923C, 0xFFF472B6, 0xFF1A0F12, 0xFF2A1A1F, 0xFFFFF7ED),
        preset("lilac", "Сирень", 0xFFC084FC, 0xFF38BDF8, 0xFF130D20, 0xFF21173A, 0xFFFAF5FF),
        preset("graphite", "Графит", 0xFF94A3B8, 0xFF2DD4BF, 0xFF0F1115, 0xFF1A1D23, 0xFFF3F4F6),
        preset("light", "Светлая", 0xFF0D9488, 0xFF7C3AED, 0xFFF1F5F9, 0xFFFFFFFF, 0xFF0F172A)
    )

    val default: NexoThemeConfig get() = presets.first().config

    /** Текущие настройки (по ним рисуется экран «Оформление»). */
    var config by mutableStateOf(default)
        private set

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        ChatPrefs.init(context)
        val d = default
        if (!p.contains("accent")) {
            applyConfig(d)
            return
        }
        val savedPreset = p.getString("preset", "")
        val savedAccent = p.getInt("accent", 0)
        if (savedPreset == "nexo" && savedAccent == Color(0xFF2DD4BF).toArgb()) {
            update(d)
            return
        }
        fun col(key: String, def: Color) = if (p.contains(key)) Color(p.getInt(key, def.toArgb())) else def
        fun colOrNull(key: String) = if (p.contains(key)) Color(p.getInt(key, 0)) else null
        applyConfig(
            NexoThemeConfig(
                presetId = p.getString("preset", "custom") ?: "custom",
                accent = col("accent", d.accent),
                accent2 = col("accent2", d.accent2),
                background = col("background", d.background),
                card = col("card", d.card),
                text = col("text", d.text),
                bubbleMine = colOrNull("bubbleMine"),
                bubbleOther = colOrNull("bubbleOther")
            )
        )
    }

    fun update(newConfig: NexoThemeConfig) {
        applyConfig(newConfig)
        val e = prefs?.edit() ?: return
        e.putString("preset", newConfig.presetId)
        e.putInt("accent", newConfig.accent.toArgb())
        e.putInt("accent2", newConfig.accent2.toArgb())
        e.putInt("background", newConfig.background.toArgb())
        e.putInt("card", newConfig.card.toArgb())
        e.putInt("text", newConfig.text.toArgb())
        if (newConfig.bubbleMine != null) e.putInt("bubbleMine", newConfig.bubbleMine.toArgb()) else e.remove("bubbleMine")
        if (newConfig.bubbleOther != null) e.putInt("bubbleOther", newConfig.bubbleOther.toArgb()) else e.remove("bubbleOther")
        e.apply()
    }

    fun reset() = update(default)

    private fun sameBase(a: NexoThemeConfig, b: NexoThemeConfig) =
        a.accent == b.accent && a.accent2 == b.accent2 && a.background == b.background &&
            a.card == b.card && a.text == b.text

    private fun applyConfig(c: NexoThemeConfig) {
        config = c
        val bg = c.background
        val text = c.text
        if (sameBase(c, default)) {
            // Исходная гамма NEXO — точные цвета
            NexoColors.DeepNavy = Color(0xFF080F1E)
            NexoColors.SurfaceBar = Color(0xFF0E192D)
            NexoColors.GraphiteCard = Color(0xFF14233C)
            NexoColors.GraphiteElevated = Color(0xFF1D3152)
            NexoColors.CardBorder = Color(0xFF2A4168)
            NexoColors.Turquoise = Color(0xFF4F8CFF)
            NexoColors.TurquoiseDim = Color(0xFF1C3F78)
            NexoColors.Purple = Color(0xFF9B7BFF)
            NexoColors.PurpleDim = Color(0xFF382A70)
            NexoColors.TextPrimary = Color(0xFFF8FAFC)
            NexoColors.TextSecondary = Color(0xFFA8B7D0)
        } else {
            NexoColors.DeepNavy = bg
            NexoColors.SurfaceBar = lerp(bg, text, 0.04f)
            NexoColors.GraphiteCard = c.card
            NexoColors.GraphiteElevated = lerp(c.card, text, 0.06f)
            NexoColors.CardBorder = lerp(c.card, text, 0.12f)
            NexoColors.Turquoise = c.accent
            NexoColors.TurquoiseDim = lerp(bg, c.accent, 0.30f)
            NexoColors.Purple = c.accent2
            NexoColors.PurpleDim = lerp(bg, c.accent2, 0.30f)
            NexoColors.TextPrimary = text
            NexoColors.TextSecondary = lerp(text, bg, 0.40f)
        }
        NexoColors.OnAccent = if (c.accent.luminance() > 0.45f) Color(0xFF0A101F) else Color.White
        NexoColors.BubbleMine = c.bubbleMine ?: NexoColors.TurquoiseDim
        NexoColors.BubbleOther = c.bubbleOther ?: NexoColors.GraphiteCard
        NexoColors.IsLight = bg.luminance() > 0.5f
    }
}

/** Настройки чатов: ссылки, предпросмотр, GIF. */
object ChatPrefs {
    private const val PREFS = "nexo_chat_prefs_v1"
    private var prefs: SharedPreferences? = null

    /** 0 — браузер по умолчанию, 1 — спрашивать, каким браузером, 2 — окно внутри приложения. */
    var linkMode by mutableStateOf(0)
        private set
    var linkPreviews by mutableStateOf(true)
        private set
    var giphyKey by mutableStateOf("")
        private set

    /** Свой экран разговора в стиле Telegram. Если он однажды роняет приложение, отключается сам. */
    var customCallUi by mutableStateOf(true)
        private set
    var callUiCrashed by mutableStateOf(false)
        private set

    /** Чаты, закреплённые вручную, и чаты в архиве. */
    var pinnedChats by mutableStateOf(setOf<String>())
        private set
    var archivedChats by mutableStateOf(setOf<String>())
        private set

    /** Фон каждого чата: «p0».. — готовый, «f:…» — своё фото. */
    var wallpapers by mutableStateOf(mapOf<String, String>())
        private set

    /** Свои папки чатов (вкладки-фильтры в списке чатов). */
    var folders by mutableStateOf(listOf<ChatFolder>())
        private set

    /** Чаты, для которых отключены уведомления. */
    var mutedChats by mutableStateOf(setOf<String>())
        private set

    /** Зеркальное отражение собственной камеры в видеозвонке (по умолчанию выключено). */
    var mirrorSelf by mutableStateOf(false)
        private set

    /** Играть мелодию входящего звонка через громкость мультимедиа, даже если телефон в беззвучном режиме. */
    var ringtoneAlways by mutableStateOf(true)
        private set

    /** Качество видеозвонка: 0 — HD 720p, 1 — Full HD 1080p, 2 — экономия 360p. */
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
        } catch (_: Exception) {
            emptyMap()
        }
        folders = loadFolders(p.getString("folders", "") ?: "")
        mutedChats = p.getStringSet("mutedChats", emptySet())?.toSet() ?: emptySet()
        mirrorSelf = p.getBoolean("mirrorSelf", false)
        ringtoneAlways = p.getBoolean("ringtoneAlways", true)
        customCallUi = p.getBoolean("customCallUi", true)
        callUiCrashed = p.getBoolean("callUiCrashed", false)
        // Если прошлый запуск окна разговора не дошёл до показа, значит оно упало: отключаем его
        if (p.getBoolean("callLaunching", false)) {
            customCallUi = false
            callUiCrashed = true
            p.edit()
                .putBoolean("customCallUi", false)
                .putBoolean("callUiCrashed", true)
                .putBoolean("callLaunching", false)
                .commit()
        }
    }

    private fun loadFolders(raw: String): List<ChatFolder> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val ids = o.optJSONArray("chats")
                ChatFolder(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    chatIds = (0 until (ids?.length() ?: 0)).map { ids!!.getString(it) }.toSet()
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveFolders(list: List<ChatFolder>) {
        folders = list
        val arr = org.json.JSONArray()
        list.forEach { f ->
            arr.put(
                org.json.JSONObject()
                    .put("id", f.id)
                    .put("name", f.name)
                    .put("chats", org.json.JSONArray(f.chatIds.toList()))
            )
        }
        prefs?.edit()?.putString("folders", arr.toString())?.apply()
    }

    fun saveFolder(folder: ChatFolder) {
        val exists = folders.any { it.id == folder.id }
        saveFolders(if (exists) folders.map { if (it.id == folder.id) folder else it } else folders + folder)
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
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("callLaunching", true).commit()
    }

    fun markCallShown(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("callLaunching", false).apply()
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
