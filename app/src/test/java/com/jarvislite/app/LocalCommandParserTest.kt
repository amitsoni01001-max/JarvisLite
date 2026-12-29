package com.jarvislite.app

import com.jarvislite.app.ai.LocalCommandParser
import com.jarvislite.app.model.ActionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LocalCommandParserTest {

    @Test
    fun parsesFlashlightInEnglishHinglishAndHindi() {
        assertEquals(ActionType.TOGGLE_FLASHLIGHT, LocalCommandParser.parse("torch on")?.action)
        assertEquals("on", LocalCommandParser.parse("flashlight jalao")?.target)
        assertEquals("off", LocalCommandParser.parse("टॉर्च बंद करो")?.target)
    }

    @Test
    fun parsesVolumeControls() {
        assertEquals("up", LocalCommandParser.parse("volume up")?.target)
        assertEquals("down", LocalCommandParser.parse("awaz kam karo")?.target)
        assertEquals("mute", LocalCommandParser.parse("volume mute")?.target)
        assertEquals("set:50", LocalCommandParser.parse("volume 50 percent karo")?.target)
    }

    @Test
    fun parsesOpenAppInHindiAndHinglish() {
        val yt = LocalCommandParser.parse("यूट्यूब खोलो")
        assertNotNull(yt)
        assertEquals(ActionType.OPEN_APP, yt!!.action)
        assertEquals("youtube", yt.target)

        val wa = LocalCommandParser.parse("open whatsapp please")
        assertEquals(ActionType.OPEN_APP, wa?.action)
        assertEquals("whatsapp", wa?.target)
    }

    @Test
    fun parsesTimerAlarmYouTubeAndStatus() {
        val timer = LocalCommandParser.parse("5 मिनट का टाइमर")
        assertEquals(ActionType.SET_TIMER, timer?.action)
        assertEquals("300", timer?.target)

        val alarm = LocalCommandParser.parse("सुबह 7 बजे का अलार्म")
        assertEquals(ActionType.SET_ALARM, alarm?.action)
        assertEquals("07:00", alarm?.target)

        val ytPlay = LocalCommandParser.parse("play Kesariya on youtube")
        assertEquals(ActionType.PLAY_YOUTUBE, ytPlay?.action)
        assertEquals("kesariya", ytPlay?.target)

        val battery = LocalCommandParser.parse("battery kitni hai")
        assertEquals(ActionType.DEVICE_STATUS, battery?.action)
    }

    @Test
    fun parsesCallWhatsAppSettingsAndScreenActions() {
        assertEquals(ActionType.MAKE_CALL, LocalCommandParser.parse("Mom ko call karo")?.action)
        assertEquals(ActionType.SEND_WHATSAPP, LocalCommandParser.parse("Rahul ko whatsapp message reaching soon")?.action)
        assertEquals(ActionType.OPEN_SETTINGS, LocalCommandParser.parse("wifi settings open")?.action)
        assertEquals("scroll_down", LocalCommandParser.parse("neeche scroll karo")?.target)
        assertEquals("click_text:Subscribe", LocalCommandParser.parse("click Subscribe")?.target)
    }

    @Test
    fun parsesV5CameraMediaMapsNotesAndSystemStatus() {
        assertEquals("selfie", LocalCommandParser.parse("selfie lo")?.target)
        assertEquals(ActionType.OPEN_CAMERA, LocalCommandParser.parse("video record karo")?.action)
        assertEquals("next", LocalCommandParser.parse("next song")?.target)
        assertEquals("previous", LocalCommandParser.parse("pichla gaana")?.target)
        assertEquals("pause", LocalCommandParser.parse("pause music")?.target)
        assertEquals("India Gate", LocalCommandParser.parse("India Gate ka rasta")?.target)
        assertEquals("Delhi Airport", LocalCommandParser.parse("navigate to Delhi Airport")?.target)
        assertEquals("add:buy milk", LocalCommandParser.parse("note likho buy milk")?.target)
        assertEquals("read", LocalCommandParser.parse("mere notes dikhao")?.target)
        assertEquals("date", LocalCommandParser.parse("aaj ki tareekh")?.target)
        assertEquals("system", LocalCommandParser.parse("system status")?.target)
    }

    @Test
    fun leavesGeneralConversationForGemini() {
        assertNull(LocalCommandParser.parse("Tell me a funny joke about developers"))
        assertNull(LocalCommandParser.parse("Aaj ka weather kaisa lag raha hai?"))
    }
}
