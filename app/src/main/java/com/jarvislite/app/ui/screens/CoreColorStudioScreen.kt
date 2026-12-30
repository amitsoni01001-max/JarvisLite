package com.jarvislite.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvislite.app.core.AssistantUiState
import com.jarvislite.app.model.JARVIS_COLOR_SWATCHES
import com.jarvislite.app.model.JarvisColorPreset
import com.jarvislite.app.model.JarvisVisualPhase
import com.jarvislite.app.ui.components.StarkGiantArcReactor
import com.jarvislite.app.ui.theme.StarkMarkGold
import com.jarvislite.app.ui.theme.StarkTextPrimary
import com.jarvislite.app.ui.theme.StarkTextSecondary

private val StudioBg = Color(0xFF000000)
private val StudioCard = Color(0xFF0D111A)
private val StudioCardBorder = Color.White.copy(alpha = 0.12f)

/**
 * Core Design & Phase Color Studio (v9.4).
 * Lets the user preview the 3D Holographic Neural Sphere in every processing stage,
 * switch between 5 1-tap theme presets, or customize Core & Orbit colors per stage.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoreColorStudioScreen(
    uiState: AssistantUiState,
    onNavigateBack: () -> Unit,
    onSelectPreset: (JarvisColorPreset) -> Unit,
    onSelectCoreColor: (JarvisVisualPhase, Long) -> Unit,
    onSelectOrbitColor: (JarvisVisualPhase, Long) -> Unit,
    onResetDefaults: () -> Unit
) {
    var selectedPhase by remember { mutableStateOf(JarvisVisualPhase.READY) }
    val config = uiState.coreColorConfig
    val selectedColors = config.colorsFor(selectedPhase)
    val selectedCoreColor = Color(selectedColors.coreArgb)
    val selectedOrbitColor = Color(selectedColors.orbitArgb)

    Scaffold(
        containerColor = StudioBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = StudioBg,
                    titleContentColor = StarkTextPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = StarkTextPrimary
                        )
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = StarkMarkGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Core Design & Colors",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    TextButton(onClick = onResetDefaults) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            tint = StarkMarkGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Reset",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = StarkMarkGold
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Animated 3D Holographic Preview Card
            Surface(
                color = Color(0xFF000000),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, selectedCoreColor.copy(alpha = 0.42f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    selectedCoreColor.copy(alpha = 0.14f),
                                    Color(0xFF020204),
                                    Color(0xFF000000)
                                ),
                                radius = 520f
                            )
                        )
                        .padding(vertical = 16.dp, horizontal = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StarkGiantArcReactor(
                        isListening = selectedPhase == JarvisVisualPhase.LISTENING,
                        isHearingSpeech = selectedPhase == JarvisVisualPhase.LISTENING,
                        isProcessing = selectedPhase == JarvisVisualPhase.AI_THINKING ||
                            selectedPhase == JarvisVisualPhase.VOICE_UPLOAD ||
                            selectedPhase == JarvisVisualPhase.SCREEN_VISION ||
                            selectedPhase == JarvisVisualPhase.EXECUTING,
                        micGranted = true,
                        screenCastEnabled = selectedPhase == JarvisVisualPhase.SCREEN_VISION,
                        sensitiveAppActive = selectedPhase == JarvisVisualPhase.SHIELD_ALERT,
                        voiceRmsLevel = if (selectedPhase == JarvisVisualPhase.LISTENING) 0.55f else 0f,
                        isSpeaking = selectedPhase == JarvisVisualPhase.SPEAKING,
                        isStopped = false,
                        visualPhase = selectedPhase,
                        colorConfig = config,
                        onClick = {
                            val entries = JarvisVisualPhase.entries
                            selectedPhase = entries[(entries.indexOf(selectedPhase) + 1) % entries.size]
                        },
                        modifier = Modifier.size(210.dp)
                    )

                    Surface(
                        color = selectedCoreColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, selectedOrbitColor.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DualPhaseDot(coreColor = selectedCoreColor, orbitColor = selectedOrbitColor, sizeDp = 11)
                            Text(
                                text = "${selectedPhase.labelEn} · ${selectedPhase.labelHi}",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StarkTextPrimary
                            )
                        }
                    }

                    Text(
                        text = "${selectedPhase.detailHi} (Preview tap karke agla stage dekhein)",
                        fontSize = 11.5.sp,
                        color = StarkTextSecondary.copy(alpha = 0.85f)
                    )
                }
            }

            // 1-Tap Theme Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "1-Tap Theme Presets",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StarkTextPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    JarvisColorPreset.entries.forEach { preset ->
                        val isActive = config.preset == preset && !config.hasAnyCustomOverrides()
                        val readyPair = preset.palette[JarvisVisualPhase.READY]
                        val coreC = Color(readyPair?.coreArgb ?: 0xFFFFB84DL)
                        val orbitC = Color(readyPair?.orbitArgb ?: 0xFFFF4D4DL)
                        Surface(
                            color = if (isActive) coreC.copy(alpha = 0.16f) else StudioCard,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                width = if (isActive) 1.5.dp else 1.dp,
                                color = if (isActive) coreC else StudioCardBorder
                            ),
                            modifier = Modifier.clickable { onSelectPreset(preset) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DualPhaseDot(coreColor = coreC, orbitColor = orbitC, sizeDp = 18)
                                Column {
                                    Text(
                                        text = preset.displayName,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isActive) Color.White else StarkTextPrimary
                                    )
                                    Text(
                                        text = preset.subtitle,
                                        fontSize = 10.5.sp,
                                        color = StarkTextSecondary.copy(alpha = 0.80f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Stage Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Kaun sa Processing Stage customize karein?",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StarkTextPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    JarvisVisualPhase.entries.forEach { phase ->
                        val active = phase == selectedPhase
                        val pColors = config.colorsFor(phase)
                        val cCol = Color(pColors.coreArgb)
                        val oCol = Color(pColors.orbitArgb)
                        Surface(
                            color = if (active) cCol.copy(alpha = 0.22f) else StudioCard,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                width = if (active) 1.4.dp else 1.dp,
                                color = if (active) cCol else StudioCardBorder
                            ),
                            modifier = Modifier.clickable { selectedPhase = phase }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DualPhaseDot(coreColor = cCol, orbitColor = oCol, sizeDp = 10)
                                Text(
                                    text = phase.labelEn,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) Color.White else StarkTextPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Core Sphere & Orbital Ring Swatch Pickers
            Surface(
                color = StudioCard,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, StudioCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SwatchPickerRow(
                        title = "Core Sphere Color (${selectedPhase.labelEn})",
                        selectedArgb = selectedColors.coreArgb,
                        onPick = { argb -> onSelectCoreColor(selectedPhase, argb) }
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    SwatchPickerRow(
                        title = "Orbital Rings Color (${selectedPhase.labelEn})",
                        selectedArgb = selectedColors.orbitArgb,
                        onPick = { argb -> onSelectOrbitColor(selectedPhase, argb) }
                    )
                }
            }

            // Processing Color Legend Card (All 8 Stages)
            Surface(
                color = StudioCard,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, StudioCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Processing Color Guide (Tap karke preview karein)",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StarkMarkGold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    JarvisVisualPhase.entries.forEachIndexed { idx, phase ->
                        val pair = config.colorsFor(phase)
                        val cCol = Color(pair.coreArgb)
                        val oCol = Color(pair.orbitArgb)
                        val isSelected = phase == selectedPhase
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSelected) cCol.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable { selectedPhase = phase }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(cCol)
                                        .border(0.8.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(oCol)
                                        .border(0.8.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${phase.labelEn} · ${phase.labelHi}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else StarkTextPrimary
                                )
                                Text(
                                    text = phase.detailHi,
                                    fontSize = 11.sp,
                                    color = StarkTextSecondary.copy(alpha = 0.80f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (config.isCustomizedFor(phase)) {
                                Surface(
                                    color = cCol.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "Custom",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cCol,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        if (idx < JarvisVisualPhase.entries.lastIndex) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.06f),
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DualPhaseDot(
    coreColor: Color,
    orbitColor: Color,
    sizeDp: Int
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(coreColor)
            .border(width = (sizeDp * 0.18f).coerceAtLeast(1.4f).dp, color = orbitColor, shape = CircleShape)
    )
}

@Composable
private fun SwatchPickerRow(
    title: String,
    selectedArgb: Long,
    onPick: (Long) -> Unit
) {
    val activeHex = selectedArgb and 0xFFFFFFFFL
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = StarkTextPrimary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            JARVIS_COLOR_SWATCHES.forEach { swatch ->
                val color = Color(swatch.argb)
                val selected = (swatch.argb and 0xFFFFFFFFL) == activeHex
                val checkTint = if (color.luminance() > 0.45f) Color.Black else Color.White
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                        .clickable { onPick(swatch.argb) }
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = swatch.name,
                            tint = checkTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
