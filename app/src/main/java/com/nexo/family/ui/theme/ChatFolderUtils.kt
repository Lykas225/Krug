package com.nexo.family.ui.theme

import java.util.Locale

private val reservedChatFilterNames = setOf(
    "все",
    "семья",
    "личные",
    "непрочитанные",
    "архив"
)

private fun normalizeFolderName(name: String): String =
    name.trim().lowercase(Locale.ROOT)

/**
 * Removes invalid or duplicate custom chat folders while preserving the first
 * valid occurrence. Built-in chat filters must never be shadowed by folders.
 */
internal fun normalizeChatFolders(input: List<ChatFolder>): List<ChatFolder> {
    val seenIds = mutableSetOf<String>()
    val seenNames = mutableSetOf<String>()

    return input.mapNotNull { folder ->
        val id = folder.id.trim()
        val name = folder.name.trim()
        val normalizedName = normalizeFolderName(name)

        if (id.isBlank() ||
            name.isBlank() ||
            normalizedName in reservedChatFilterNames ||
            !seenIds.add(id) ||
            !seenNames.add(normalizedName)
        ) {
            null
        } else {
            folder.copy(id = id, name = name, chatIds = folder.chatIds.toSet())
        }
    }
}

internal fun isChatFolderNameAvailable(
    name: String,
    folders: List<ChatFolder>,
    excludingFolderId: String? = null
): Boolean {
    val normalizedName = normalizeFolderName(name)
    if (normalizedName.isBlank() || normalizedName in reservedChatFilterNames) return false

    return folders.none { folder ->
        folder.id != excludingFolderId &&
            normalizeFolderName(folder.name) == normalizedName
    }
}
