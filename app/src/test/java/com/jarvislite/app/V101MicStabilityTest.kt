package com.jarvislite.app

import com.jarvislite.app.model.VoiceCaptureMode
import com.jarvislite.app.model.VoiceLockSensitivity
import com.jarvislite.app.model.VoiceProfile
import com.jarvislite.app.voice.MicStabilityPolicy
import com.jarvislite.app.voice.VoiceprintEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V101MicStabilityTest {

    @Test
    fun preferredAudioSourcesStartWithMicAndExcludeVoiceCommunication() {
        val sources = MicStabilityPolicy.preferredAudioSourceIds()
        assertEquals(MicStabilityPolicy.SOURCE_MIC, sources.first())
        assertTrue(sources.contains(MicStabilityPolicy.SOURCE_VOICE_RECOGNITION))
        assertTrue(sources.contains(MicStabilityPolicy.SOURCE_DEFAULT))
        assertFalse(sources.contains(7)) // VOICE_COMMUNICATION banned for OEM HAL crash safety
    }

    @Test
    fun recoveryAfterDirectAudioCrashSwitchesToAndroidSpeech() {
        val autoDecision = MicStabilityPolicy.decideRecoveryAfterNativeCrash(
            currentMode = VoiceCaptureMode.AUTO,
            crashedStage = MicStabilityPolicy.STAGE_DIRECT_AUDIO_INIT
        )
        assertEquals(VoiceCaptureMode.ANDROID_SPEECH, autoDecision.fallbackMode)
        assertFalse(autoDecision.suggestGoogleMicPopup)
        assertTrue(autoDecision.userNotice.contains(MicStabilityPolicy.STAGE_DIRECT_AUDIO_INIT))

        val geminiDecision = MicStabilityPolicy.decideRecoveryAfterNativeCrash(
            currentMode = VoiceCaptureMode.GEMINI_AUDIO,
            crashedStage = MicStabilityPolicy.STAGE_DIRECT_AUDIO_START
        )
        assertEquals(VoiceCaptureMode.ANDROID_SPEECH, geminiDecision.fallbackMode)
        assertTrue(geminiDecision.userNotice.contains("Android Speech"))
    }

    @Test
    fun recoveryAfterSpeechRecognizerCrashSuggestsGoogleMicPopup() {
        val decision = MicStabilityPolicy.decideRecoveryAfterNativeCrash(
            currentMode = VoiceCaptureMode.ANDROID_SPEECH,
            crashedStage = MicStabilityPolicy.STAGE_SPEECH_RECOGNIZER
        )
        assertNull(decision.fallbackMode)
        assertTrue(decision.suggestGoogleMicPopup)
        assertTrue(decision.userNotice.contains("Google Mic"))
    }

    @Test
    fun recoveryAfterUnknownStageHandlesCurrentModeCleanly() {
        val autoDecision = MicStabilityPolicy.decideRecoveryAfterNativeCrash(
            currentMode = VoiceCaptureMode.AUTO,
            crashedStage = "Mic:unknown"
        )
        assertEquals(VoiceCaptureMode.ANDROID_SPEECH, autoDecision.fallbackMode)
        assertTrue(autoDecision.suggestGoogleMicPopup)

        val safeDecision = MicStabilityPolicy.decideRecoveryAfterNativeCrash(
            currentMode = VoiceCaptureMode.ANDROID_SPEECH,
            crashedStage = "Mic:unknown"
        )
        assertNull(safeDecision.fallbackMode)
        assertTrue(safeDecision.suggestGoogleMicPopup)
    }

    @Test
    fun rmsEmitThrottleBlocksRapidBurstsAndAllowsInterval() {
        assertTrue(MicStabilityPolicy.shouldEmitRms(nowMs = 1000L, lastEmitMs = 0L))
        assertFalse(MicStabilityPolicy.shouldEmitRms(nowMs = 1032L, lastEmitMs = 1000L))
        assertFalse(MicStabilityPolicy.shouldEmitRms(nowMs = 1084L, lastEmitMs = 1000L))
        assertTrue(MicStabilityPolicy.shouldEmitRms(nowMs = 1085L, lastEmitMs = 1000L))
        assertTrue(MicStabilityPolicy.shouldEmitRms(nowMs = 1200L, lastEmitMs = 1000L))
    }

    @Test
    fun safeMaxRecordingSecondsIsBounded() {
        assertTrue(MicStabilityPolicy.SAFE_MAX_RECORDING_SECONDS in 20..45)
    }

    @Test
    fun voiceprintVerifyHandlesSilentPcmWithoutCastException() {
        val dummyEmbedding = List(VoiceprintEngine.EMBEDDING_DIM) { idx ->
            if (idx == 0) 1f else 0f
        }
        val profile = VoiceProfile(
            id = "vp_test",
            name = "Boss",
            isOwner = true,
            embedding = dummyEmbedding,
            sampleCount = 3,
            enabled = true,
            createdAtMs = 1L
        )
        val silentPcm = ShortArray(1600) // 100ms silence
        val result = VoiceprintEngine.verify(silentPcm, listOf(profile), VoiceLockSensitivity.BALANCED)
        assertFalse(result.matched)
        assertEquals(0f, result.bestScore, 0.0001f)
    }
}
