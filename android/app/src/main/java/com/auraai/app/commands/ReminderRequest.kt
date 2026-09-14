package com.auraai.app.commands

import java.time.LocalDateTime

data class ReminderRequest(
    val title: String,
    val scheduledAt: LocalDateTime
)