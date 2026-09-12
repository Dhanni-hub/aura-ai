package com.auraai.app.assistant

sealed interface AssistantUiState {
    data object Idle : AssistantUiState

    data class Processing(
        val message: String
    ) : AssistantUiState

    data class Success(
        val message: String
    ) : AssistantUiState

    data class Error(
        val message: String
    ) : AssistantUiState
}
