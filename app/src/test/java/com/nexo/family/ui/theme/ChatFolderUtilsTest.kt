package com.nexo.family.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatFolderUtilsTest {
    @Test
    fun removesFolderNamesThatDifferOnlyByCaseOrWhitespace() {
        val folders = listOf(
            ChatFolder("1", "Работа", setOf("chat-1")),
            ChatFolder("2", " работа ", setOf("chat-2")),
            ChatFolder("3", "Семья друзей", setOf("chat-3"))
        )

        val normalized = normalizeChatFolders(folders)

        assertEquals(listOf("Работа", "Семья друзей"), normalized.map { it.name })
        assertEquals(listOf("1", "3"), normalized.map { it.id })
    }

    @Test
    fun removesCustomFoldersThatDuplicateBuiltInFilters() {
        val folders = listOf(
            ChatFolder("1", "Все", emptySet()),
            ChatFolder("2", " архив ", emptySet()),
            ChatFolder("3", "Мои", emptySet())
        )

        assertEquals(listOf("Мои"), normalizeChatFolders(folders).map { it.name })
    }

    @Test
    fun removesBlankFoldersAndDuplicateIds() {
        val folders = listOf(
            ChatFolder("", "Без ID", emptySet()),
            ChatFolder("same", "Первая", emptySet()),
            ChatFolder("same", "Вторая", emptySet()),
            ChatFolder("4", "   ", emptySet())
        )

        assertEquals(listOf("Первая"), normalizeChatFolders(folders).map { it.name })
    }

    @Test
    fun rejectsDuplicateNameButAllowsRenamingSameFolder() {
        val folders = listOf(
            ChatFolder("1", "Работа", emptySet()),
            ChatFolder("2", "Дом", emptySet())
        )

        assertFalse(isChatFolderNameAvailable(" работа ", folders, "2"))
        assertTrue(isChatFolderNameAvailable("Работа", folders, "1"))
        assertFalse(isChatFolderNameAvailable("Все", folders, "1"))
        assertTrue(isChatFolderNameAvailable("Поездки", folders, "1"))
    }
}
