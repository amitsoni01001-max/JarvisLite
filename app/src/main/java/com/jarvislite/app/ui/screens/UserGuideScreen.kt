package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.ui.theme.BackgroundLight
import com.jarvislite.app.ui.theme.OutlineLight
import com.jarvislite.app.ui.theme.PrimaryCobalt
import com.jarvislite.app.ui.theme.PrimaryCobaltContainer
import com.jarvislite.app.ui.theme.StatusActiveGreen
import com.jarvislite.app.ui.theme.StatusActiveGreenBg
import com.jarvislite.app.ui.theme.StatusWarningAmber
import com.jarvislite.app.ui.theme.StatusWarningAmberBg
import com.jarvislite.app.ui.theme.SurfaceLight
import com.jarvislite.app.ui.theme.TextPrimary
import com.jarvislite.app.ui.theme.TextSecondary

/**
 * Built-in interactive User Guide with Hinglish / English toggle, live 5-step setup checklist,
 * 1-tap tryable voice/text commands, OEM background & Android 13/14 troubleshooting, and safety info.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserGuideScreen(
    uiState: AssistantUiState,
    onNavigateBack: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleOverlay: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onOpenOemBgPermissions: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onTryCommand: (String) -> Unit
) {
    var isHinglish by rememberSaveable { mutableStateOf(true) }

    Scaffold(
        containerColor = BackgroundLight,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceLight,
                    titleContentColor = TextPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                },
                title = {
                    Text(
                        text = if (isHinglish) "User Guide (Hindi / Eng)" else "User Guide",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                },
                actions = {
                    FilterChip(
                        selected = isHinglish,
                        onClick = { isHinglish = !isHinglish },
                        label = {
                            Text(
                                text = if (isHinglish) "Hinglish" else "English",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Section 1: Live 5-Step Setup Checklist
            GuideCard(
                title = if (isHinglish) "1. Live 5-Step Setup Checklist" else "1. Live 5-Step Setup Checklist",
                subtitle = if (isHinglish) {
                    "Neeche diye 5 steps green kar lein — phir JarvisLite foreground aur background dono me smooth chalega."
                } else {
                    "Complete these 5 steps so JarvisLite listens reliably in both foreground and background."
                }
            ) {
                ChecklistRow(
                    step = "1",
                    title = if (isHinglish) "Microphone Permission" else "Microphone Permission",
                    desc = if (isHinglish) {
                        "Voice sunne ke liye zaroori hai."
                    } else {
                        "Required for Direct Audio and speech capture."
                    },
                    done = uiState.micPermissionGranted,
                    actionLabel = if (isHinglish) "Grant Mic" else "Grant Mic",
                    onAction = onRequestMicPermission
                )
                HorizontalDivider(color = OutlineLight.copy(alpha = 0.45f))
                ChecklistRow(
                    step = "2",
                    title = if (isHinglish) "Gemini API Key (Free)" else "Gemini API Key (Free)",
                    desc = if (isHinglish) {
                        "aistudio.google.com/apikey se free key le kar Settings me save karein. Isse Gemini Direct Audio & AI chat chalu hoga."
                    } else {
                        "Create a free key at aistudio.google.com/apikey and save it in Settings to unlock Gemini Direct Audio & AI chat."
                    },
                    done = uiState.apiKeyConfigured,
                    actionLabel = if (isHinglish) "Open Settings" else "Open Settings",
                    onAction = onOpenSettings
                )
                HorizontalDivider(color = OutlineLight.copy(alpha = 0.45f))
                ChecklistRow(
                    step = "3",
                    title = if (isHinglish) "Floating Jarvis Orb" else "Floating Jarvis Orb",
                    desc = if (isHinglish) {
                        "YouTube, Chrome ya kisi bhi app ke upar bolne ke liye 'Display over other apps' allow karke Orb start karein."
                    } else {
                        "Allow 'Display over other apps' and start the floating orb to talk over YouTube, Chrome, or other apps."
                    },
                    done = uiState.isOverlayRunning,
                    actionLabel = if (uiState.isOverlayRunning) "Stop Orb" else "Start Orb",
                    onAction = onToggleOverlay
                )
                HorizontalDivider(color = OutlineLight.copy(alpha = 0.45f))
                ChecklistRow(
                    step = "4",
                    title = if (isHinglish) "Unrestricted Background (Battery)" else "Unrestricted Background (Battery)",
                    desc = if (isHinglish) {
                        "Xiaomi, Vivo, Oppo, Realme aur Samsung background service band kar dete hain — isse 'No restrictions' par rakhein."
                    } else {
                        "Exempt JarvisLite from battery optimization so Xiaomi, Vivo, Oppo, Realme, and Samsung don't kill the background orb."
                    },
                    done = uiState.batteryOptimizationIgnored,
                    actionLabel = if (isHinglish) "Fix Background" else "Fix Background",
                    onAction = onRequestBatteryExemption
                )
                HorizontalDivider(color = OutlineLight.copy(alpha = 0.45f))
                ChecklistRow(
                    step = "5",
                    title = if (isHinglish) "Accessibility Service (Screen Click/Scroll)" else "Accessibility Service (Screen Click/Scroll)",
                    desc = if (isHinglish) {
                        "Android 13/14 tip: Agar 'Restricted setting' aaye to Phone Settings -> Apps -> JarvisLite -> ⋮ (top right) -> Allow restricted settings dabayein!"
                    } else {
                        "Android 13/14 tip: If blocked by 'Restricted setting', go to App Info -> ⋮ (top right) -> Allow restricted settings first."
                    },
                    done = uiState.accessibilityServiceConnected,
                    actionLabel = if (isHinglish) "Open A11y" else "Open A11y",
                    onAction = onOpenAccessibilitySettings
                )
            }

            // Section 2: 1-Tap Tryable Commands
            GuideCard(
                title = if (isHinglish) "2. Commands (Tap karke turant try karein)" else "2. Example Commands (Tap to Run)",
                subtitle = if (isHinglish) {
                    "Kisi bhi chip par tap karein — JarvisLite Home par jaakar turant execute karega."
                } else {
                    "Tap any example chip to jump to Home and execute it immediately."
                }
            ) {
                CommandGroup(
                    heading = if (isHinglish) "Apps & YouTube" else "Apps & YouTube",
                    commands = listOf(
                        "YouTube kholo",
                        "open whatsapp",
                        "play Kesariya on youtube"
                    ),
                    onTryCommand = onTryCommand
                )
                CommandGroup(
                    heading = if (isHinglish) "Timers & Alarms" else "Timers & Alarms",
                    commands = listOf(
                        "5 minute timer",
                        "5 मिनट का टाइमर",
                        "सुबह 7 बजे का अलार्म"
                    ),
                    onTryCommand = onTryCommand
                )
                CommandGroup(
                    heading = if (isHinglish) "Device Controls" else "Device Controls",
                    commands = listOf(
                        "torch on",
                        "torch off",
                        "volume up",
                        "volume down",
                        "battery kitni hai",
                        "wifi settings open"
                    ),
                    onTryCommand = onTryCommand
                )
                CommandGroup(
                    heading = if (isHinglish) "Call, WhatsApp & Screen (Confirmation Card)" else "Call, WhatsApp & Screen (Confirmed)",
                    commands = listOf(
                        "Mom ko call karo",
                        "Rahul ko whatsapp message reaching soon",
                        "scroll down",
                        "go back"
                    ),
                    onTryCommand = onTryCommand
                )
                CommandGroup(
                    heading = if (isHinglish) "AI Q&A (Gemini Key needed)" else "AI Q&A (Gemini Key needed)",
                    commands = listOf(
                        "Ek chhota funny joke sunao",
                        "Explain black holes in simple Hinglish"
                    ),
                    onTryCommand = onTryCommand
                )
            }

            // Section 3: Voice & Background Troubleshooting
            Surface(
                color = SurfaceLight,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, OutlineLight.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = null,
                            tint = PrimaryCobalt,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isHinglish) "3. Voice & Background Troubleshooting" else "3. Voice & Background Troubleshooting",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    TipBlock(
                        title = if (isHinglish) "Mic / Voice command nahi sun raha?" else "Voice command not listening?",
                        body = if (isHinglish) {
                            "Settings -> Voice Engine me 'Gemini Direct Audio' (ya Auto + saved API key) rakhein. v4.0 me MIC source + soft-speech auto-gain boost + AudioFocus (YouTube/music pause) lagaya gaya hai. Start beep ke turant baad bolein — rukne par 1.2s me auto-submit hota hai. Model retired (404) ho jaye to app khud gemini-3.5-flash-lite / gemini-3.8-flash par auto-switch kar deta hai."
                        } else {
                            "Keep Voice Engine set to 'Gemini Direct Audio' (or Auto with a saved API key). v4.0 uses AudioSource.MIC with auto-gain boost and AudioFocus (pauses music/YouTube while recording). Speak after the beep — it auto-submits after 1.2s silence. Retired 404 models auto-migrate to gemini-3.5-flash-lite / gemini-3.8-flash."
                        }
                    )

                    TipBlock(
                        title = if (isHinglish) "Naya Floating Command HUD (Background)" else "New Floating Command HUD (Background)",
                        body = if (isHinglish) {
                            "Floating Orb ab screen edge par snap hota hai. Orb ke neeche 'HUD' chip dabayein — bina app khole Speak, Auto-Listen, Mute, Kill, Torch, Vol+/-, Battery, Back, Home, Scroll aur Open App turant milenge!"
                        } else {
                            "The Floating Orb now magnetically snaps to screen edges. Tap the 'HUD' chip below it for Speak, Auto-Listen, Mute, Kill, Torch, Vol+/-, Battery, Back, Home, Scroll, and Open App without leaving your current app!"
                        }
                    )

                    TipBlock(
                        title = if (isHinglish) "Xiaomi / HyperOS / Realme / Vivo Background Fix" else "Xiaomi / HyperOS / Realme / Vivo Background Fix",
                        body = if (isHinglish) {
                            "1) Step 4 se Battery Optimization off karein.\n2) Neeche button se App Info / Other Permissions khol kar 'Display pop-up windows while running in the background' aur 'Autostart' ON karein.\n3) Notification shade me Speak / Auto ON-OFF / Stop Orb buttons bhi milte hain."
                        } else {
                            "1) Disable battery optimization using Step 4.\n2) Tap the button below to enable 'Display pop-up windows while running in the background' and 'Autostart'.\n3) You can also control Speak / Auto ON-OFF / Stop Orb right from the persistent notification."
                        }
                    )

                    Button(
                        onClick = onOpenOemBgPermissions,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryCobalt),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isHinglish) {
                                "Open OEM Pop-up & Autostart Permissions"
                            } else {
                                "Open OEM Pop-up & Autostart Permissions"
                            },
                            fontSize = 11.5.sp,
                            color = Color.White
                        )
                    }

                    TipBlock(
                        title = if (isHinglish) "Exact error kahan dikhega?" else "Where to see exact errors?",
                        body = if (isHinglish) {
                            "Background me error red Floating Orb pill ya HUD box par dikhta hai. App ke andar neeche 'DEBUG CONSOLE -> Logs' par tap karke poora Speech -> Brain -> JSON -> Exec status dekh sakte hain."
                        } else {
                            "In the background, exact errors appear in the red Floating Orb pill or HUD box. Inside the app, tap 'DEBUG CONSOLE -> Logs' to inspect Speech, Brain, JSON, and Execution steps."
                        }
                    )
                }
            }

            // Section 4: Safety & Privacy Guardrails
            Surface(
                color = StatusActiveGreenBg,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StatusActiveGreen.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = StatusActiveGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isHinglish) "4. Safety & Privacy Guardrails" else "4. Safety & Privacy Guardrails",
                            style = MaterialTheme.typography.titleMedium,
                            color = StatusActiveGreen
                        )
                    }
                    Text(
                        text = if (isHinglish) {
                            "• PhonePe, Google Pay, Paytm, BHIM, CRED aur sabhi major Indian banking apps hardcoded blocklist me hain — unke khulte hi Accessibility pause ho jata hai (Orb red '!' dikhata hai).\n• Calls, WhatsApp messages, screen clicks/scrolls aur sensitive apps kholne se pehle visible confirmation card aata hai.\n• Emergency Stop: App ka red Stop button dabayein ya Floating Orb ko 0.75s long-press karein.\n• Aapki Gemini API key EncryptedSharedPreferences me sirf aapke phone par rehti hai."
                        } else {
                            "• PhonePe, Google Pay, Paytm, BHIM, CRED, and major Indian banking apps are hardcoded in the blocklist — Accessibility immediately ignores all screen reading/clicks (Orb shows red '!').\n• Calls, WhatsApp messages, screen actions, and sensitive apps always require explicit on-screen confirmation.\n• Emergency Stop: Tap the red Stop button or long-press the Floating Orb for 0.75s.\n• Your Gemini API key is stored locally via EncryptedSharedPreferences and never hardcoded."
                        },
                        fontSize = 12.sp,
                        color = TextPrimary,
                        lineHeight = 17.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun GuideCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = SurfaceLight,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, OutlineLight.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = TextSecondary
            )
            content()
        }
    }
}

@Composable
private fun ChecklistRow(
    step: String,
    title: String,
    desc: String,
    done: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (done) StatusActiveGreen else StatusWarningAmber,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "$step. $title",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Text(
                text = desc,
                fontSize = 11.5.sp,
                color = TextSecondary,
                lineHeight = 15.5.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (done) {
            Surface(
                color = StatusActiveGreenBg,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "Done",
                    color = StatusActiveGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        } else {
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCobalt),
                shape = RoundedCornerShape(8.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 10.dp,
                    vertical = 4.dp
                ),
                modifier = Modifier.height(30.dp)
            ) {
                Text(text = actionLabel, fontSize = 10.5.sp, color = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommandGroup(
    heading: String,
    commands: List<String>,
    onTryCommand: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = heading,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = PrimaryCobalt
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            commands.forEach { cmd ->
                AssistChip(
                    onClick = { onTryCommand(cmd) },
                    label = { Text(cmd, fontSize = 11.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = PrimaryCobalt,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun TipBlock(title: String, body: String) {
    Surface(
        color = PrimaryCobaltContainer.copy(alpha = 0.35f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Text(
                text = body,
                fontSize = 11.5.sp,
                color = TextSecondary,
                lineHeight = 16.sp
            )
        }
    }
}
