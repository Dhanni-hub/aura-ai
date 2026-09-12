package com.auraai.app.tools

sealed interface ToolResult {
    data class Success(
        val message: String
    ) : ToolResult

    data class Failure(
        val message: String
    ) : ToolResult
}