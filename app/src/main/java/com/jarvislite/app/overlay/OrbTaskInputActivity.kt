package com.jarvislite.app.overlay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.jarvislite.app.core.JarvisEngine
import com.jarvislite.app.ui.components.GeminiModalMode
import com.jarvislite.app.ui.components.GeminiTaskAndAskScreenModal
import com.jarvislite.app.ui.theme.JarvisLiteTheme

/**
 * Lightweight translucent dialog Activity launched from the Floating Orb HUD,
 * sharing [GeminiTaskAndAskScreenModal] directly with the main app (`HomeScreen`).
 * Supports `MODE_TASK`, `MODE_ASK_SCREEN`, and `MODE_CHAT`.
 */
class OrbTaskInputActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val engine = JarvisEngine.getInstance(applicationContext)
        val initialMode = intent?.getStringExtra(EXTRA_MODE) ?: MODE_TASK

        setContent {
            val state by engine.state.collectAsState()
            JarvisLiteTheme(starkHud = true) {
                GeminiTaskAndAskScreenModal(
                    uiState = state,
                    initialMode = when (initialMode) {
                        MODE_ASK_SCREEN -> GeminiModalMode.ASK_SCREEN
                        MODE_CHAT -> GeminiModalMode.CHAT
                        else -> GeminiModalMode.TASK
                    },
                    onDismiss = { finish() },
                    onStartTask = { engine.startGuidedTask(it) },
                    onStartVoiceTask = { engine.startVoiceGuidedTask() },
                    onAskScreen = { q, useSearch ->
                        engine.askAboutLiveScreen(q, useSearch, speakSummary = true)
                    },
                    onSendChat = { msg ->
                        engine.setOrbChatExpanded(true)
                        engine.sendChatMessage(msg, forceTask = false)
                    },
                    onSelectReplyMode = { engine.setChatReplyMode(it) },
                    onReadLinkedApp = { engine.readLinkedAppInfo(it) },
                    onRerunTask = { engine.rerunTaskPlan(it) }
                )
            }
        }
    }

    companion object {
        const val EXTRA_MODE = "extra_orb_input_mode"
        const val MODE_TASK = "task"
        const val MODE_ASK_SCREEN = "ask_screen"
        const val MODE_CHAT = "chat"
    }
}
