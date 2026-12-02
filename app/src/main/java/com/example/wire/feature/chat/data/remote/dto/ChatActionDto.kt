package com.example.wire.feature.chat.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ChatActionDto(
    val action: String, // "SEND", "EDIT", "DELETE", "PAYMENT", "TYPING_ON", "TYPING_OFF"
    val message: MessageDto? = null,
    val messageId: String? = null,
    val chatId: String? = null,
    val readerId: String? = null,
    val content: String? = null
)
