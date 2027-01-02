package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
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
import com.jarvislite.app.ui.theme.LocalStarkHudTheme
import com.jarvislite.app.ui.theme.StarkEmerald
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkSurfaceElevated
import com.jarvislite.app.ui.theme.StatusActiveGreen
import com.jarvislite.app.ui.theme.StatusActiveGreenBg
import com.jarvislite.app.ui.theme.StatusWarningAmber

/**
 * Built-in interactive User Guide with Hinglish / English toggle, live 5-step setup checklist,
 * 1-tap tryable voice/text commands (including v5.0 Mark-85 features), OEM background fixes, and safety info.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserGuideScreen(
    uiState: AssistantUiState,
    onNavigateBack: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleOverlay: () -> Unit,
    onToggleScreenCast: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onOpenOemBgPermissions: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onTryCommand: (String) -> Unit
) {
    val isStark = LocalStarkHudTheme.current
    val colors = MaterialTheme.colorScheme
    val okFg = if (isStark) StarkEmerald else StatusActiveGreen
    val okBg = if (isStark) Color(0xFF062925) else StatusActiveGreenBg
    val warnFg = if (isStark) StarkMarkGold else StatusWarningAmber
    var isHinglish by rememberSaveable { mutableStateOf(true) }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isStark) Color(0xFF040D1C) else colors.surface,
                    titleContentColor = colors.onSurface
                ),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.onSurface
                        )
                    }
                },
                title = {
                    Text(
                        text = "User Guide · v9.9.0",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isStark) colors.primary else colors.onSurface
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
            GuideCard(
                title = "New in v9.8: Gemini 4 & Helium, Auto-Close Orb Tasks, Patient Screen-Wait & Unified Long Chat",
                subtitle = if (isHinglish) {
                    "• Auto-Close Orb Task Card: Task complete ya cancel hone ke 2.2s baad Floating Orb ka task card apne aap band ho jata hai (failed card Retry / Skip ke liye rukta hai).\n• Latest Gemini 4 & Helium Models: Default model ab 'gemini-helium' hai, saath hi 'gemini-4-hydrogen', 'gemini-4-neon', 'gemini-4-carbon', 'gemini-3.8-flash' aur 'gemini-3.5-flash-lite'. Settings → 'Auto-Fetch Models' se Google AI Studio ke live models kabhi bhi laayein!\n• Patient Step-by-Step Task Engine: Ab Jarvis har step se pehle app/screen khulne aur target button/options load hone ka wait karti hai, har screen-change ke baad UI settle hone ka wait karti hai, aur fail hone par 3-pass Live Screen Vision (scroll reveal + already-done check) se recover karti hai.\n• Unified Gemini Long Chat + Tasks: Home par naye 'Chat' button (aur Orb HUD me '💬 Chat') se lambi baat-cheet (detail answers, planning, stories, coding) aur short/multi-step tasks ek hi chat screen me chalayein — Copy, Read aloud (chunked TTS), aur Auto / Short / Long Chat mode switch ke saath!"
                } else {
                    "• Auto-Close Floating Orb Task Card: Completed/canceled task cards auto-dismiss after 2.2s (blocked after 3.5s) while failed cards stay visible for Retry / Skip.\n• Latest Gemini 4 & Helium Models: Upgraded default to 'gemini-helium' alongside 'gemini-4-hydrogen', 'gemini-4-neon', 'gemini-4-carbon', 'gemini-3.8-flash', and 'gemini-3.5-flash-lite', with safe thinkingLevel guardrails and a live 'Auto-Fetch Models' button in Settings.\n• Patient Screen-Aware Task Engine: Checks target button/field visibility before acting, verifies UI window signature change + stability after every transition/app launch, and uses 3-pass Adaptive Live-Screen Vision recovery (with scroll reveal & step_already_done detection).\n• Unified Gemini Long Chat + Tasks: Full-screen 'Chat' view (from Home pill or Floating Orb HUD '💬 Chat') supporting unlimited multi-paragraph replies, 60-turn durable history, 20-turn API context, Copy & chunked TTS Read, 60s voice input, Auto/Short/Long modes, and inline step-by-step task cards."
                }
            ) {}

            GuideCard(
                title = "Earlier in v9.7: Translucent Orb HUD (Mr.Amit), Personal Linked Apps, Task Repair & 2 Locked Rules",
                subtitle = if (isHinglish) {
                    "• Translucent Sci-Fi Floating Orb HUD (J.A.R.V.I.S. · Mr.Amit): Naye photo-matched translucent cyan-glass frame, chamfered emerald-teal buttons, glowing side rails & reticles, audio waveform mute icon, aur coloured dots legend ke saath. Controls → 'Orb HUD Customizer' (ya HUD header ⚙) se transparency, koi bhi button hatane/dikhane aur naye custom ya Linked App buttons add karne ki poori azaadi!\n• Orb ke andar Task Feature + Task Engine Repair: Orb par '✦ TASK' chip ya HUD me '✦ Voice Task' / '✦ Type Task' se kisi bhi app ke upar task chalayein. App khulne ka smart wait barrier, Hindi 'khol kar / ja kar / karke' multi-step detection, 2-pass Adaptive Vision recovery, aur fail hone par 1-tap Retry Step / Skip Step!\n• Personal Linked Apps: Controls → 'Personal Linked Apps' se apna koi bhi non-banking Android app link karein (alias, Read Info, Control, Pin to Orb). Voice se bolein '<alias> se jankari lo' — Jarvis app kholkar live screen padh kar batayegi! Banking/UPI apps hamesha blocked.\n• 2 Permanently Locked Instructions + Durable Backup: 'Boss', 'Sir', ya 'Mr. Amit' (बॉस / सर / मिस्टर अमित) alag-alag samay par naturally use karna aur Female J.A.R.V.I.S. persona + strict rule follow ab permanently LOCKED hain. Saved instructions ab dual durable storage me rehti hain — kabhi apne aap delete nahi hongi!"
                } else {
                    "• Translucent Sci-Fi Floating Orb HUD (J.A.R.V.I.S. · Mr.Amit): Photo-matched chamfered cyan-glass HUD frame with side glowing rails, diagonal vent ticks, corner reticles, waveform mute icon, and color dots legend. Open 'Orb HUD Customizer' (or HUD ⚙) to adjust transparency, show/hide/remove any built-in button, or add custom & Linked App buttons.\n• In-Orb Tasks & Task Engine Overhaul: Launch step-by-step goals from any app via the '✦ TASK' chip or HUD '✦ Voice Task' / '✦ Type Task'. Upgraded with Hindi participle detection, smart app-foreground & UI-readiness wait barrier, async typing settle wait, 2-pass Adaptive Vision recovery, and 1-tap Retry / Skip Step controls.\n• Personal Linked Apps: Connect any non-banking installed Android app with a voice alias, Read Info, Control, and Orb pinning. Ask '<alias> se jankari lo' to open and read live info aloud. Banking/UPI apps remain strictly shielded.\n• 2 Permanently Locked Built-in Instructions & Durable Persistence: Dynamic 'Boss / Sir / Mr. Amit' addressing and refined female J.A.R.V.I.S. persona with strict rule obedience are permanently locked. Instructions now dual-persist with synchronous commits so Keystore resets never erase them."
                }
            ) {}

            GuideCard(
                title = "Earlier in v9.6: Iron Man Female Voice, Gemini Step-by-Step Tasks & Enhanced 3D Orb",
                subtitle = if (isHinglish) {
                    "• Iron Man Movie-Style Female J.A.R.V.I.S. Voice & Language: Ab Jarvis Iron Man movie ke jaise shaant, smart aur aadarbhari bhasha ('जी सर', 'बिल्कुल सर', 'हो गया सर') me ladki ki awaaz (Female TTS) me bolegi. English words jaise YouTube, Settings, 50% smoothly bole jayenge. Settings → 'J.A.R.V.I.S. Female Voice' se 'Test Voice' aur 'Switch Female Voice' try karein!\n• Gemini-Style Step-by-Step Tasks: Koi bhi multi-step ya goal task bolein ya Home par '✦ Task' button dabaiye (jaise 'YouTube khol kar Arijit search karo'). Jarvis live Task Card par har charan (✓ Done, ◉ Running, ○ Pending) dikhati hai — aur doosre apps ke upar Floating Step Tracker bhi!\n• Adaptive Vision Recovery: Agar koi UI tap/type step fail ho jaye, to Jarvis screen dekh kar (banking/payment apps ko chhodkar) khud sahi button dhoondh kar step poora karti hai.\n• Enhanced 3D Plasma-Gold Orb + Half-Length Lightning: Central bijli tar ko aadha karke mid double-ring par clean dock kiya hai. Naye 3D glass sphere shine, tilted gold gyroscope ring, rotating plasma shimmer, 8 gold coil plates, 24 micro-sparks, 36-bar voice equalizer, 4-point center starburst, aur live outer Task Progress Ring ke saath!"
                } else {
                    "• Iron Man Movie-Style Female J.A.R.V.I.S. Voice & Language: Verified female Android TTS voice selection with calibrated pitch/rate, fluid Hinglish pronunciation polish, and respectful, composed Iron Man J.A.R.V.I.S. phrasing ('Right away, Sir', 'जी सर'). Includes Test Voice & Switch Female Voice buttons inside Settings.\n• Gemini-Style Step-by-Step Tasks: Speak any multi-step/goal command or tap '✦ Task' on Home (e.g., 'Open YouTube and search Arijit'). Live expandable Task Card shows each step (✓ Done, ◉ Running, ○ Pending) with a matching Floating Step Tracker over other apps and Recent Tasks history inside Controls.\n• Adaptive Live-Screen Vision Recovery: When a UI step fails mid-task, Jarvis inspects the live screen (always excluding banking/UPI & payment websites) to locate the right control and finish the step.\n• Enhanced 3D Plasma-Gold Orb + Half-Length Lightning Arcs: Lightning rays shortened to half length docking cleanly on the mid ring, plus 3D glass depth & specular crescent, tilted golden gyroscope ring, rotating liquid-plasma sweep, 8 Stark Gold coil plates, 24 micro-sparks, 36-bar voice equalizer, 4-point starburst lens flare, and outer live Task Progress Arc on both Central and Floating Mini Orbs."
                }
            ) {}

            GuideCard(
                title = "Earlier in v9.5: Electric Arc Plasma + Gold Core & 8 Simple Colors",
                subtitle = if (isHinglish) {
                    "• Naya Central Design & Floating Mini Orb: Aapke photo jaisa Electric Arc Plasma HUD Reactor (8 radiating bijli arcs, concentric circuit rings, 4 stepped caliper brackets, glowing inner plasma ring) aur brushed Stark Gold hardware trim.\n• 8 Aasan Fixed Colors (Ab koi manual setting ya customize ki zaroorat nahi — dekhte hi samajh aayega kya chal raha hai):\n  1. Cyan (Aasmani) = Ready / Taiyaar\n  2. Green (Hara) = Sun rahi hoon (Listening)\n  3. Blue (Neela) = Awaaz samajh rahi hoon (Voice AI)\n  4. Purple (Baingani) = Vishleshan kar rahi hoon (Thinking)\n  5. Yellow (Peela) = Screen dekh rahi hoon (Screen Scan)\n  6. Orange (Narangi) = Kaam kar rahi hoon (Executing)\n  7. Pink (Gulabi) = Bol rahi hoon (Speaking)\n  8. Red (Laal) = Shield / Stopped / Error"
                } else {
                    "• New Electric Arc Plasma + Gold Core & Matching Mini Orb: Photo-matched 8-bolt radial plasma reactor with precision concentric circuit rings, 4 stepped outer caliper brackets, glowing inner plasma containment ring, and brushed Stark Gold hardware trim.\n• 8 Simple Fixed Stage Colors (Color customization removed for clarity — know the live stage at a glance):\n  1. Cyan = Ready\n  2. Green = Listening\n  3. Blue = Voice AI (decoding speech)\n  4. Purple = AI Thinking\n  5. Yellow = Screen Scan (vision)\n  6. Orange = Executing / Multi-Step\n  7. Pink = Speaking\n  8. Red = Shield / Stopped / Error"
                }
            ) {}

            GuideCard(
                title = "Earlier in v9.3: 12-Step Commands, Operating Manual, Money-Site Shield & Natural Voice",
                subtitle = if (isHinglish) {
                    "• 3 se 12 Steps tak Multi-Step Commands: Ek hi saans me 3, 4, ya 12 kaam tak bolein ('pehle torch on karo, phir volume 50% karo, phir YouTube kholo, phir Search me Arijit likho aur search karo' ya 'YouTube kholne se pehle torch on karo aur volume 50% karo'). Audio recording ab 35s tak sunegi aur app khulne ke baad failed UI tap ko 1 baar retry bhi karegi.\n• Jarvis Operating Manual (ON/OFF Switch): Controls → 'Operating Manual' (ya Settings) se ON/OFF karein. ON hone par non-money apps aur sites par full control milega.\n• Money/Payment Website Shield: Banking/UPI apps ke saath-saath Razorpay, PayU, BillDesk, CCAvenue, Cashfree, Stripe, PayPal, NetBanking, UPI PIN aur Card/CVV checkout pages hamesha hard-blocked rahenge.\n• Stronger 'Hey Jarvis' Activation: Offline ASR fail hone par turant cloud recognizer par switch, 14s watchdog, faster 250ms restart, aur 'Hai Jarvis' / 'हाय जार्विस' / 'Jervis' jaise variants ka support.\n• Saved Rules Ab Strictly Follow Honge: Aapke saved instructions system prompt ke TOP par jate hain aur har command ke saath yaad dilaye jate hain — Gemini ka custom reply overwrite nahi hoga.\n• Natural, Simple Bolne Wali Bhasha: Best hi-IN/en-IN voice selection aur aasan, seedhi everyday Hindi / English!"
                } else {
                    "• 3 to 12-Step Multi-Step Commands: Speak up to 12 tasks in one sentence (including multi-clause 'se pehle', numbered sequences, 35s max audio, and automatic 1-time post-app-launch retry).\n• Jarvis Operating Manual (ON/OFF Toggle): Accessible from Controls, Settings, and Instructions → Operating Manual tab. Grants full control across non-financial apps and websites when ON.\n• Money & Payment Website Shield: Hard-blocks banking/UPI apps AND payment portals/checkouts (Razorpay, PayU, BillDesk, CCAvenue, Cashfree, Stripe, PayPal, netbanking, UPI PIN, CVV/card screens).\n• Stronger 'Hey Jarvis' Activation: Instant cloud fallback when on-device recognition fails, 14s hung-session watchdog, 250ms restart, all-hypothesis partial matching, and fuzzy Indian ASR variants.\n• Stronger Custom Instructions: Placed at the very top of the system prompt + per-turn inline reminder; preserves Gemini's rule-following replies.\n• Natural, Simple Spoken Voice: Best local hi-IN/en-IN voice selection, 0.96x natural cadence, Hinglish detection, and warm everyday phrasing."
                }
            ) {}

            GuideCard(
                title = "Earlier in v9.2: Long Speech, Multi-Step, Wake-Word, Tap/Type & Auto-Listen",
                subtitle = if (isHinglish) {
                    "• Patient Long-Speech (35s): Ab Jarvis beech me saans lene par jaldi cut nahi karega (2.2s pause patience, 35s max). Controls me 'Pause' pill se 1.1s / 1.5s / 2.2s badlein.\n• Multi-Step Smart Queue: Ek hi lambi baat me kai kaam bolein — Jarvis sahi order me ek-ek karke poora karega.\n• Continuous Auto-Listen (Fixed!): Ab 5 silent tries ke baad Auto-Listen band nahi hota, music pause nahi karta, error ke baad recover karta hai, aur Background Orb permission milte hi doosre apps par bhi chalta hai.\n• Upgraded Tap & Type: 'Subscribe dabao', 'लाइक दबाओ', 'Search me Arijit likho', ya 'hello world type karo' — fuzzy Hindi/English matching + Clipboard paste fallback!\n• Cancel Button ON/OFF Switch: Controls ya Settings se 'Cancel Button' OFF karein to kahin bhi Cancel button nahi dikhega.\n• Zero Repeats: Purana command baar-baar popup nahi hoga!"
                } else {
                    "• Patient Long-Speech (35s): Natural breathing pauses no longer cut off sentences (2.2s default silence patience, up to 35s). Cycle 1.1s / 1.5s / 2.2s from Controls.\n• Continuous Auto-Listen Overhaul: No more 5-try cutoff, no music interruption on quiet retries, auto-recovery after transient errors, banking/payment-site shield pause/resume, and auto-start Background Orb.\n• Upgraded Tap & Type: Fuzzy Devanagari/English UI matching (900-node BFS) + Clipboard paste fallback + auto-open input box + Enter/Send fallback.\n• Toggleable Cancel Button: Hide or show Cancel Command everywhere (Home, Orb, HUD, Notification).\n• Zero Repeats: Outcomes shown once via monotonic reply IDs."
                }
            ) {}

            GuideCard(
                title = "Voice Screenshot & Screen Recording (v9.1)",
                subtitle = if (isHinglish) {
                    "• Voice Screenshot (Zero-Popup): Bolein 'Screenshot lo', 'Take a screenshot' ya 'स्क्रीनशॉट लो' — seedha Gallery ke Pictures/JarvisLite folder me save ho jayega! (Accessibility Service ON honi chahiye.)\n• Voice Screen Recording: Bolein 'Screen recording start karo' — Android permission popup par 'Start Now' tap karein. HD MP4 video Movies/JarvisLite me save hoti hai.\n• Band karke save karna: Video recording ke dauran mic free rehta hai — bolein 'Screen recording band karo' ya 'Stop recording', ya Home/Orb/Notification par 'Stop REC' dabayein.\n• Safety Shield: PhonePe, GPay, Paytm, BHIM ya kisi banking app par screenshot aur recording start hard-blocked hai; recording chalte waqt banking app khulne par recording apne aap band ho jati hai."
                } else {
                    "• Voice Screenshot (Zero-Popup): Say 'Take a screenshot' or 'Screenshot lo' to save a full-resolution PNG directly to Pictures/JarvisLite in Gallery (requires Accessibility Service).\n• Voice Screen Recording: Say 'Start screen recording' (tap 'Start Now' on Android's system dialog). Records video-only HD MP4 to Movies/JarvisLite so your mic stays free.\n• Stop & Save: Say 'Stop recording' or tap 'Stop REC' on Home, Floating Orb, or Notification.\n• Safety Shield: Hard-blocked inside PhonePe, GPay, Paytm, BHIM, and banking apps; active recordings auto-stop immediately if a blocked banking app opens."
                }
            ) {}

            GuideCard(
                title = "0. Security, Voice Lock, Noise Cancel & Turbo Speed (v9.0)",
                subtitle = if (isHinglish) {
                    "Controls → Voice Lock, App Lock & Patterns me jakar sab set karein:\n\n• App Lock (Fingerprint + Passcode): Apna Fingerprint ya Owner PIN set karein aur 'Allowed People' me family/dosto ka alag passcode jodein. Security settings badalne ke liye Owner check laga rahega.\n• Voice Lock (Sirf Meri / Allowed Aawaz): 3 quick voice samples record karke apni aur allowed logon ki aawaz enroll karein. Unrecognized speakers Gemini API call se pehle hi reject ho jate hain.\n• Noise Cancellation & Stray-Voice Filter: Safe Software DSP (120Hz High-Pass + FFT Spectral Subtraction — zero hardware HAL crash risk) fan/TV/door ki aawaz kaat dete hain. Auto-Listen me 'Jarvis' Wake-Word Guard bhi ON kar sakte hain.\n• Learned Command Patterns: Baar-baar bole gaye commands Jarvis seekh kar <10 ms me chalaata hai (Safety check active rahta hai).\n• Turbo Speed Mode: Fast 580ms silence cutoff, smart Screen Cast skip, aur keep-alive HTTP connection.\n• 1-Tap Cancel Command: Galat sunne ya galat process hone par sirf woh current command rokne ke liye '✕ Cancel Command' (ya floating orb par '✕ STOP' / notification 'Cancel Cmd') dabayein — Screen Cast aur Orb chalu rahenge."
                } else {
                    "Open Controls → Voice Lock, App Lock & Patterns to configure:\n\n• App Lock (Fingerprint + Passcode): Unlock JarvisLite with your fingerprint, owner passcode, or individual passcodes for allowed family/guests.\n• Voice Lock: Enroll 3 samples of your voice (plus additional approved speakers). Unknown voices are blocked on-device before calling Gemini.\n• Noise Cancellation: Safe Software DSP (120Hz High-Pass + FFT Spectral Subtraction — zero hardware HAL crash risk) + optional 'Jarvis' Wake-Word Guard for Auto-Listen.\n• Learned Command Patterns: Repeat phrases execute in <10 ms on-device (still routed through SafetyPolicy) and guide Gemini prompts.\n• Turbo Speed Mode: Fast 580ms end-of-speech cutoff, smart Screen Cast skip, and HTTP keep-alive.\n• 1-Tap Cancel Command: Tap '✕ Cancel Command' (or floating '✕ STOP' / notification 'Cancel Cmd') to stop ONLY the current command while keeping Screen Cast, Auto-Listen & Orb ON."
                }
            ) {}

            GuideCard(
                title = "0b. Apple-Clean HUD, 5-Color Orb & Custom Rules",
                subtitle = if (isHinglish) {
                    "Home screen par sirf aapka Gold-Cyan Central Arc Reactor hai. Neeche '⌃ Controls' dabakar Apple Control Center kholein aur 'Minimize ⌄' se wapas chhupa dein.\n\nBackground Orb Colors:\n• Cyan/Gold = Ready\n• Green = Listening (aawaz sun rahi hai)\n• Orange = Thinking (processing ho rahi hai)\n• Purple = Output (jawab bol rahi hai)\n• Red = Stopped / Shield / Error\n\nCustom Instructions: Controls → Custom Instructions me apne rules save karein (Gemini Saved Info jaise) — Jarvis unhe har command me follow karegi."
                } else {
                    "Home displays only the clean Central Gold-Cyan Arc Reactor. Tap '⌃ Controls' to open the Apple-style Control Center and 'Minimize ⌄' to collapse it back.\n\nBackground Orb Colors:\n• Cyan/Gold = Ready\n• Green = Listening\n• Orange = Thinking / Processing\n• Purple = Speaking / Output\n• Red = Stopped / Shield / Error\n\nCustom Instructions: Save personal rules inside Controls → Custom Instructions (like Gemini Saved Info) and Jarvis will follow them on every command."
                }
            ) {}

            // Section 1: Live 5-Step Setup Checklist
            GuideCard(
                title = "1. Live 5-Step Setup Checklist",
                subtitle = if (isHinglish) {
                    "Neeche diye 5 steps green kar lein — phir J.A.R.V.I.S foreground aur background dono me smooth chalega."
                } else {
                    "Complete these 5 steps so J.A.R.V.I.S listens reliably in both foreground and background."
                }
            ) {
                ChecklistRow(
                    step = "1",
                    title = "Microphone Permission",
                    desc = if (isHinglish) "Voice sunne ke liye zaroori hai." else "Required for Direct Audio and speech capture.",
                    done = uiState.micPermissionGranted,
                    actionLabel = "Grant Mic",
                    okFg = okFg,
                    okBg = okBg,
                    warnFg = warnFg,
                    onAction = onRequestMicPermission
                )
                HorizontalDivider(color = colors.outline.copy(alpha = 0.45f))
                ChecklistRow(
                    step = "2",
                    title = "Gemini API Key (Free)",
                    desc = if (isHinglish) {
                        "aistudio.google.com/apikey se free key le kar Settings me save karein. Isse Gemini Direct Audio & AI chat chalu hoga."
                    } else {
                        "Create a free key at aistudio.google.com/apikey and save it in Settings to unlock Gemini Direct Audio & AI chat."
                    },
                    done = uiState.apiKeyConfigured,
                    actionLabel = "Open Settings",
                    okFg = okFg,
                    okBg = okBg,
                    warnFg = warnFg,
                    onAction = onOpenSettings
                )
                HorizontalDivider(color = colors.outline.copy(alpha = 0.45f))
                ChecklistRow(
                    step = "3",
                    title = "Floating Mr.Amit Orb",
                    desc = if (isHinglish) {
                        "YouTube, Chrome ya kisi bhi app ke upar bolne ke liye 'Display over other apps' allow karke Mr.Amit Orb start karein."
                    } else {
                        "Allow 'Display over other apps' and start the floating Mr.Amit orb to talk over any app."
                    },
                    done = uiState.isOverlayRunning,
                    actionLabel = if (uiState.isOverlayRunning) "Stop Orb" else "Start Orb",
                    okFg = okFg,
                    okBg = okBg,
                    warnFg = warnFg,
                    onAction = onToggleOverlay
                )
                HorizontalDivider(color = colors.outline.copy(alpha = 0.45f))
                ChecklistRow(
                    step = "4",
                    title = "Unrestricted Background (Battery)",
                    desc = if (isHinglish) {
                        "Xiaomi, Vivo, Oppo, Realme aur Samsung background service band kar dete hain — isse 'No restrictions' par rakhein."
                    } else {
                        "Exempt JarvisLite from battery optimization so OEM task killers don't stop the background orb."
                    },
                    done = uiState.batteryOptimizationIgnored,
                    actionLabel = "Fix Background",
                    okFg = okFg,
                    okBg = okBg,
                    warnFg = warnFg,
                    onAction = onRequestBatteryExemption
                )
                HorizontalDivider(color = colors.outline.copy(alpha = 0.45f))
                ChecklistRow(
                    step = "5",
                    title = "Accessibility Service (Screen Control)",
                    desc = if (isHinglish) {
                        "Android 13/14 tip: Agar 'Restricted setting' aaye to App Info -> ⋮ (top right) -> Allow restricted settings dabayein!"
                    } else {
                        "Android 13/14 tip: If blocked by 'Restricted setting', open App Info -> ⋮ -> Allow restricted settings first."
                    },
                    done = uiState.accessibilityServiceConnected,
                    actionLabel = "Open A11y",
                    okFg = okFg,
                    okBg = okBg,
                    warnFg = warnFg,
                    onAction = onOpenAccessibilitySettings
                )
            }

            // Section 2: 1-Tap Tryable Commands (including v5.0 Mark-85 features)
            GuideCard(
                title = if (isHinglish) "2. Commands (Tap karke turant try karein)" else "2. Example Commands (Tap to Run)",
                subtitle = if (isHinglish) {
                    "Kisi bhi chip par tap karein — J.A.R.V.I.S Home par jaakar turant execute karega."
                } else {
                    "Tap any example chip to jump to Home and execute it immediately."
                }
            ) {
                CommandGroup(
                    heading = "New in v9.3 (Multi-Step 3–4 Steps)",
                    commands = listOf(
                        "Pehle torch on karo, phir volume 50 percent karo, phir YouTube kholo",
                        "YouTube kholne se pehle torch on karo aur volume 50 percent karo",
                        "1. torch on karo 2. volume down 3. camera kholo"
                    ),
                    onTryCommand = onTryCommand
                )
                CommandGroup(
                    heading = "Screenshot & Screen Recording (v9.1)",
                    commands = listOf(
                        "screenshot lo",
                        "screen recording start karo",
                        "screen recording band karo"
                    ),
                    onTryCommand = onTryCommand
                )
                CommandGroup(
                    heading = "New in v6.0 (Live Screen Cast · Vision)",
                    commands = listOf(
                        "screen cast on karo",
                        "screen par kya dikh raha hai",
                        "left swipe karo",
                        "right swipe karo",
                        "recents kholo",
                        "notification panel kholo",
                        "type hello world"
                    ),
                    onTryCommand = onTryCommand
                )
                CommandGroup(
                    heading = "v5.0 Mr.Amit Actions",
                    commands = listOf(
                        "selfie lo",
                        "next song",
                        "pause music",
                        "note likho call mom at 8pm",
                        "mere notes dikhao",
                        "system status",
                        "nearest petrol pump ka rasta"
                    ),
                    onTryCommand = onTryCommand
                )
                CommandGroup(
                    heading = "Apps & YouTube",
                    commands = listOf(
                        "YouTube kholo",
                        "open whatsapp",
                        "play Kesariya on youtube"
                    ),
                    onTryCommand = onTryCommand
                )
                CommandGroup(
                    heading = "Timers & Alarms",
                    commands = listOf(
                        "5 minute timer",
                        "5 मिनट का टाइमर",
                        "सुबह 7 बजे का अलार्म"
                    ),
                    onTryCommand = onTryCommand
                )
                CommandGroup(
                    heading = "Device Controls",
                    commands = listOf(
                        "torch on",
                        "torch off",
                        "volume up",
                        "volume down",
                        "battery kitni hai",
                        "aaj ki tareekh",
                        "wifi settings open"
                    ),
                    onTryCommand = onTryCommand
                )
                CommandGroup(
                    heading = if (isHinglish) "Call, WhatsApp & Screen (Smart Confirm)" else "Call, WhatsApp & Screen (Smart Confirm)",
                    commands = listOf(
                        "Mom ko call karo",
                        "Rahul ko whatsapp message reaching soon",
                        "scroll down",
                        "go back"
                    ),
                    onTryCommand = onTryCommand
                )
                CommandGroup(
                    heading = "AI Q&A (Gemini Key needed)",
                    commands = listOf(
                        "Ek chhota funny joke sunao",
                        "Explain black holes in simple Hinglish"
                    ),
                    onTryCommand = onTryCommand
                )
            }

            // Section 3: Voice, Smart Confirmation & Background Troubleshooting
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = if (isStark) 0.85f else 0.7f)),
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
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "3. Live Screen Cast, Voice & BG Fixes",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                    }

                    TipBlock(
                        title = if (isHinglish) "Live Screen Cast kaise use karein? (Gemini jaisa Vision)" else "How to use Live Screen Cast (Gemini-style Vision)",
                        body = if (isHinglish) {
                            "1) Home par 'LIVE SCREEN CAST · VISION' card ON karein (Floating Orb apne aap start hoga).\n2) YouTube, Instagram, Chrome ya WhatsApp kholein aur Floating Orb dabayein (ya HUD se 'Scan').\n3) Bolein: 'pehla video chalao', 'search box me Arijit likho', 'like dabao' ya 'screen par kya dikh raha hai?' — J.A.R.V.I.S neon cyan targeting reticle dikha kar exact jagah tap karega!\nTip: v6.0 upgrade ke baad agar screenshot capture na ho, to Accessibility me JarvisLite ek baar OFF karke ON karein."
                        } else {
                            "1) Toggle 'LIVE SCREEN CAST · VISION' ON from Home (auto-starts the Floating Orb).\n2) Open YouTube, Instagram, Chrome, or WhatsApp and tap the Orb (or 'Scan' in HUD).\n3) Say 'play the first video', 'type Arijit in search', 'tap like', or 'what is on my screen?' — J.A.R.V.I.S flashes a cyan reticle and taps precisely!\nTip: After upgrading to v6.0, toggle JarvisLite Accessibility OFF/ON once if Android restricts screenshot capture."
                        }
                    )

                    Button(
                        onClick = onToggleScreenCast,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (uiState.screenCastEnabled) "Turn OFF Live Screen Cast" else "Turn ON Live Screen Cast",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TipBlock(
                        title = if (isHinglish) "Bar-bar Allow / Confirm popup kyun band kiya?" else "How Smart Confirmation works",
                        body = if (isHinglish) {
                            "Safe apps (Camera, YouTube, Torch, Music, Notes, Scroll/Back) aur Live Screen Cast me normal taps bina popup ke chalte hain. Confirmation SIRF unclear voice, sensitive buttons (Pay/Buy Now/Checkout/Delete/OTP), calls aur WhatsApp par aata hai."
                        } else {
                            "Safe apps and normal taps in Live Screen Cast run immediately. Confirmation appears ONLY for unclear voice, sensitive actions (Pay/Buy Now/Checkout/Delete/OTP), calls, and WhatsApp."
                        }
                    )

                    TipBlock(
                        title = if (isHinglish) "Mic / Voice command nahi sun raha?" else "Voice command not listening?",
                        body = if (isHinglish) {
                            "Settings -> Voice Engine me 'Gemini Direct Audio' (ya Auto + saved API key) rakhein. Start beep ke baad bolein — rukne par 950ms me auto-submit hota hai. Busy (503) ya retired (404) model hone par app khud fastest Flash-Lite model par switch kar leta hai."
                        } else {
                            "Keep Voice Engine on 'Gemini Direct Audio' (or Auto with a saved API key). Speak after the beep — it auto-submits after 950ms silence and automatically fails over on HTTP 503/429/404 errors."
                        }
                    )

                    TipBlock(
                        title = if (isHinglish) "Mr.Amit Floating Command HUD" else "Mr.Amit Floating Command HUD",
                        body = if (isHinglish) {
                            "Floating Orb edge par magnetically snap hota hai. 'HUD' chip dabayein — bina app khole Speak, Auto-Listen, Mute, Kill, Torch, Vol+/-, Play/Pause, Next Song, Back, Scroll ↓ aur Open App milenge!"
                        } else {
                            "The Floating Orb snaps to screen edges. Tap 'HUD' below it for Speak, Auto-Listen, Mute, Kill, Torch, Vol+/-, Play/Pause, Next Song, Back, Scroll ↓, and Open App."
                        }
                    )

                    TipBlock(
                        title = if (isHinglish) "Xiaomi / HyperOS / Realme / Vivo Background Fix" else "Xiaomi / HyperOS / Realme / Vivo Background Fix",
                        body = if (isHinglish) {
                            "1) Step 4 se Battery Optimization off karein.\n2) Neeche button se App Info / Other Permissions khol kar 'Display pop-up windows while running in the background' aur 'Autostart' ON karein."
                        } else {
                            "1) Disable battery optimization via Step 4.\n2) Enable 'Display pop-up windows while running in the background' and 'Autostart' using the button below."
                        }
                    )

                    Button(
                        onClick = onOpenOemBgPermissions,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Open OEM Pop-up & Autostart Permissions",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Section 4: Safety & Privacy Guardrails
            Surface(
                color = okBg,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, okFg.copy(alpha = 0.45f)),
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
                            tint = okFg,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "4. Safety & Privacy Guardrails",
                            style = MaterialTheme.typography.titleMedium,
                            color = okFg
                        )
                    }
                    Text(
                        text = if (isHinglish) {
                            "• PhonePe, Google Pay, Paytm, BHIM, CRED aur sabhi major Indian banking apps hardcoded blocklist me hain — unke khulte hi Accessibility turant pause ho jata hai.\n• Calls, WhatsApp messages, screen clicks, banking apps aur unclear voice commands hamesha confirm card dikhate hain.\n• Emergency Stop: App ka red Stop button dabayein ya Floating Orb ko 0.75s long-press karein.\n• Aapki Gemini API key EncryptedSharedPreferences me sirf aapke phone par rehti hai."
                        } else {
                            "• PhonePe, Google Pay, Paytm, BHIM, CRED, and major Indian banking apps are hardcoded in the blocklist — Accessibility aborts all screen reading/clicks immediately.\n• Calls, WhatsApp messages, screen clicks, banking apps, and unclear voice commands always show a confirmation card.\n• Emergency Stop: Tap the red Stop button or long-press the Floating Orb for 0.75s.\n• Your Gemini API key is stored locally via EncryptedSharedPreferences and never hardcoded."
                        },
                        fontSize = 12.sp,
                        color = colors.onSurface,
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
    val isStark = LocalStarkHudTheme.current
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = if (isStark) 0.85f else 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = colors.onSurfaceVariant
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
    okFg: Color,
    okBg: Color,
    warnFg: Color,
    onAction: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (done) okFg else warnFg,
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
                color = colors.onSurface
            )
            Text(
                text = desc,
                fontSize = 11.5.sp,
                color = colors.onSurfaceVariant,
                lineHeight = 15.5.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (done) {
            Surface(
                color = okBg,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "Done",
                    color = okFg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        } else {
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Text(text = actionLabel, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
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
    val isStark = LocalStarkHudTheme.current
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = heading,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.primary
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
                            tint = colors.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    border = AssistChipDefaults.assistChipBorder(
                        enabled = true,
                        borderColor = colors.outline.copy(alpha = if (isStark) 0.7f else 0.9f)
                    ),
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (isStark) StarkSurfaceElevated else colors.surface,
                        labelColor = colors.onSurface,
                        leadingIconContentColor = colors.primary
                    )
                )
            }
        }
    }
}

@Composable
private fun TipBlock(title: String, body: String) {
    val isStark = LocalStarkHudTheme.current
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (isStark) StarkSurfaceElevated else colors.primaryContainer.copy(alpha = 0.35f),
        shape = RoundedCornerShape(10.dp),
        border = if (isStark) BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)) else null,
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
                color = colors.onSurface
            )
            Text(
                text = body,
                fontSize = 11.5.sp,
                color = colors.onSurfaceVariant,
                lineHeight = 16.sp
            )
        }
    }
}
