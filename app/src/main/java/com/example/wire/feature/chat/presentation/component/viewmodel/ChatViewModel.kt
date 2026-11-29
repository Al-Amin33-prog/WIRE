package com.example.wire.feature.chat.presentation.component.viewmodel

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wire.core.common.constants.WireAssistant
import com.example.wire.core.common.util.AppError
import com.example.wire.core.common.util.Resource
import com.example.wire.core.data.repository.SyncRepository
import com.example.wire.core.network.websocket.WebSocketState
import com.example.wire.feature.auth.domain.repository.AuthRepository
import com.example.wire.feature.chat.data.mapper.toChatItemData
import com.example.wire.feature.chat.data.wrapper.ChatUseCases
import com.example.wire.feature.chat.presentation.component.event.ChatUiEvent
import com.example.wire.feature.chat.presentation.component.state.ChatUiState
import com.example.wire.feature.chat.presentation.screen.chat_list.ChatItemData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chatUseCases: ChatUseCases,
    private val authRepository: AuthRepository,
    private val syncRepository: SyncRepository,
) : ViewModel() {
    // Define a constant for the Assistant DTO/Data
    private val assistantItem = ChatItemData(
        id = WireAssistant.ID,
        name = WireAssistant.NAME,
        lastMessage = "Hi! I'm your Wire Assistant",
        time = "",
        unreadCount = 0,
        avatarColor = Color(0xFF6C63FF)
    )

    // Initialize with the assistant already in the list
    private val _chatItems = MutableStateFlow<List<ChatItemData>>(listOf(assistantItem))
    val chatItems = _chatItems.asStateFlow()

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState = _uiState.asStateFlow()



    init {

        loadUserProfile()
        observeWebSocketStatus()

    }

    fun onEvent(event: ChatUiEvent) {
        when (event) {
            is ChatUiEvent.MessageChanged -> {
                _uiState.update { it.copy(messageText = event.message) }
            }
            is ChatUiEvent.SendMessage -> sendMessage(
                event.chatId

            )
            is ChatUiEvent.Connect -> connectAndObserve(event.chatId)
            is ChatUiEvent.LoadHistory -> {

                loadHistory(
                     event.chatId
                )
            }
            is ChatUiEvent.Disconnect -> {
                viewModelScope.launch {
                    chatUseCases.disconnectFromChat()
                    _uiState.update { it.copy(isConnected = false) }
                }
            }
            is ChatUiEvent.Refresh -> {
                viewModelScope.launch {
                    syncRepository.syncAll()
                }
            }
            is ChatUiEvent.MessageLongClick -> {
                _uiState.update {
                    it.copy(
                        selectedMessageId = event.messageId,
                        showMessageActions = true
                    )
                }
            }
            is ChatUiEvent.DismissMessageActions -> {
                _uiState.update {
                    it.copy(
                        selectedMessageId = null,
                        showMessageActions = false
                    )
                }
            }
            is ChatUiEvent.DeleteMessage -> {
                deleteMessage(
                    chatId = uiState.value.chatId,
                    messageId = event.messageId
                )

            }
            ChatUiEvent.DismissBiometricEnrollment -> {
                _uiState.update{
                    it.copy(showBiometricEnrollment = false)
                }
            }
            ChatUiEvent.BiometricAuthenticationSucceeded -> {

            }
            is ChatUiEvent.BiometricAuthenticationFailed -> {
                _uiState.update {
                    it.copy(
                        errorMessage = event.reason
                    )
                }
            }
            ChatUiEvent.EnableBiometricClicked -> {
              _uiState.update {
                  it.copy(triggerBiometricPrompt = true)
              }
            }
            ChatUiEvent.BiometricPromptShown -> {
                _uiState.update {
                    it.copy(triggerBiometricPrompt = false)
                }
            }
            is ChatUiEvent.LoadRecentChats -> {
                loadRecentChats()
            }


        }
    }
    private fun observeWebSocketStatus() {
        // 1. Observe Connection State (Connecting, Connected, Disconnected)
        chatUseCases.observeConnectionState()
            .onEach { state ->
                _uiState.update { it.copy(
                    connectionState = state,
                    isConnected = state is WebSocketState.Connected,
                    isConnecting = state is WebSocketState.Connecting
                ) }
            }
            .launchIn(viewModelScope)

        // 2. Observe Typing State
        chatUseCases.observeTypingState()
            .onEach { typing ->
                _uiState.update { it.copy(isPeerTyping = typing) }
            }
            .launchIn(viewModelScope)
    }




    private fun loadUserProfile() {
        viewModelScope.launch {
            val user = authRepository.getCurrentUser()
            val name = user?.displayName ?: "User"
            val currentUserUid = user?.uid ?: ""
            _uiState.update { it.copy(
                currentUserUid = currentUserUid,
                displayName = name
            )
            }

        }
    }

    private fun connectAndObserve(
        chatId: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(
                chatId = chatId,
                isLoading = true
            ) }

            // 1. Handle Connection Resource
            when (val connectionResult = chatUseCases.connectToChat()) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isConnected = true, isLoading = false, error = null) }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(
                        isConnected = false,
                        isLoading = false,
                        error = mapError(connectionResult.error)
                    )}
                }
                is Resource.Loading -> { }
            }

            // 2. Observe Messages (This remains a Flow)
            chatUseCases.observeMessages(chatId)
                .onEach { newMessageList ->
                    _uiState.update { state ->
                        state.copy(messages = newMessageList)
                    }
                }
                .catch { e ->
                    _uiState.update { it.copy(error = e.message, isConnected = false) }
                }
                .launchIn(this)
        }
    }

    private fun loadHistory(receiverId: String) {
        viewModelScope.launch {

            val currentUserId =
                authRepository.getCurrentUser()?.uid ?: return@launch

            _uiState.update {
                it.copy(
                    chatId = receiverId,
                    isLoading = true,
                    error = null
                )
            }

            chatUseCases.markChatAsRead(receiverId)

            when (val result =
                chatUseCases.loadChatHistory(
                    currentUserId,
                    receiverId
                )) {

                is Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            messages = result.data,
                            isLoading = false
                        )
                    }
                }

                        is Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            error = mapError(result.error),
                            isLoading = false
                        )
                    }
                }

                is Resource.Loading -> {}
            }
        }
    }


    private fun sendMessage(chatId: String) {
        val text = _uiState.value.messageText
        if (text.isBlank()) return

        // Optimistically clear the input field immediately
        _uiState.update { it.copy(messageText = "") }

        viewModelScope.launch {
            when (val result = chatUseCases.sendMessage(chatId, text)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(error = null) }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(error = mapError(result.error)) }
                }
                is Resource.Loading -> { }
            }
        }
    }

    // Helper to map AppError to user-friendly strings (Matches your AuthViewModel logic)
    private fun mapError(error: AppError): String {
        return when (error) {
            is AppError.Validation -> error.message
            is AppError.Network.NoInternet -> "No internet connection."
            is AppError.Network.Timeout -> "Connection timed out."
            is AppError.Network.Unknown -> error.message ?: "An unexpected error occurred"
            else -> "An error occurred"
        }
    }

    override fun onCleared() {
        super.onCleared()
        viewModelScope.launch(NonCancellable) {
            chatUseCases.disconnectFromChat()
        }
    }
    private fun deleteMessage(
        messageId: String,
        chatId : String
    ) {
        viewModelScope.launch {
            //1. Optimistic UI: Close the menu immediately
            _uiState.update {
                it.copy(
                    showMessageActions = false,
                    selectedMessageId = null
                )
            }

            // 2. Execute deletion logic via UseCase
            // We assume you will add 'deleteMessage' to your ChatUseCases bundle
            when (val result = chatUseCases.deleteMessage
                (
                chatId = chatId,
                messageId = messageId)) {
                is Resource.Success -> {
                    // Database is updated, Flow observation handles the UI update
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(error = mapError(result.error)) }
                }
                is Resource.Loading -> { }
            }
        }
    }
    private fun loadRecentChats() {viewModelScope.launch {
        val currentUserId = authRepository.getCurrentUser()?.uid ?: return@launch

        // 1. Show loading if necessary or keep existing items
        when (val result = chatUseCases.getRecentChats(currentUserId)) {
            is Resource.Success -> {
                // Map remote DTOs to UI Data
                val recentChats = result.data.map { it.toChatItemData() }



                // CRITICAL: Update the StateFlow with the new list
                // Using .update is safer than .value = ...
                _chatItems.update {
                    listOf(assistantItem) + recentChats
                }
            }
            is Resource.Error -> {
                _uiState.update { it.copy(error = mapError(result.error)) }
            }
            is Resource.Loading -> { /* Handle loading state */ }
        }
    }
    }

}