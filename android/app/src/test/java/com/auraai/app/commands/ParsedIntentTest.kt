package com.auraai.app.commands

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.auraai.app.settings.CompanionModePolicy

class ParsedIntentTest {
    private val router = CommandRouter()

    @Test
    fun timerWithoutDurationRequestsMinutes() {
        val intent = router.parseIntent("Set a timer.")

        assertEquals("clarification", intent.intentType)
        assertEquals("For how many minutes?", intent.clarificationReason)
        assertTrue(intent.confidence in 0f..1f)
    }

    @Test
    fun textWithoutBodyRequestsMessage() {
        val intent = router.parseIntent("Text Jane.")

        assertEquals("clarification", intent.intentType)
        assertEquals("What message should I send to jane?", intent.clarificationReason)
        assertEquals("jane", intent.parameters["recipient"])
    }

    @Test
    fun openWithoutAppRequestsAppName() {
        val intent = router.parseIntent("Open.")

        assertEquals("clarification", intent.intentType)
        assertEquals("Which app should I open?", intent.clarificationReason)
        assertNotNull(intent.command)
    }

    @Test
    fun unknownCommandIsLowConfidenceAndNotExecutable() {
        val intent = router.parseIntent("sing a song")

        assertEquals("unsupported", intent.intentType)
        assertEquals("Unsupported command.", intent.errorReason)
        assertTrue(intent.confidence < 0.5f)
    }

    @Test
    fun consequentialCommandRequiresConfirmationRegardlessOfConfidence() {
        val intent = router.parseIntent("call +12025550123")

        assertTrue(intent.confidence >= 0.5f)
        assertTrue(intent.requiresConfirmation)
        assertEquals(IntentRiskLevel.HIGH, intent.riskLevel)
    }

    @Test
    fun contactNameIsNeverConvertedToAGuessedPhoneNumber() {
        val intent = router.parseIntent("call Jane")

        assertEquals("calls.place", intent.intentType)
        assertEquals("jane", intent.parameters["contactName"])
        assertFalse(intent.parameters.containsKey("phoneNumber"))
        assertTrue(intent.requiresConfirmation)
    }

    @Test
    fun multipleCandidatesAlwaysRequireExplicitChoice() {
        assertEquals(CandidateResolution.NO_MATCH, candidateResolution(0))
        assertEquals(CandidateResolution.UNIQUE_MATCH, candidateResolution(1))
        assertEquals(CandidateResolution.AMBIGUOUS, candidateResolution(2))
    }

    @Test
    fun malformedPhoneAndAmbiguousReminderTimeAreNotParsed() {
        assertEquals(AuraCommand.Unsupported, router.route("call Jane 12345678"))
        assertTrue(router.route("remind me to call Jane at 7 PM and 8 PM") is AuraCommand.AskReminderTime)
    }

    @Test
    fun localMemoryCommandsMapToStructuredIntents() {
        val remember = router.parseIntent("Remember that my interview is Friday.")
        assertEquals("memory.create", remember.intentType)
        assertEquals("my interview is friday", remember.parameters["content"])
        assertTrue(remember.requiresConfirmation)

        val search = router.parseIntent("What do you remember about my interview?")
        assertEquals("memory.search", search.intentType)
        assertEquals("my interview", search.parameters["query"])

        assertEquals("memory.list", router.parseIntent("Show my memories.").intentType)
        assertEquals("charger", router.parseIntent("Forget my charger memory.").parameters["query"])
    }

    @Test
    fun incompleteMemoryCommandsAskForTheMissingDetail() {
        assertEquals("What should I remember?", router.parseIntent("Remember that.").clarificationReason)
        assertEquals("Which memory should I forget?", router.parseIntent("Forget my memory.").clarificationReason)
    }

    @Test
    fun companionModeCommandsMapToStructuredIntents() {
        assertEquals("companion.start", router.parseIntent("Start companion mode").intentType)
        assertEquals("companion.pause", router.parseIntent("Pause Aura").intentType)
        assertEquals("companion.resume", router.parseIntent("Resume").intentType)
        assertEquals("companion.end", router.parseIntent("End conversation").intentType)
    }

    @Test
    fun companionEndPhraseMatchesDefaultAndCustomPhrase() {
        assertTrue(CompanionModePolicy.matchesEndPhrase("That’s all, Aura.", "That's all, Aura"))
        assertTrue(CompanionModePolicy.matchesEndPhrase("good night aura", "Good night, Aura"))
        assertFalse(CompanionModePolicy.matchesEndPhrase("good morning aura", "Good night, Aura"))
        assertEquals(listOf(15, 30, 60, 300, 0), CompanionModePolicy.INACTIVITY_TIMEOUT_SECONDS)
    }
}