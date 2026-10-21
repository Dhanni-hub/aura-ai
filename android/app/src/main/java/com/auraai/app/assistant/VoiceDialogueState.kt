package com.auraai.app.assistant

sealed interface VoiceDialogueState {

    data object None : VoiceDialogueState

    data class AwaitingAlarmConfirmation(
        val prompt: String
    ) : VoiceDialogueState

    data class AwaitingCallConfirmation(
        val prompt: String
    ) : VoiceDialogueState

    data class AwaitingContactChoice(
        val prompt: String,
        val choiceCount: Int
    ) : VoiceDialogueState

    data class AwaitingMemoryChoice(
        val prompt: String,
        val choiceCount: Int
    ) : VoiceDialogueState

    data class AwaitingAppChoice(
        val prompt: String,
        val choiceCount: Int
    ) : VoiceDialogueState

    data class AwaitingAppManagementConfirmation(
        val prompt: String
    ) : VoiceDialogueState

    data class AwaitingMessageConfirmation(
        val prompt: String
    ) : VoiceDialogueState

    data class AwaitingSmsConfirmation(
        val prompt: String
    ) : VoiceDialogueState

    data class AwaitingMessageContactChoice(
        val prompt: String,
        val choiceCount: Int
    ) : VoiceDialogueState

    data class AwaitingAddContactConfirmation(
        val prompt: String
    ) : VoiceDialogueState

    data class AwaitingDirectContactCreationConfirmation(
        val prompt: String
    ) : VoiceDialogueState

    data class AwaitingMessageRecipient(
        val prompt: String
    ) : VoiceDialogueState

    data class AwaitingMessageBody(
        val prompt: String,
        val recipientName: String
    ) : VoiceDialogueState

    data class AwaitingSmsBodyForRecipient(
        val prompt: String,
        val recipient: String
    ) : VoiceDialogueState

    data class AwaitingContactNameForCreation(
        val prompt: String
    ) : VoiceDialogueState

    data class AwaitingContactPhoneForCreation(
        val prompt: String,
        val displayName: String
    ) : VoiceDialogueState

    data class AwaitingReminderTime(
        val prompt: String,
        val title: String
    ) : VoiceDialogueState

    data class AwaitingScreenTimeApp(
        val prompt: String
    ) : VoiceDialogueState

    data class AwaitingAppName(
        val prompt: String
    ) : VoiceDialogueState

    data class AwaitingTimerDuration(
        val prompt: String
    ) : VoiceDialogueState

        data class AwaitingReminderConfirmation(
        val prompt: String
    ) : VoiceDialogueState

    data class AwaitingUsageAccessConfirmation(
        val prompt: String
    ) : VoiceDialogueState

    data class AwaitingAccessibilityConfirmation(
        val prompt: String
    ) : VoiceDialogueState
}
