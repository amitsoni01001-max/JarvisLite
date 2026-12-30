package com.jarvislite.app

import com.jarvislite.app.ai.ShortReplyFormatter
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.voice.JarvisVoiceSelector
import com.jarvislite.app.voice.VoiceCandidate
import com.jarvislite.app.voice.VoiceGender
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V96VoicePersonaTest {

    @Test
    fun classifiesFemaleAndMaleVoicesWithoutSubstringConfusion() {
        assertEquals(VoiceGender.FEMALE, JarvisVoiceSelector.classifyVoiceGender("hi-in-x-hia-local"))
        assertEquals(VoiceGender.FEMALE, JarvisVoiceSelector.classifyVoiceGender("hi-in-x-hid-network"))
        assertEquals(VoiceGender.FEMALE, JarvisVoiceSelector.classifyVoiceGender("en-in-x-ena-local"))
        assertEquals(VoiceGender.FEMALE, JarvisVoiceSelector.classifyVoiceGender("en-in-x-ahp-local"))
        assertEquals(VoiceGender.FEMALE, JarvisVoiceSelector.classifyVoiceGender("en-gb-x-fis#female_2-local"))
        assertEquals(VoiceGender.FEMALE, JarvisVoiceSelector.classifyVoiceGender("custom-sangeeta", setOf("female")))

        assertEquals(VoiceGender.MALE, JarvisVoiceSelector.classifyVoiceGender("hi-in-x-hie-local"))
        assertEquals(VoiceGender.MALE, JarvisVoiceSelector.classifyVoiceGender("hi-in-x-hic-local"))
        assertEquals(VoiceGender.MALE, JarvisVoiceSelector.classifyVoiceGender("hi-in-x-cfn#male_3-local"))
        assertEquals(VoiceGender.MALE, JarvisVoiceSelector.classifyVoiceGender("en-in-x-end-local"))
        assertEquals(VoiceGender.MALE, JarvisVoiceSelector.classifyVoiceGender("en-in-x-ene-local"))
        assertEquals(VoiceGender.MALE, JarvisVoiceSelector.classifyVoiceGender("voice-x", setOf("male")))

        assertEquals(VoiceGender.UNKNOWN, JarvisVoiceSelector.classifyVoiceGender("hi-in-x-zzz-local"))
    }

    @Test
    fun ranksInstalledFemaleVoicesAboveMaleAndIgnoresNotInstalled() {
        val hiCandidates = listOf(
            VoiceCandidate("hi-in-x-hie-local", "hi", "IN", 500, isNetwork = false),
            VoiceCandidate("hi-in-x-hic-local", "hi", "IN", 500, isNetwork = false),
            VoiceCandidate("hi-in-x-cfn#male_3-local", "hi", "IN", 500, isNetwork = false),
            VoiceCandidate("hi-in-x-hid-local", "hi", "IN", 400, isNetwork = false, features = setOf("notInstalled")),
            VoiceCandidate("hi-in-x-hia-local", "hi", "IN", 400, isNetwork = false),
            VoiceCandidate("en-in-x-ena-local", "en", "IN", 500, isNetwork = false)
        )
        val hiRanked = JarvisVoiceSelector.rankFemaleVoices(hiCandidates, "hi", "IN")
        assertEquals("hi-in-x-hia-local", hiRanked.first().name)
        assertFalse(hiRanked.any { it.name == "hi-in-x-hid-local" })
        assertFalse(hiRanked.any { it.name == "en-in-x-ena-local" })

        val enCandidates = listOf(
            VoiceCandidate("en-in-x-end-local", "en", "IN", 500, isNetwork = false),
            VoiceCandidate("en-in-x-ene-local", "en", "IN", 500, isNetwork = false),
            VoiceCandidate("en-in-x-ahp-local", "en", "IN", 400, isNetwork = false),
            VoiceCandidate("en-in-x-ena-local", "en", "IN", 400, isNetwork = false)
        )
        val enRanked = JarvisVoiceSelector.rankFemaleVoices(enCandidates, "en", "IN")
        assertEquals("en-in-x-ena-local", enRanked.first().name)
        assertEquals("en-in-x-ahp-local", enRanked[1].name)

        val femaleLabel = JarvisVoiceSelector.friendlyVoiceLabel("hi-in-x-hia-local", VoiceGender.FEMALE, true)
        assertEquals("Hindi Female · hia", femaleLabel)
        val (fPitch, fRate) = JarvisVoiceSelector.recommendedPitchAndRate(VoiceGender.FEMALE)
        assertTrue(fPitch in 1.0f..1.08f && fRate in 0.90f..1.0f)
    }

    @Test
    fun polishesMixedHinglishTextSmoothlyForHindiTts() {
        val polishedHi = JarvisVoiceSelector.polishTextForSpeech(
            "Sir, J.A.R.V.I.S. ne YouTube ON kiya aur Volume 50% (1/2) set kiya.",
            isHindi = true
        )
        assertTrue(polishedHi.contains("सर"))
        assertTrue(polishedHi.contains("जार्विस"))
        assertTrue(polishedHi.contains("यूट्यूब"))
        assertTrue(polishedHi.contains("चालू"))
        assertTrue(polishedHi.contains("आवाज़"))
        assertTrue(polishedHi.contains("50 प्रतिशत"))
        assertTrue(polishedHi.contains("2 में से 1"))

        val polishedEn = JarvisVoiceSelector.polishTextForSpeech(
            "Vol+ (2/4) Cast ON",
            isHindi = false
        )
        assertEquals("volume up 2 of 4 screen cast on", polishedEn)
    }

    @Test
    fun shortReplyFormatterPreservesIronManPersonaAndTwoSentences() {
        assertEquals(
            "जी सर, सभी सिस्टम तैयार हैं।",
            ShortReplyFormatter.compress("जी सर, सभी सिस्टम तैयार हैं।", maxWords = 12, maxChars = 80)
        )
        assertEquals(
            "Right away, Sir.",
            ShortReplyFormatter.compress("Okay, Right away, Sir.", maxWords = 10, maxChars = 60)
        )

        val twoSentence = ShortReplyFormatter.formatNaturalActionReply(
            action = ActionType.NONE,
            target = "",
            fallbackReply = "All systems are operational, Sir. Battery health is optimal for your schedule.",
            localeTag = "en-IN"
        )
        assertTrue(twoSentence.contains("operational, Sir."))
        assertTrue(twoSentence.contains("Battery health is optimal"))

        val hiReply = ShortReplyFormatter.formatNaturalActionReply(
            action = ActionType.SCREEN_ACTION,
            target = "go_back",
            fallbackReply = "Back.",
            localeTag = "hi-IN"
        )
        assertTrue(hiReply.contains("जी सर") && hiReply.contains("आ गई हूँ"))

        val customNamed = ShortReplyFormatter.formatNaturalActionReply(
            action = ActionType.TOGGLE_FLASHLIGHT,
            target = "on",
            fallbackReply = "Torch on.",
            localeTag = "hi-IN",
            preferredAddress = "अमित जी"
        )
        assertTrue(customNamed.contains("अमित जी") && !customNamed.contains("सर"))
    }
}
