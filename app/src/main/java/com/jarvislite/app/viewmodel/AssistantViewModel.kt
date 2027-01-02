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
    val voiceRmsFlow: StateFlow<Float> = engine.voiceRmsFlow

    fun setUiInForeground(inForeground: Boolean) = engine.setUiInForeground(inForeground)

    fun refreshSystemStatuses() = engine.refreshSystemStatuses()

    fun onTextInputChange(value: String) = engine.onTextInputChange(value)

    fun onLocaleChange(locale: SpeechLocaleOption) = engine.onLocaleChange(locale)

    fun setVoiceCaptureMode(mode: VoiceCaptureMode) = engine.setVoiceCaptureMode(mode)

    fun toggleFastLocalMode(enabled: Boolean) = engine.toggleFastLocalMode(enabled)

    fun toggleHandsFreeMode(enabled: Boolean) = engine.toggleHandsFreeMode(enabled)

    fun ensureAutoListenActiveIfIdle() = engine.ensureAutoListenActiveIfIdle()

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

    // --- v9.6 Gemini-Style Step-by-Step Task Tracker ---
    fun startGuidedTask(taskGoal: String) = engine.startGuidedTask(taskGoal)

    fun dismissActiveTaskPlan() = engine.dismissActiveTaskPlan()

    fun rerunTaskPlan(goal: String) = engine.rerunTaskPlan(goal)

    // --- v9.6 Iron Man Female J.A.R.V.I.S. Voice Controls ---
    fun testJarvisVoice() = engine.testJarvisVoice()

    fun cycleFemaleTtsVoice() = engine.cycleFemaleTtsVoice()

    // --- v9.7 Task Retry/Skip, Voice Task, Personal Linked Apps & Orb HUD Customizer ---
    fun startVoiceGuidedTask() = engine.startVoiceGuidedTask()

    fun retryFailedTaskStep() = engine.retryFailedTaskStep()

    fun skipFailedTaskStep() = engine.skipFailedTaskStep()

    fun loadInstalledAppsForLinking() = engine.loadInstalledAppsForLinking()

    fun linkPersonalApp(
        packageName: String,
        appName: String,
        alias: String,
        allowReadInfo: Boolean,
        allowControl: Boolean,
        usageNotes: String,
        pinnedToOrb: Boolean,
        syncNotifications: Boolean = true,
        autoCacheOnVisit: Boolean = true,
        dataEndpointUrl: String = "",
        dataEndpointHeader: String = ""
    ): Pair<Boolean, String> = engine.linkPersonalApp(
        packageName = packageName,
        appName = appName,
        alias = alias,
        allowReadInfo = allowReadInfo,
        allowControl = allowControl,
        usageNotes = usageNotes,
        pinnedToOrb = pinnedToOrb,
        syncNotifications = syncNotifications,
        autoCacheOnVisit = autoCacheOnVisit,
        dataEndpointUrl = dataEndpointUrl,
        dataEndpointHeader = dataEndpointHeader
    )

    fun linkWebDataSource(
        name: String,
        alias: String,
        endpointUrl: String,
        endpointHeader: String,
        usageNotes: String,
        pinnedToOrb: Boolean
    ): Pair<Boolean, String> = engine.linkWebDataSource(
        name = name,
        alias = alias,
        endpointUrl = endpointUrl,
        endpointHeader = endpointHeader,
        usageNotes = usageNotes,
        pinnedToOrb = pinnedToOrb
    )

    fun updateLinkedApp(item: com.jarvislite.app.model.LinkedAppItem) = engine.updateLinkedApp(item)

    fun unlinkPersonalApp(packageName: String) = engine.unlinkPersonalApp(packageName)

    fun openLinkedApp(packageName: String) = engine.openLinkedApp(packageName)

    fun readLinkedAppInfo(packageName: String) = engine.readLinkedAppInfo(packageName)

    fun askAllLinkedAppsBriefing() = engine.answerAllLinkedAppsBriefing("Mere sabhi linked apps aur messages ka update do")

    fun clearLinkedAppVaultData(packageName: String) = engine.clearLinkedAppVaultData(packageName)

    fun updateOrbHudOpacity(percent: Int) = engine.updateOrbHudOpacity(percent)

    fun toggleOrbHudBuiltIn(buttonId: com.jarvislite.app.model.OrbHudButtonId) =
        engine.toggleOrbHudBuiltIn(buttonId)

    fun setOrbHudShowLegend(show: Boolean) = engine.setOrbHudShowLegend(show)

    fun setOrbHudShowTaskChip(show: Boolean) = engine.setOrbHudShowTaskChip(show)

    fun addOrbCustomButton(
        label: String,
        command: String,
        linkedPackage: String = "",
        isTaskMode: Boolean = false
    ) = engine.addOrbCustomButton(label, command, linkedPackage, isTaskMode)

    fun removeOrbCustomButton(id: String) = engine.removeOrbCustomButton(id)

    fun resetOrbHudConfig() = engine.resetOrbHudConfig()

    // --- v9.8 Unified Long Chat & Live Gemini Model Fetcher ---
    fun setChatReplyMode(mode: com.jarvislite.app.model.ChatReplyMode) = engine.setChatReplyMode(mode)

    fun sendChatMessage(message: String, forceTask: Boolean = false) =
        engine.sendChatMessage(message, forceTask)

    fun speakTextNow(text: String) = engine.speakTextNow(text)

    fun stopSpeakingNow() = engine.stopSpeakingNow()

    fun fetchAvailableGeminiModels() = engine.fetchAvailableGeminiModels()

    // --- v9.9 Customizable Reminders, Apple Camera Scanner & Live Screen Cast Q&A ---
    fun addOrUpdateReminder(item: com.jarvislite.app.model.ReminderItem) = engine.addOrUpdateReminder(item)

    fun toggleReminderEnabled(id: String) = engine.toggleReminderEnabled(id)

    fun markReminderCompleted(id: String) = engine.markReminderCompleted(id)

    fun snoozeReminderNow(id: String, customMinutes: Int? = null) = engine.snoozeReminderNow(id, customMinutes)

    fun deleteReminder(id: String) = engine.deleteReminder(id)

    fun updateReminderDefaults(defaults: com.jarvislite.app.model.ReminderDefaults) = engine.updateReminderDefaults(defaults)

    fun analyzeCameraImage(
        jpegBytes: ByteArray,
        question: String,
        mode: com.jarvislite.app.scanner.ScanMode,
        useGoogleSearch: Boolean
    ) = engine.analyzeCameraImage(jpegBytes, question, mode, useGoogleSearch)

    fun clearVisualAnalysis() = engine.clearVisualAnalysis()

    fun askAboutLiveScreen(question: String, useGoogleSearch: Boolean = true, speakSummary: Boolean = true) =
        engine.askAboutLiveScreen(question, useGoogleSearch, speakSummary)

    fun dismissScreenInsight() = engine.dismissScreenInsight()

    fun speakScreenInsightNow() = engine.speakScreenInsightNow()

    fun setPermanentHumorEnabled(enabled: Boolean) = engine.setPermanentHumorEnabled(enabled)

    // --- v10.0 Apple Notes, Voice Dictation & 3D LiDAR Quick Scan ---
    fun addOrUpdateAppleNote(item: com.jarvislite.app.model.AppleNoteItem): com.jarvislite.app.model.AppleNoteItem =
        engine.addOrUpdateAppleNote(item)

    fun deleteAppleNote(id: String) = engine.deleteAppleNote(id)

    fun togglePinAppleNote(id: String) = engine.togglePinAppleNote(id)

    fun startVoiceDictationForNote(noteId: String?) = engine.startVoiceDictationForNote(noteId)

    fun saveTextAsAppleNote(
        title: String,
        body: String,
        folder: com.jarvislite.app.model.NoteFolder = com.jarvislite.app.model.NoteFolder.SCANS
    ): com.jarvislite.app.model.AppleNoteItem = engine.saveTextAsAppleNote(title, body, folder)

    // --- v10.0.6 Advanced Instructions, Tap Training Macros & Gemini Orb Chat ---
    fun addAdvancedCustomInstruction(
        text: String,
        category: com.jarvislite.app.model.InstructionCategory = com.jarvislite.app.model.InstructionCategory.BEHAVIOR,
        triggerPhrase: String = "",
        actionDirective: String = "",
        priority: Int = 1
    ) = engine.addAdvancedCustomInstruction(text, category, triggerPhrase, actionDirective, priority)

    fun updateAdvancedCustomInstruction(
        id: String,
        newText: String,
        category: com.jarvislite.app.model.InstructionCategory? = null,
        triggerPhrase: String? = null,
        actionDirective: String? = null,
        priority: Int? = null
    ) = engine.updateAdvancedCustomInstruction(id, newText, category, triggerPhrase, actionDirective, priority)

    fun testCustomInstruction(item: com.jarvislite.app.model.CustomInstructionItem) =
        engine.testCustomInstruction(item)

    fun startTapTrainingRecording(
        name: String,
        voiceTrigger: String,
        startPackageName: String = "",
        startAppLabel: String = ""
    ) = engine.startTapTrainingRecording(name, voiceTrigger, startPackageName, startAppLabel)

    fun stopTapTrainingRecordingAndSave(): Pair<Boolean, String> = engine.stopTapTrainingRecordingAndSave()

    fun cancelTapTrainingRecording() = engine.cancelTapTrainingRecording()

    fun addManualTapTrainingStep(
        actionKind: String,
        xNorm: Int = 500,
        yNorm: Int = 500,
        label: String = "",
        inputText: String = ""
    ) = engine.addManualTapTrainingStep(actionKind, xNorm, yNorm, label, inputText)

    fun undoLastRecordedTapStep() = engine.undoLastRecordedTapStep()

    fun removeRecordedTapStepAt(index: Int) = engine.removeRecordedTapStepAt(index)

    fun updateRecordedTapStepDelay(index: Int, delayMs: Long) = engine.updateRecordedTapStepDelay(index, delayMs)

    fun runTrainedTapMacro(macroId: String) = engine.runTrainedTapMacro(macroId)

    fun toggleTrainedTapMacro(macroId: String) = engine.toggleTrainedTapMacro(macroId)

    fun deleteTrainedTapMacro(macroId: String) = engine.deleteTrainedTapMacro(macroId)

    fun updateTrainedTapMacro(macro: com.jarvislite.app.model.TrainedTapMacro) = engine.updateTrainedTapMacro(macro)

    fun setOrbChatExpanded(expanded: Boolean) = engine.setOrbChatExpanded(expanded)
}

