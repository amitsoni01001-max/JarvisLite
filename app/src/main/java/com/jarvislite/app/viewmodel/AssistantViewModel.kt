package com.jarvislite.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.core.JarvisEngine
import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.AppLockTimeout
import com.jarvislite.app.model.LogLevel
import com.jarvislite.app.model.NoiseCancellationLevel
import com.jarvislite.app.model.SpeechLocaleOption
import com.jarvislite.app.model.SpeechPauseMode
import com.jarvislite.app.model.VoiceCaptureMode
import com.jarvislite.app.model.VoiceLockSensitivity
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

    fun triggerVoiceScreenshot() = engine.triggerVoiceScreenshot()

    fun toggleScreenRecording() = engine.toggleScreenRecording()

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

    fun cancelCurrentCommand() = engine.cancelCurrentCommand()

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

    // --- v9.3 Actionable Jarvis Operating Manual ---
    fun setOperatingManualEnabled(enabled: Boolean) = engine.setOperatingManualEnabled(enabled)

    fun setOperatingManualCustomText(text: String) = engine.setOperatingManualCustomText(text)

    // --- v9.4 3D Holographic Core Design & Phase Colors ---
    fun setColorPreset(preset: com.jarvislite.app.model.JarvisColorPreset) = engine.setColorPreset(preset)

    fun setPhaseCoreColor(phase: com.jarvislite.app.model.JarvisVisualPhase, argb: Long) =
        engine.setPhaseCoreColor(phase, argb)

    fun setPhaseOrbitColor(phase: com.jarvislite.app.model.JarvisVisualPhase, argb: Long) =
        engine.setPhaseOrbitColor(phase, argb)

    fun resetCoreColors() = engine.resetCoreColors()

    // --- v9.0 Voice Lock & Noise Cancellation ---
    fun setVoiceLockEnabled(enabled: Boolean) = engine.setVoiceLockEnabled(enabled)

    fun setVoiceLockSensitivity(sensitivity: VoiceLockSensitivity) = engine.setVoiceLockSensitivity(sensitivity)

    fun startVoiceEnrollment(speakerName: String, isOwner: Boolean) =
        engine.startVoiceEnrollment(speakerName, isOwner)

    fun recordNextEnrollmentSample() = engine.recordNextEnrollmentSample()

    fun cancelVoiceEnrollment() = engine.cancelVoiceEnrollment()

    fun toggleVoiceProfile(id: String) = engine.toggleVoiceProfile(id)

    fun deleteVoiceProfile(id: String) = engine.deleteVoiceProfile(id)

    fun setNoiseCancellationLevel(level: NoiseCancellationLevel) = engine.setNoiseCancellationLevel(level)

    fun setWakeWordAutoListenOnly(enabled: Boolean) = engine.setWakeWordAutoListenOnly(enabled)

    // --- v9.2 Toggleable Cancel Button, Long-Speech Pause Patience & Hey Jarvis Wake-Word ---
    fun setShowCancelCommandButton(show: Boolean) = engine.setShowCancelCommandButton(show)

    fun setSpeechPauseMode(mode: SpeechPauseMode) = engine.setSpeechPauseMode(mode)

    fun setWakeWordAlwaysOn(enabled: Boolean) = engine.setWakeWordAlwaysOn(enabled)

    // --- v9.0 Command Pattern Learning & Turbo Speed ---
    fun setPatternLearningEnabled(enabled: Boolean) = engine.setPatternLearningEnabled(enabled)

    fun setTurboSpeedMode(enabled: Boolean) = engine.setTurboSpeedMode(enabled)

    fun teachCustomPattern(phrase: String, action: ActionType, target: String) =
        engine.teachCustomPattern(phrase, action, target)

    fun togglePinPattern(id: String) = engine.togglePinPattern(id)

    fun deleteLearnedPattern(id: String) = engine.deleteLearnedPattern(id)

    fun clearLearnedPatterns() = engine.clearLearnedPatterns()

    // --- v9.0 App Lock (Fingerprint + Multi-User Passcode) ---
    fun unlockWithPasscode(pin: String): Pair<Boolean, String> = engine.unlockWithPasscode(pin)

    fun unlockWithBiometric() = engine.unlockWithBiometric()

    fun verifyOwnerPasscode(pin: String): Boolean = engine.verifyOwnerPasscode(pin)

    fun lockAppNow() = engine.lockAppNow()

    fun onAppBackgrounded() = engine.onAppBackgrounded()

    fun onAppResumed(suppressAutoLock: Boolean) = engine.onAppResumed(suppressAutoLock)

    fun setAppLockEnabled(enabled: Boolean): Pair<Boolean, String> = engine.setAppLockEnabled(enabled)

    fun setFingerprintUnlockEnabled(enabled: Boolean) = engine.setFingerprintUnlockEnabled(enabled)

    fun setAppLockTimeout(timeout: AppLockTimeout) = engine.setAppLockTimeout(timeout)

    fun setOwnerPasscode(pin: String, ownerName: String): Pair<Boolean, String> =
        engine.setOwnerPasscode(pin, ownerName)

    fun addAllowedPasscodeUser(name: String, pin: String): Pair<Boolean, String> =
        engine.addAllowedPasscodeUser(name, pin)

    fun toggleAllowedPasscodeUser(id: String) = engine.toggleAllowedPasscodeUser(id)

    fun deleteAllowedPasscodeUser(id: String) = engine.deleteAllowedPasscodeUser(id)

    fun saveSettings(apiKey: String, modelName: String, confirmAll: Boolean) =
        engine.saveSettings(apiKey, modelName, confirmAll)

    fun clearApiKey() = engine.clearApiKey()

    fun testApiConnection(apiKey: String, modelName: String) =
        engine.testApiConnection(apiKey, modelName)

    fun resetApiTestResult() = engine.resetApiTestResult()

    fun logUiMessage(level: LogLevel, message: String) = engine.logUiMessage(level, message)
}
