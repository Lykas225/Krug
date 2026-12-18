package com.nexo.family.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatEncryptionKeyTest {
    @Test
    fun friendDirectChatUsesItsOwnChatIdAsEncryptionScope() {
        val key = resolveChatEncryptionKey(
            encryptionScope = "chat",
            chatId = "direct-chat-42",
            familyId = "family-7"
        )

        assertEquals("direct-chat-42", key)
    }

    @Test
    fun familyChatKeepsTheExistingFamilyEncryptionScope() {
        val key = resolveChatEncryptionKey(
            encryptionScope = "family",
            chatId = "family-chat",
            familyId = "family-7"
        )

        assertEquals("family-7", key)
    }

    @Test
    fun legacyOrUnknownScopeFallsBackToFamilyKey() {
        val key = resolveChatEncryptionKey(
            encryptionScope = "legacy",
            chatId = "direct-chat-42",
            familyId = "family-7"
        )

        assertEquals("family-7", key)
    }
}
