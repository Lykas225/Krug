package com.nexo.family.data

/**
 * Resolves the encryption key scope for a chat.
 *
 * Cross-family friend chats use their own chat ID as the key scope, while
 * existing family chats retain the family's encryption scope.
 */
internal fun resolveChatEncryptionKey(
    encryptionScope: String,
    chatId: String,
    familyId: String?
): String? = if (encryptionScope == "chat") chatId else familyId
