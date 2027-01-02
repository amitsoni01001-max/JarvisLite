package com.jarvislite.app.model

/**
 * Built-in buttons shown inside the translucent sci-fi Floating Orb HUD.
 * Users can hide/show/remove any of them in Orb HUD Customizer.
 */
enum class OrbHudButtonId(
    val id: String,
    val defaultLabel: String,
    val category: String,
    val isWide: Boolean = false
) {
    // Primary row (up to 4)
    SPEAK("speak", "Speak", "Primary"),
    CAST("cast", "Cast", "Primary"),
    AUTO("auto", "Auto", "Primary"),
    KILL("kill", "KILL", "Primary"),

    // Tasks & Linked Apps row (wide)
    VOICE_TASK("voice_task", "✦ Voice Task", "Tasks & Apps", isWide = true),
    TYPE_TASK("type_task", "✦ Type Task", "Tasks & Apps", isWide = true),
    ASK_SCREEN("ask_screen", "✦ Ask Screen", "Tasks & Apps", isWide = true),
    CHAT("chat", "💬 Chat", "Tasks & Apps", isWide = true),
    LINKED_APPS("linked_apps", "Linked Apps", "Tasks & Apps", isWide = true),

    // Quick controls row
    SCAN("scan", "Scan", "Controls"),
    REMINDER("reminder", "Reminder", "Controls"),
    NOTES("notes", "Notes", "Controls"),
    TORCH("torch", "Torch", "Controls"),
    VOL_UP("vol_up", "Vol +", "Controls"),
    VOL_DOWN("vol_down", "Vol -", "Controls"),

    // Navigation rows
    BACK("back", "Back", "Navigation"),
    HOME("home", "Home", "Navigation"),
    RECENTS("recents", "Recents", "Navigation"),
    SCROLL_DOWN("scroll_down", "Scroll ↓", "Navigation"),
    SWIPE_LEFT("swipe_left", "Swipe ←", "Navigation"),
    SWIPE_RIGHT("swipe_right", "Swipe →", "Navigation"),
    PLAY_PAUSE("play_pause", "Play/‖", "Navigation"),
    OPEN_APP("open_app", "Open App", "Navigation"),

    // Capture row (wide)
    SCANNER("scanner", "Scan Lens", "Capture", isWide = true),
    SCREENSHOT("screenshot", "Screenshot", "Capture", isWide = true),
    SCREEN_REC("screen_rec", "Screen Rec", "Capture", isWide = true);

    companion object {
        fun fromId(id: String?): OrbHudButtonId? {
            if (id.isNullOrBlank()) return null
            return entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }
        }
    }
}

/**
 * User-created shortcut button rendered inside the Floating Orb HUD.
 */
data class OrbCustomButton(
    val id: String,
    val label: String,
    val command: String,
    val linkedPackage: String = "",
    val isTaskMode: Boolean = false
)

/**
 * Pure-Kotlin customizable configuration for the translucent sci-fi Floating Orb HUD.
 */
data class OrbHudConfig(
    val opacityPercent: Int = DEFAULT_OPACITY_PERCENT,
    val enabledBuiltIns: List<OrbHudButtonId> = DEFAULT_ENABLED_BUILT_INS,
    val customButtons: List<OrbCustomButton> = emptyList(),
    val showLegend: Boolean = true,
    val showTaskChipOnOrb: Boolean = true
) {
    fun sanitized(): OrbHudConfig {
        val cleanOpacity = opacityPercent.coerceIn(MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT)
        val cleanBuiltIns = enabledBuiltIns.distinct()
        val cleanCustom = customButtons
            .mapNotNull { btn ->
                val cleanLabel = btn.label.replace(Regex("[\\r\\n\\t]+"), " ").trim().take(24)
                val cleanCmd = btn.command.replace(Regex("[\\r\\n\\t]+"), " ").trim().take(220)
                val cleanPkg = btn.linkedPackage.trim().take(120)
                if (btn.id.isBlank() || cleanLabel.isEmpty() || (cleanCmd.isEmpty() && cleanPkg.isEmpty())) {
                    null
                } else {
                    btn.copy(label = cleanLabel, command = cleanCmd, linkedPackage = cleanPkg)
                }
            }
            .distinctBy { it.id }
            .take(MAX_CUSTOM_BUTTONS)
        return copy(
            opacityPercent = cleanOpacity,
            enabledBuiltIns = cleanBuiltIns,
            customButtons = cleanCustom
        )
    }

    fun isBuiltInEnabled(id: OrbHudButtonId): Boolean = id in enabledBuiltIns

    fun withOpacity(percent: Int): OrbHudConfig {
        return copy(opacityPercent = percent.coerceIn(MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT))
    }

    fun toggleBuiltIn(id: OrbHudButtonId): OrbHudConfig {
        val updated = if (id in enabledBuiltIns) {
            enabledBuiltIns.filterNot { it == id }
        } else {
            val selected = (enabledBuiltIns + id).toSet()
            OrbHudButtonId.entries.filter { it in selected }
        }
        return copy(enabledBuiltIns = updated)
    }

    fun addCustomButton(
        label: String,
        command: String,
        linkedPackage: String = "",
        isTaskMode: Boolean = false,
        idGen: () -> String = { "orb_btn_${System.currentTimeMillis()}" }
    ): OrbHudConfig {
        val cleanLabel = label.replace(Regex("[\\r\\n\\t]+"), " ").trim().take(24)
        val cleanCmd = command.replace(Regex("[\\r\\n\\t]+"), " ").trim().take(220)
        val cleanPkg = linkedPackage.trim().take(120)
        if (cleanLabel.isEmpty() || (cleanCmd.isEmpty() && cleanPkg.isEmpty())) return this
        val newBtn = OrbCustomButton(
            id = idGen(),
            label = cleanLabel,
            command = cleanCmd,
            linkedPackage = cleanPkg,
            isTaskMode = isTaskMode
        )
        return copy(customButtons = (customButtons + newBtn).takeLast(MAX_CUSTOM_BUTTONS)).sanitized()
    }

    fun removeCustomButton(id: String): OrbHudConfig {
        return copy(customButtons = customButtons.filterNot { it.id == id })
    }

    /**
     * Maps opacityPercent (45..95) -> translucent HUD panel background alpha (115..242).
     */
    fun computePanelBgAlpha(): Int {
        val p = opacityPercent.coerceIn(MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT)
        val ratio = (p - MIN_OPACITY_PERCENT).toFloat() / (MAX_OPACITY_PERCENT - MIN_OPACITY_PERCENT).toFloat()
        return (115f + ratio * (242f - 115f)).toInt().coerceIn(0, 255)
    }

    /**
     * Maps opacityPercent (45..95) -> translucent button fill alpha (125..230).
     */
    fun computeButtonBgAlpha(): Int {
        val p = opacityPercent.coerceIn(MIN_OPACITY_PERCENT, MAX_OPACITY_PERCENT)
        val ratio = (p - MIN_OPACITY_PERCENT).toFloat() / (MAX_OPACITY_PERCENT - MIN_OPACITY_PERCENT).toFloat()
        return (125f + ratio * (230f - 125f)).toInt().coerceIn(0, 255)
    }

    companion object {
        const val MIN_OPACITY_PERCENT = 45
        const val MAX_OPACITY_PERCENT = 95
        const val DEFAULT_OPACITY_PERCENT = 72
        const val MAX_CUSTOM_BUTTONS = 12

        val DEFAULT_ENABLED_BUILT_INS: List<OrbHudButtonId> = listOf(
            OrbHudButtonId.SPEAK,
            OrbHudButtonId.CAST,
            OrbHudButtonId.AUTO,
            OrbHudButtonId.KILL,
            OrbHudButtonId.VOICE_TASK,
            OrbHudButtonId.TYPE_TASK,
            OrbHudButtonId.ASK_SCREEN,
            OrbHudButtonId.CHAT,
            OrbHudButtonId.SCAN,
            OrbHudButtonId.REMINDER,
            OrbHudButtonId.NOTES,
            OrbHudButtonId.TORCH,
            OrbHudButtonId.VOL_UP,
            OrbHudButtonId.VOL_DOWN,
            OrbHudButtonId.BACK,
            OrbHudButtonId.HOME,
            OrbHudButtonId.RECENTS,
            OrbHudButtonId.SCROLL_DOWN,
            OrbHudButtonId.SWIPE_LEFT,
            OrbHudButtonId.SWIPE_RIGHT,
            OrbHudButtonId.PLAY_PAUSE,
            OrbHudButtonId.OPEN_APP,
            OrbHudButtonId.SCANNER,
            OrbHudButtonId.SCREENSHOT,
            OrbHudButtonId.SCREEN_REC
        )
    }
}
