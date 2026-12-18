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

/** Набор базовых цветов темы. Все фирменные пресеты NEXO используют синюю палитру. */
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

    /** Варианты отличаются яркостью и глубиной синего, но сохраняют единый стиль NEXO. */
    val presets: List<NexoPreset> = listOf(
        preset("nexo", "NEXO Blue", 0xFF0A6CFF, 0xFF4DB5FF, 0xFF070B16, 0xFF121A2B, 0xFFF4F7FF),
        preset("ocean", "Океан", 0xFF20A4F3, 0xFF65C7FF, 0xFF061A2B, 0xFF102B45, 0xFFF1F8FF),
        preset("royal", "Royal Blue", 0xFF356DFF, 0xFF7EA1FF, 0xFF0A1028, 0xFF171F3D, 0xFFF5F7FF),
        preset("ice", "Лёд", 0xFF168DCE, 0xFF72D5F5, 0xFF071A24, 0xFF102B38, 0xFFF0FBFF),
        preset("graphite", "Синий графит", 0xFF579BFF, 0xFF91BFFF, 0xFF101827, 0xFF1A2A40, 0xFFF3F7FC),
        preset("light", "Светлая", 0xFF1769D2, 0xFF3998E8, 0xFFF1F6FC, 0xFFFFFFFF, 0xFF10243B),
        preset("midnight", "Полночь", 0xFF8B7CFF, 0xFFB9AEFF, 0xFF090816, 0xFF16142B, 0xFFF6F7FB),
        preset("aurora", "Северное сияние", 0xFF2EE6A6, 0xFF6FB8FF, 0xFF041318, 0xFF0D252B, 0xFFF6F7FB),
        preset("emerald", "Изумруд", 0xFF22C583, 0xFF8BE8BE, 0xFF06140F, 0xFF10261D, 0xFFF6F7FB),
        preset("forest", "Тайга", 0xFF7BC043, 0xFFC3E58A, 0xFF0B1308, 0xFF182413, 0xFFF6F7FB),
        preset("sunset", "Закат", 0xFFFF7A45, 0xFFFF5C8A, 0xFF180C12, 0xFF2A1720, 0xFFF6F7FB),
        preset("ruby", "Рубин", 0xFFF0426A, 0xFFFF92A9, 0xFF17070D, 0xFF29101A, 0xFFF6F7FB),
        preset("sakura", "Сакура", 0xFFFF85B3, 0xFFFFC2D9, 0xFF1A0F17, 0xFF2D1B28, 0xFFF6F7FB),
        preset("amethyst", "Аметист", 0xFFB465F5, 0xFFE0A8FF, 0xFF130A1C, 0xFF241534, 0xFFF6F7FB),
        preset("gold", "Чёрное золото", 0xFFE8B84A, 0xFFFFDC8A, 0xFF0B0A07, 0xFF1B1812, 0xFFF6F7FB),
        preset("coffee", "Кофе", 0xFFD29A6A, 0xFFF0C9A0, 0xFF140E0A, 0xFF261C15, 0xFFF6F7FB),
        preset("neon", "Неон", 0xFF00E5FF, 0xFFFF3DF2, 0xFF05060D, 0xFF111322, 0xFFF6F7FB),
        preset("mono", "Монохром", 0xFFE6E6E6, 0xFFA0A0A0, 0xFF000000, 0xFF141414, 0xFFF6F7FB),
        preset("mint", "Мята", 0xFF0E8F6E, 0xFF22B08A, 0xFFF0FAF6, 0xFFFFFFFF, 0xFF10302A),
        preset("peach", "Персик", 0xFFC4532D, 0xFFE0764A, 0xFFFFF5F0, 0xFFFFFFFF, 0xFF3A1F16),
        preset("lavender", "Лаванда", 0xFF6D4FD1, 0xFF8E72E8, 0xFFF5F2FF, 0xFFFFFFFF, 0xFF221A40),
        preset("arctic-glass", "Арктическое стекло", 0xFF2878D0, 0xFF78B8F2, 0xFFEAF4FF, 0xFFDCEBFA, 0xFF142B45),
        preset("pearl-glass", "Жемчуг", 0xFF697F9D, 0xFFA8BBD0, 0xFFF4F6FA, 0xFFE7ECF3, 0xFF202B3A),
        preset("rose-glass", "Розовое стекло", 0xFFC65383, 0xFFF09BB8, 0xFFFFF0F5, 0xFFF7DDE8, 0xFF3B2030),
        preset("sky-glass", "Небесное стекло", 0xFF278BC4, 0xFF70C7E9, 0xFFEAF8FF, 0xFFD9F0FA, 0xFF163447),
        preset("sage-glass", "Шалфей", 0xFF477E69, 0xFF8BC4A6, 0xFFF0F7F2, 0xFFDCEBE1, 0xFF1E382B),
        preset("sand-glass", "Песок", 0xFF9B7048, 0xFFD3A77A, 0xFFFAF3E9, 0xFFEFE2D0, 0xFF3C2B1D),
        preset("cobalt-night", "Кобальтовая ночь", 0xFF4D8DFF, 0xFF9DBBFF, 0xFF080F22, 0xFF182744, 0xFFF4F7FF),
        preset("carbon-glass", "Угольное стекло", 0xFFB5C4D8, 0xFF7F9AB8, 0xFF111820, 0xFF263440, 0xFFF4F7FA),
        preset("violet-night", "Фиолетовая ночь", 0xFF9A7BFF, 0xFFC0AFFF, 0xFF100D20, 0xFF29213F, 0xFFF7F4FF),
        preset("cherry-night", "Вишнёвый лёд", 0xFFE36D91, 0xFFFFAAC0, 0xFF1B0D16, 0xFF321A29, 0xFFFFF4F7),
        preset("lime-dark", "Лайм", 0xFF9BCB45, 0xFFC8E58A, 0xFF10170A, 0xFF27351A, 0xFFF5F9EE)
    )

    val default: NexoThemeConfig get() = presets.first().config

    var config by mutableStateOf(default)
        private set

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        ChatPrefs.init(context)
        val savedPreset = p.getString("preset", "") ?: ""
        if (!p.contains("accent") || (savedPreset.isNotBlank() && savedPreset != "custom")) {
            // Переводим старые встроенные темы на новую фирменную синюю палитру.
            val migrated = presets.firstOrNull { it.id == savedPreset }?.config ?: default
            update(migrated)
            return
        }
        val d = default
        fun col(key: String, def: Color) = if (p.contains(key)) Color(p.getInt(key, def.toArgb())) else def
        fun colOrNull(key: String) = if (p.contains(key)) Color(p.getInt(key, 0)) else null
        applyConfig(
            NexoThemeConfig(
                presetId = "custom",
                accent = col("accent", d.accent),
                accent2 = col("accent2", d.accent2),
                background = col("background", d.background),
                card = col("card", d.card),
                text = col("text", d.text),
                glass = p.getBoolean("glass", true),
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
        e.putBoolean("glass", newConfig.glass)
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
            NexoColors.DeepNavy = Color(0xFF070B16)
            NexoColors.SurfaceBar = Color(0xFF0A0F1D).copy(alpha = if (c.glass) 0.88f else 1f)
            NexoColors.GraphiteCard = Color(0xFF121A2B).copy(alpha = if (c.glass) 0.82f else 1f)
            NexoColors.GraphiteElevated = Color(0xFF1A2438)
            NexoColors.CardBorder = Color(0xFF222E47)
            NexoColors.Turquoise = Color(0xFF0A6CFF)
            NexoColors.TurquoiseDim = Color(0xFF0E2A5E)
            NexoColors.Purple = Color(0xFF4DB5FF)
            NexoColors.PurpleDim = Color(0xFF163A63)
            NexoColors.TextPrimary = Color(0xFFF4F7FF)
            NexoColors.TextSecondary = Color(0xFFA3B0C8)
        } else {
            NexoColors.DeepNavy = bg
            NexoColors.SurfaceBar = lerp(bg, text, 0.04f).copy(alpha = if (c.glass) 0.88f else 1f)
            NexoColors.GraphiteCard = c.card.copy(alpha = if (c.glass) 0.82f else 1f)
            NexoColors.GraphiteElevated = lerp(c.card, text, 0.06f).copy(alpha = if (c.glass) 0.90f else 1f)
            NexoColors.CardBorder = lerp(c.card, text, 0.12f)
            NexoColors.Turquoise = c.accent
            NexoColors.TurquoiseDim = lerp(bg, c.accent, 0.30f)
            NexoColors.Purple = c.accent2
            NexoColors.PurpleDim = lerp(bg, c.accent2, 0.30f)
            NexoColors.TextPrimary = text
            NexoColors.TextSecondary = lerp(text, bg, 0.40f)
        }
        NexoColors.OnAccent = if (c.accent.luminance() > 0.45f) Color(0xFF0A101F) else Color.White
        NexoColors.BubbleMine = c.bubbleMine ?: if (sameBase(c, default)) Color(0xFF0E4AB8) else NexoColors.TurquoiseDim
        NexoColors.BubbleOther = c.bubbleOther ?: if (sameBase(c, default)) Color(0xFF161F31) else NexoColors.GraphiteCard
        NexoColors.IsLight = bg.luminance() > 0.5f
        NexoColors.GlassMode = c.glass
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
