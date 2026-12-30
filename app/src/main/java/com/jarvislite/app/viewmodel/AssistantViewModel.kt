package com.jarvislite.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.core.JarvisEngine
import com.jarvislite.app.model.LogLevel
import com.jarvislite.app.model.SpeechLocaleOption
import com.jarvislite.app.model.VoiceCaptureMode
import kotlinx.coroutines.flow.StateFlow

/**
 * Thin ViewModel delegating directly to the app-scoped JarvisEngine singleton so
 * MainActivity and JarvisOverlayService remain 100% synchronized in real time.
 */
class AssistantViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = JarvisEngine.getInstance(application)
    val uiState: StateFlow<AssistantUiState> = engine.state

    fun setUiInForeground(inForeground: Boolean) = engine.setUiInForeground(inForeground)

    fun refreshSystemStatuses() = engine.refreshSystemStatuses()

    fun onTextInputChange(value: String) = engine.onTextInputChange(value)

    fun onLocaleChange(locale: SpeechLocaleOption) = engine.onLocaleChange(locale)

    fun setVoiceCaptureMode(mode: VoiceCaptureMode) = engine.setVoiceCaptureMode(mode)

    fun toggleFastLocalMode(enabled: Boolean) = engine.toggleFastLocalMode(enabled)

    fun toggleHandsFreeMode(enabled: Boolean) = engine.toggleHandsFreeMode(enabled)

    fun toggleMute() = engine.toggleMute()

    fun toggleStarkHudTheme(enabled: Boolean) = engine.toggleStarkHudTheme(enabled)

    fun setScreenCastEnabled(enabled: Boolean): Boolean = engine.setScreenCastEnabled(enabled)

    fun replayLatestReply() = engine.replayLatestReply()

    fun toggleVoiceListening() = engine.toggleVoiceListening()

    fun startVoiceListening() = engine.startVoiceListening()

    fun stopVoiceListening() = engine.stopVoiceListening()

    fun handleSystemVoiceResult(transcript: String) {
        engine.handleExternalTranscript(transcript, "google-mic-popup")
    }

    fun submitTextCommand() = engine.submitTextCommand()

    fun runQuickCommand(command: String) = engine.runQuickCommand(command)

    fun confirmPendingAction() = engine.confirmPendingAction()

    fun disableConfirmAllAndExecutePending() = engine.disableConfirmAllAndExecutePending()

    fun dismissPendingAction() = engine.dismissPendingAction()

    fun triggerEmergencyKillSwitch() = engine.triggerEmergencyKillSwitch()

    fun clearLogs() = engine.clearLogs()

    fun clearConversationHistory() = engine.clearConversationHistory()

    fun clearSavedNotes() = engine.clearSavedNotes()

    fun setCustomInstructionsEnabled(enabled: Boolean) = engine.setCustomInstructionsEnabled(enabled)

    fun addCustomInstruction(text: String) = engine.addCustomInstruction(text)

    fun updateCustomInstruction(id: String, newText: String) = engine.updateCustomInstruction(id, newText)

    fun toggleCustomInstruction(id: String) = engine.toggleCustomInstruction(id)

    fun deleteCustomInstruction(id: String) = engine.deleteCustomInstruction(id)

    fun clearCustomInstructions() = engine.clearCustomInstructions()

    fun saveSettings(apiKey: String, modelName: String, confirmAll: Boolean) =
        engine.saveSettings(apiKey, modelName, confirmAll)

    fun clearApiKey() = engine.clearApiKey()

    fun testApiConnection(apiKey: String, modelName: String) =
        engine.testApiConnection(apiKey, modelName)

    fun resetApiTestResult() = engine.resetApiTestResult()

    fun logUiMessage(level: LogLevel, message: String) = engine.logUiMessage(level, message)
}
