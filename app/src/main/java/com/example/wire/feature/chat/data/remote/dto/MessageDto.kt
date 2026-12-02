package com.example.wire.feature.chat.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class MessageDto(
    val id: String,
    val senderId: String,
    val receiverId: String,
    val content: String,
    val type: String,
    val createdAt: Long,
    val isRead: Boolean = false ,
    val edited: Boolean = false,
    val deleted: Boolean = false ,
    val metadata: Map<String,String>? = null
)