package com.example.wire.feature.chat.data.mapper

import com.example.wire.core.database.entity.MessageEntity
import com.example.wire.feature.chat.data.remote.dto.MessageDto
import com.example.wire.feature.chat.domain.model.Message
import com.example.wire.feature.chat.domain.model.MessageStatus
import com.example.wire.feature.chat.domain.model.MessageType

// Convert Room Entity to Domain Model (For UI)
fun MessageEntity.toDomain(): Message {
    return Message(
        id = this.id,
        senderId = this.senderId,
        content = this.content,
        timestamp = this.timestamp,
        type = MessageType.valueOf(this.type),
        status = MessageStatus.valueOf(this.status),
        isRead = this.isRead,
        isEdited = this.isEdited,
        isDeleted = this.isDeleted,
        receiverId = this.receiverId
    )
}

// Convert Domain Model to Room Entity (For Saving)
fun Message.toEntity(chatId: String): MessageEntity {
    return MessageEntity(
        id = this.id,
        chatId = chatId,
        senderId = this.senderId,
        content = this.content,
        timestamp = this.timestamp,
        type = this.type.name,
        status = this.status.name,
        isRead = this.isRead,
        isEdited = this.isEdited,
        isDeleted = this.isDeleted,
        receiverId = this.receiverId
    )
}

// Convert Domain Model to Network MessageDto (For Sending over network)
fun Message.toDto(): MessageDto {
    return MessageDto(
        id = this.id,
        senderId = this.senderId,
        receiverId = this.receiverId,
        content = this.content,
        type = this.type.name,
        createdAt = this.timestamp,
        isRead = this.isRead,
        edited = this.isEdited,
        deleted = this.isDeleted,
        metadata = this.metadata
    )
}
