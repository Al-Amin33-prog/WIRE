package com.example.wire.feature.chat.data.processor

import com.example.wire.core.database.dao.MessageDao
import com.example.wire.core.network.websocket.WebSocketProcessor
import com.example.wire.feature.chat.data.remote.dto.ChatActionDto
import com.example.wire.feature.chat.domain.model.MessageStatus
import javax.inject.Inject

class MessageAckProcessor
@Inject constructor(
    private val messageDao: MessageDao
): WebSocketProcessor{
    override val action = "ACK"
    override suspend fun process(actionDto: ChatActionDto) {
        val messageId = actionDto.messageId?: return
        messageDao.updateMessageStatus(
            messageId = messageId,
            status = MessageStatus.SENT.name
        )
    }
}