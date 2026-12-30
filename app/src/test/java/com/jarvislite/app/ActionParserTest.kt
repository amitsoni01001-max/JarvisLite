package com.jarvislite.app

import com.jarvislite.app.ai.ActionParser
import com.jarvislite.app.ai.ParsedGeminiResult
import com.jarvislite.app.model.ActionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionParserTest {

    @Test
    fun parsesStrictJsonActionResponse() {
        val body = """
            {
              "candidates": [{
                "finishReason": "STOP",
                "content": {
                  "parts": [{
                    "text": "{\"action\":\"open_app\",\"target\":\"YouTube\",\"spoken_reply\":\"YouTube khol raha hoon.\"}"
                  }]
                }
              }]
            }
        """.trimIndent()

        val result = ActionParser.parseGeminiResponseBody(body)
        assertTrue(result is ParsedGeminiResult.Success)
        val success = result as ParsedGeminiResult.Success
        assertEquals(ActionType.OPEN_APP, success.action.action)
        assertEquals("YouTube", success.action.target)
        assertEquals("YouTube khol raha hoon.", success.action.spokenReply)
    }

    @Test
    fun skipsGemini25ThoughtParts() {
        val body = """
            {
              "candidates": [{
                "finishReason": "STOP",
                "content": {
                  "parts": [
                    { "thought": true, "text": "Let me decide what action to run..." },
                    { "text": "{\"action\":\"set_timer\",\"target\":\"300|Chai\",\"spoken_reply\":\"5 minute ka timer lag gaya.\"}" }
                  ]
                }
              }]
            }
        """.trimIndent()

        val result = ActionParser.parseGeminiResponseBody(body)
        assertTrue(result is ParsedGeminiResult.Success)
        val success = result as ParsedGeminiResult.Success
        assertEquals(ActionType.SET_TIMER, success.action.action)
        assertEquals("300|Chai", success.action.target)
    }

    @Test
    fun parsesMarkdownFencedJson() {
        val raw = """
            ```json
            {"action":"toggle_flashlight","target":"on","spoken_reply":"Torch on kar di."}
            ```
        """.trimIndent()

        val parsed = ActionParser.parseActionJson(raw)
        assertTrue(parsed.isSuccess)
        val action = parsed.getOrThrow()
        assertEquals(ActionType.TOGGLE_FLASHLIGHT, action.action)
        assertEquals("on", action.target)
    }

    @Test
    fun rejectsMalformedJsonAndReportsError() {
        val result = ActionParser.parseActionJson("not valid json at all")
        assertTrue(result.isFailure)
    }

    @Test
    fun extractsStructuredGeminiHttpError() {
        val errorBody = """
            {
              "error": {
                "code": 400,
                "message": "API key not valid. Please pass a valid API key.",
                "status": "INVALID_ARGUMENT"
              }
            }
        """.trimIndent()

        val message = ActionParser.extractErrorMessage(errorBody, 400)
        assertTrue(message.contains("400"))
        assertTrue(message.contains("INVALID_ARGUMENT"))
        assertTrue(message.contains("API key not valid"))
    }

    @Test
    fun parsesAudioTranscriptField() {
        val raw = """
            {"transcript":"YouTube kholo","action":"open_app","target":"YouTube","spoken_reply":"YouTube khol raha hoon."}
        """.trimIndent()
        val parsed = ActionParser.parseActionJson(raw)
        assertTrue(parsed.isSuccess)
        val action = parsed.getOrThrow()
        assertEquals("YouTube kholo", action.transcript)
        assertEquals(ActionType.OPEN_APP, action.action)
    }

    @Test
    fun extractsSuggestedModelFrom404DeprecationError() {
        val msg = "HTTP 404 (NOT_FOUND): This model models/gemini-2.0-flash is no longer available. " +
            "Please update your code to use models/gemini-3.8-flash for the latest features and improvements."
        assertEquals("gemini-3.8-flash", ActionParser.extractSuggestedModelFromError(msg))
    }

    @Test
    fun detectsTransientOverloadErrors() {
        assertTrue(ActionParser.isTransientOverloadError(503, "HTTP 503 (UNAVAILABLE): high demand"))
        assertTrue(ActionParser.isTransientOverloadError(429, "HTTP 429 (RESOURCE_EXHAUSTED)"))
        assertTrue(!ActionParser.isTransientOverloadError(401, "API key invalid"))
        assertTrue(!ActionParser.isTransientOverloadError(400, "Bad request"))
    }

    @Test
    fun buildsFailoverCandidatesPrioritizingFlashLite() {
        val audio503 = ActionParser.buildFailoverCandidates(
            initialModel = "gemini-3.8-flash",
            errorMessage = "HTTP 503 (UNAVAILABLE): high demand",
            isAudio = true,
            isRetired = false
        )
        assertEquals("gemini-3.1-flash-lite", audio503.first())
        assertTrue(audio503.contains("gemini-3.5-flash-lite"))
        assertTrue(!audio503.contains("gemini-3.8-flash"))

        val retired404 = ActionParser.buildFailoverCandidates(
            initialModel = "gemini-2.0-flash",
            errorMessage = "models/gemini-2.0-flash is no longer available. Please update your code to use models/gemini-3.8-flash",
            isAudio = false,
            isRetired = true
        )
        assertEquals("gemini-3.5-flash-lite", retired404.first())
        assertTrue(retired404.indexOf("gemini-3.5-flash-lite") < retired404.indexOf("gemini-3.8-flash"))
    }

    @Test
    fun preservesEmptySpokenReplyForNoiseOnlyAudio() {
        val parsed = ActionParser.parseActionJson("""{"transcript":"","action":"none","spoken_reply":""}""")
        assertTrue(parsed.isSuccess)
        val action = parsed.getOrThrow()
        assertEquals("", action.transcript)
        assertEquals(ActionType.NONE, action.action)
        assertEquals("", action.spokenReply)
    }

    @Test
    fun parsesVoiceConfidenceField() {
        val low = ActionParser.parseActionJson(
            """{"transcript":"camra","action":"open_app","target":"Camera","spoken_reply":"Confirm sir.","confidence":"low"}"""
        ).getOrThrow()
        assertTrue(low.isLowConfidence)

        val high = ActionParser.parseActionJson(
            """{"transcript":"open camera","action":"open_app","target":"Camera","spoken_reply":"Opening camera.","confidence":"high"}"""
        ).getOrThrow()
        assertTrue(!high.isLowConfidence)

        val omitted = ActionParser.parseActionJson(
            """{"action":"open_app","target":"Camera","spoken_reply":"Opening camera."}"""
        ).getOrThrow()
        assertTrue(!omitted.isLowConfidence)
    }

    @Test
    fun parsesV5ActionTypes() {
        assertEquals(ActionType.OPEN_CAMERA, ActionType.fromWireName("open_camera"))
        assertEquals(ActionType.MEDIA_CONTROL, ActionType.fromWireName("media_control"))
        assertEquals(ActionType.NAVIGATE_MAPS, ActionType.fromWireName("navigate_maps"))
        assertEquals(ActionType.QUICK_NOTE, ActionType.fromWireName("quick_note"))
    }

    @Test
    fun parsesV6ScreenCastAndSensitiveTargetFlag() {
        assertEquals(ActionType.SCREEN_CAST, ActionType.fromWireName("screen_cast"))

        val sensitive = ActionParser.parseActionJson(
            """{"action":"screen_action","target":"tap_xy:500,880","spoken_reply":"Confirm buy now.","sensitive_target":true}"""
        ).getOrThrow()
        assertTrue(sensitive.isSensitiveScreenTarget)

        val normal = ActionParser.parseActionJson(
            """{"action":"screen_action","target":"tap_xy:200,300","spoken_reply":"Tapping video.","sensitive_target":false}"""
        ).getOrThrow()
        assertTrue(!normal.isSensitiveScreenTarget)
    }

    @Test
    fun parsesV91ScreenshotAndScreenRecordActions() {
        assertEquals(ActionType.TAKE_SCREENSHOT, ActionType.fromWireName("take_screenshot"))
        assertEquals(ActionType.SCREEN_RECORD, ActionType.fromWireName("screen_record"))

        val shot = ActionParser.parseActionJson(
            """{"action":"take_screenshot","target":"","spoken_reply":"Screenshot le raha hoon, sir."}"""
        ).getOrThrow()
        assertEquals(ActionType.TAKE_SCREENSHOT, shot.action)

        val rec = ActionParser.parseActionJson(
            """{"action":"screen_record","target":"start","spoken_reply":"Screen recording shuru kar raha hoon, sir."}"""
        ).getOrThrow()
        assertEquals(ActionType.SCREEN_RECORD, rec.action)
        assertEquals("start", rec.target)
    }

    @Test
    fun parsesV92MultiStepJsonArrayAndDelayClamping() {
        val raw = """
            {
              "action": "none",
              "target": "",
              "spoken_reply": "Done (2/2): Torch ON, YouTube.",
              "steps": [
                {"action": "toggle_flashlight", "target": "on", "delay_ms": 9999},
                {"action": "open_app", "target": "YouTube", "delay_ms": -50}
              ]
            }
        """.trimIndent()
        val parsed = ActionParser.parseActionJson(raw).getOrThrow()
        assertEquals(2, parsed.steps.size)
        // Top-level "none" promotes step 1
        assertEquals(ActionType.TOGGLE_FLASHLIGHT, parsed.action)
        assertEquals("on", parsed.target)
        assertEquals(4000L, parsed.steps[0].delayAfterMs)
        assertEquals(ActionType.OPEN_APP, parsed.steps[1].action)
        assertEquals(0L, parsed.steps[1].delayAfterMs)
        assertEquals("Done (2/2): Torch ON, YouTube.", parsed.spokenReply)
    }
}
