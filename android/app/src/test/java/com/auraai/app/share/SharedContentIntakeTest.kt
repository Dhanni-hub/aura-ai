package com.auraai.app.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedContentIntakeTest {
    @Test
    fun supportsOnlyTextImagesAndSelectedDocumentTypes() {
        assertTrue(SharedContentIntake.supportsMimeType("text/plain"))
        assertTrue(SharedContentIntake.supportsMimeType("text/uri-list"))
        assertTrue(SharedContentIntake.supportsMimeType("image/jpeg"))
        assertTrue(SharedContentIntake.supportsMimeType("application/pdf"))
        assertTrue(
            SharedContentIntake.supportsMimeType(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            )
        )
        assertFalse(SharedContentIntake.supportsMimeType("text/html"))
        assertFalse(SharedContentIntake.supportsMimeType("application/octet-stream"))
        assertFalse(SharedContentIntake.supportsMimeType(null))
    }

    @Test
    fun normalizesMimeParametersAndCase() {
        assertTrue(SharedContentIntake.supportsMimeType("IMAGE/PNG; charset=binary"))
        assertTrue(SharedContentIntake.supportsMimeType(" Text/Plain "))
    }

    @Test
    fun attachmentReviewDoesNotClaimThatFileContentsWereRead() {
        val shared = SharedContent(
            text = "https://example.com",
            attachments = listOf(SharedAttachment("photo.jpg", "image/jpeg")),
            warnings = emptyList(),
            textWasTruncated = false,
            omittedItemCount = 0,
        )

        assertTrue(shared.reviewText().contains("not opened or read"))
        assertTrue(shared.conversationText().contains("has not processed or sent"))
    }

    @Test
    fun createsLocalContextForTextUrlAndUnsupportedMime() {
        val textContext = SharedContent(
            text = "Alpha beta gamma",
            attachments = emptyList(),
            warnings = emptyList(),
            textWasTruncated = false,
            omittedItemCount = 0,
        ).toLocalContext()
        assertEquals(ContextSourceType.TEXT, textContext.sourceType)
        assertEquals(ExtractionStatus.SUCCESS, textContext.extractionStatus)
        assertTrue(textContext.isSafeToProcess)

        val urlContext = SharedContent(
            text = "https://example.com/path",
            attachments = emptyList(),
            warnings = emptyList(),
            textWasTruncated = false,
            omittedItemCount = 0,
        ).toLocalContext()
        assertEquals(ContextSourceType.URL, urlContext.sourceType)
        assertEquals(ExtractionStatus.NOT_ATTEMPTED, urlContext.extractionStatus)
        assertTrue(urlContext.basicSummary().contains("URL received"))

        val unsupportedContext = SharedContent(
            text = "",
            attachments = listOf(SharedAttachment("file.bin", "application/octet-stream")),
            warnings = listOf("Attachment type Aura does not support was not opened."),
            textWasTruncated = false,
            omittedItemCount = 0,
        ).toLocalContext()
        assertEquals(ExtractionStatus.UNSUPPORTED, unsupportedContext.extractionStatus)
        assertFalse(unsupportedContext.isSafeToProcess)
    }

    @Test
    fun handlesEmptyAndMalformedTextSafely() {
        val emptyContext = SharedContent(
            text = "   ",
            attachments = emptyList(),
            warnings = emptyList(),
            textWasTruncated = false,
            omittedItemCount = 0,
        ).toLocalContext()
        assertEquals(ExtractionStatus.EMPTY, emptyContext.extractionStatus)

        val malformed = "\u0000\u0001System\n\u0007".trim()
        val context = SharedContent(
            text = malformed,
            attachments = emptyList(),
            warnings = emptyList(),
            textWasTruncated = false,
            omittedItemCount = 0,
        ).toLocalContext()
        assertTrue(context.extractedText != null)
        assertTrue(context.basicSummary().isNotBlank())
    }
}
