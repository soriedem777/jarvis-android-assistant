package com.stark.jarvis.core.ai.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class LiveTokenResponseParserTest {
    @Test
    fun acceptsValidJsonTokenResponse() {
        assertEquals(
            "ephemeral-token",
            parseLiveTokenResponse(200, "application/json; charset=utf-8", """{"token":"ephemeral-token"}""")
        )
    }

    @Test
    fun rejectsHtmlEvenWhenServerReturnsHttp200() {
        val error = expectFailure {
            parseLiveTokenResponse(200, "text/html; charset=utf-8", "<!doctype html><html><body>Not found</body></html>")
        }
        assertTrue(error.message.orEmpty().contains("HTML"))
        assertTrue(error.message.orEmpty().contains("HTTP 200"))
    }

    @Test
    fun rejectsHtmlErrorPageWithHttp404() {
        val error = expectFailure {
            parseLiveTokenResponse(404, "text/html", "<html><body>Cannot POST /api/jarvis/live-token</body></html>")
        }
        assertTrue(error.message.orEmpty().contains("HTTP 404"))
        assertTrue(error.message.orEmpty().contains("/api/jarvis/live-token"))
    }

    @Test
    fun rejectsMalformedJsonWithoutLeakingJsonParserException() {
        val error = expectFailure {
            parseLiveTokenResponse(200, "application/json", """{"token":""")
        }
        assertTrue(error.message.orEmpty().contains("JSON inválido"))
    }

    @Test
    fun rejectsEmptyResponseAndMissingToken() {
        assertTrue(expectFailure { parseLiveTokenResponse(200, "application/json", " ") }
            .message.orEmpty().contains("vazia"))
        assertTrue(expectFailure { parseLiveTokenResponse(200, "application/json", """{"status":"ok"}""") }
            .message.orEmpty().contains("Token Live ausente"))
    }

    private fun expectFailure(block: () -> Unit): IllegalStateException {
        try {
            block()
            fail("Expected IllegalStateException")
        } catch (error: IllegalStateException) {
            return error
        }
        throw AssertionError("Unreachable")
    }
}
