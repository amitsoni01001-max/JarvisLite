package com.jarvislite.app.model

import com.jarvislite.app.ai.MultiStepCommandParser

/**
 * Execution state of a single step inside a Gemini-style guided task.
 */
enum class TaskStepStatus {
    PENDING,
    RUNNING,
    AWAITING_CONFIRMATION,
    COMPLETED,
    FAILED,
    BLOCKED,
    SKIPPED
}

/**
 * Overall lifecycle state of a step-by-step guided task run.
 */
enum class TaskRunStatus {
    PLANNING,
    RUNNING,
    AWAITING_CONFIRMATION,
    COMPLETED,
    FAILED,
    CANCELLED,
    BLOCKED
}

/**
 * Immutable UI representation of a single step in a Gemini-style task checklist.
 */
data class TaskStepItem(
    val index: Int,
    val title: String,
    val action: ActionType,
    val target: String,
    val status: TaskStepStatus = TaskStepStatus.PENDING,
    val detail: String = "",
    val isAdaptiveVisionStep: Boolean = false
)

/**
 * Live state for a Gemini-style step-by-step ("चरण-दर-चरण") task plan.
 */
data class ActiveTaskPlan(
    val id: Long,
    val goal: String,
    val title: String,
    val status: TaskRunStatus,
    val steps: List<TaskStepItem>,
    val currentStepNumber: Int = 0,
    val summary: String = "",
    val startedAtMs: Long = 0L,
    val finishedAtMs: Long = 0L
) {
    val completedCount: Int
        get() = steps.count { it.status == TaskStepStatus.COMPLETED }

    val totalCount: Int
        get() = steps.size

    val progressFraction: Float
        get() = if (steps.isEmpty()) 0f else (completedCount.toFloat() / steps.size).coerceIn(0f, 1f)

    val isActive: Boolean
        get() = status == TaskRunStatus.PLANNING ||
            status == TaskRunStatus.RUNNING ||
            status == TaskRunStatus.AWAITING_CONFIRMATION

    val activeStep: TaskStepItem?
        get() = steps.firstOrNull {
            it.status == TaskStepStatus.RUNNING || it.status == TaskStepStatus.AWAITING_CONFIRMATION
        }

    val canRetryOrSkip: Boolean
        get() = status == TaskRunStatus.FAILED && steps.any { it.status == TaskStepStatus.FAILED }
}

/**
 * Pure Kotlin helpers for detecting task requests, formatting concise Hinglish/English
 * step titles, and applying immutable state transitions to [ActiveTaskPlan].
 */
object TaskPlanFormatter {

    private val TASK_MARKER_REGEX = Regex(
        "(?:\\btask\\b|\\bstep\\s+by\\s+step\\b|\\bcharan\\b|चरण|\\bplan\\b|\\bkhol\\s*kar\\b|\\bja\\s*kar\\b|\\bkar\\s*ke\\b|खोल\\s*कर|जा\\s*कर|कर\\s*के)",
        RegexOption.IGNORE_CASE
    )

    private val LEADING_TASK_PREFIX_REGEX = Regex(
        "^(?:task\\s*:|task\\s+|step\\s+by\\s+step\\s+|charan\\s+dar\\s+charan\\s+|चरण\\s+दर\\s+चरण\\s+|टास्क\\s*:|टास्क\\s+)",
        RegexOption.IGNORE_CASE
    )

    fun looksLikeTaskRequest(rawInput: String): Boolean {
        val clean = rawInput.trim()
        if (clean.isEmpty()) return false
        if (MultiStepCommandParser.looksMultiStep(clean)) return true
        return TASK_MARKER_REGEX.containsMatchIn(clean)
    }

    fun stripTaskPrefix(rawInput: String): String {
        val original = rawInput.trim()
        if (original.isEmpty()) return ""
        val stripped = original.replace(LEADING_TASK_PREFIX_REGEX, "").trim()
        return stripped.ifBlank { original }
    }

    fun formatStepTitle(step: PlannedStep, localeTag: String = "hi-IN"): String {
        val explicit = step.title.trim()
        if (explicit.isNotEmpty()) return explicit.take(54)

        val isHindi = localeTag.trim().lowercase().startsWith("hi")
        val t = step.target.trim()
        val lower = t.lowercase()
        val cleanAppRaw = t.removePrefix("pkg:").removePrefix("PKG:").substringAfterLast('.')
        val appLabel = cleanAppRaw.replaceFirstChar { it.uppercaseChar() }.take(20).ifBlank { "App" }

        return if (isHindi) {
            when (step.action) {
                ActionType.TOGGLE_FLASHLIGHT -> when (lower) {
                    "off" -> "Torch band karo"
                    "toggle" -> "Torch badlo"
                    else -> "Torch ON karo"
                }
                ActionType.ADJUST_VOLUME -> when {
                    lower.startsWith("set:") -> "Volume ${lower.substringAfter("set:").trim()}% karo"
                    lower == "up" -> "Volume badhao"
                    lower == "down" -> "Volume kam karo"
                    lower == "mute" -> "Volume mute karo"
                    lower == "unmute" -> "Volume unmute karo"
                    lower == "max" -> "Volume full karo"
                    else -> "Volume set karo"
                }
                ActionType.OPEN_APP -> "$appLabel kholo"
                ActionType.OPEN_CAMERA -> when (lower) {
                    "selfie" -> "Selfie camera kholo"
                    "video" -> "Video camera kholo"
                    else -> "Camera kholo"
                }
                ActionType.PLAY_YOUTUBE -> if (t.isNotBlank()) "YouTube: ${t.take(26)}" else "YouTube chalao"
                ActionType.MEDIA_CONTROL -> when (lower) {
                    "pause" -> "Media pause karo"
                    "stop" -> "Media stop karo"
                    "next" -> "Agla gaana chalao"
                    "previous", "prev" -> "Pichhla gaana chalao"
                    else -> "Media play karo"
                }
                ActionType.SET_TIMER -> "Timer set karo"
                ActionType.SET_ALARM -> {
                    val time = t.substringBefore('|').trim()
                    if (time.isNotEmpty()) "$time ka alarm lagao" else "Alarm lagao"
                }
                ActionType.SET_REMINDER -> when {
                    lower == "list" -> "Reminders dikhao"
                    lower.startsWith("delete:") -> "Reminder hatao"
                    lower.startsWith("complete:") -> "Reminder complete karo"
                    else -> "Reminder set karo"
                }
                ActionType.SEARCH_WEB -> if (t.isNotBlank()) "Search: ${t.take(26)}" else "Google search karo"
                ActionType.NAVIGATE_MAPS -> if (t.isNotBlank()) "Maps: ${t.take(24)}" else "Maps kholo"
                ActionType.QUICK_NOTE -> when {
                    lower.startsWith("add:") || lower.startsWith("append:") -> "Note save karo"
                    lower == "read" || lower.startsWith("query:") -> "Notes padho"
                    lower == "open" -> "Notes page kholo"
                    lower.startsWith("delete:") -> "Note hatao"
                    lower == "clear" -> "Notes saaf karo"
                    else -> "Note update karo"
                }
                ActionType.MAKE_CALL -> if (t.isNotBlank()) "${t.take(20)} ko call" else "Call lagao"
                ActionType.SEND_WHATSAPP -> {
                    val who = t.substringBefore('|').trim()
                    if (who.isNotEmpty()) "WhatsApp: ${who.take(18)}" else "WhatsApp message"
                }
                ActionType.SEND_SMS -> {
                    val who = t.substringBefore('|').trim()
                    if (who.isNotEmpty()) "SMS: ${who.take(18)}" else "SMS bhejo"
                }
                ActionType.OPEN_SETTINGS -> if (t.isNotBlank() && lower != "main") "${appLabel} settings kholo" else "Settings kholo"
                ActionType.DEVICE_STATUS -> "Phone status dekho"
                ActionType.SCREEN_CAST -> if (lower == "off") "Screen Cast OFF" else "Screen Cast ON"
                ActionType.TAKE_SCREENSHOT -> "Screenshot lo"
                ActionType.SCREEN_RECORD -> if (lower == "stop") "Recording save karo" else "Recording shuru karo"
                ActionType.OPEN_SCANNER -> when {
                    lower.startsWith("lidar") -> "3D LiDAR Scan karo"
                    lower.startsWith("lens") -> "Visual Scan & Search kholo"
                    lower.startsWith("ocr") -> "Text Scanner kholo"
                    lower.startsWith("solve") -> "Smart Solve kholo"
                    else -> "Document Scanner kholo"
                }
                ActionType.SCREEN_ACTION -> formatScreenActionTitle(t, isHindi = true)
                ActionType.NONE -> "Jawab do"
            }.take(54)
        } else {
            when (step.action) {
                ActionType.TOGGLE_FLASHLIGHT -> when (lower) {
                    "off" -> "Turn flashlight OFF"
                    "toggle" -> "Toggle flashlight"
                    else -> "Turn flashlight ON"
                }
                ActionType.ADJUST_VOLUME -> when {
                    lower.startsWith("set:") -> "Set volume to ${lower.substringAfter("set:").trim()}%"
                    lower == "up" -> "Increase volume"
                    lower == "down" -> "Decrease volume"
                    lower == "mute" -> "Mute volume"
                    lower == "unmute" -> "Unmute volume"
                    lower == "max" -> "Set volume to max"
                    else -> "Adjust volume"
                }
                ActionType.OPEN_APP -> "Open $appLabel"
                ActionType.OPEN_CAMERA -> when (lower) {
                    "selfie" -> "Open selfie camera"
                    "video" -> "Open video camera"
                    else -> "Open camera"
                }
                ActionType.PLAY_YOUTUBE -> if (t.isNotBlank()) "Play ${t.take(26)}" else "Open YouTube"
                ActionType.MEDIA_CONTROL -> when (lower) {
                    "pause" -> "Pause media"
                    "stop" -> "Stop media"
                    "next" -> "Next track"
                    "previous", "prev" -> "Previous track"
                    else -> "Play media"
                }
                ActionType.SET_TIMER -> "Set timer"
                ActionType.SET_ALARM -> {
                    val time = t.substringBefore('|').trim()
                    if (time.isNotEmpty()) "Set alarm for $time" else "Set alarm"
                }
                ActionType.SET_REMINDER -> when {
                    lower == "list" -> "Show reminders"
                    lower.startsWith("delete:") -> "Remove reminder"
                    lower.startsWith("complete:") -> "Complete reminder"
                    else -> "Set reminder"
                }
                ActionType.SEARCH_WEB -> if (t.isNotBlank()) "Search ${t.take(26)}" else "Search web"
                ActionType.NAVIGATE_MAPS -> if (t.isNotBlank()) "Navigate to ${t.take(22)}" else "Open Maps"
                ActionType.QUICK_NOTE -> when {
                    lower.startsWith("add:") || lower.startsWith("append:") -> "Save note"
                    lower == "read" || lower.startsWith("query:") -> "Read notes"
                    lower == "open" -> "Open Apple Notes"
                    lower.startsWith("delete:") -> "Delete note"
                    lower == "clear" -> "Clear notes"
                    else -> "Update note"
                }
                ActionType.MAKE_CALL -> if (t.isNotBlank()) "Call ${t.take(20)}" else "Make call"
                ActionType.SEND_WHATSAPP -> {
                    val who = t.substringBefore('|').trim()
                    if (who.isNotEmpty()) "Message ${who.take(18)}" else "Send WhatsApp"
                }
                ActionType.SEND_SMS -> {
                    val who = t.substringBefore('|').trim()
                    if (who.isNotEmpty()) "SMS ${who.take(18)}" else "Send SMS"
                }
                ActionType.OPEN_SETTINGS -> if (t.isNotBlank() && lower != "main") "Open $appLabel settings" else "Open Settings"
                ActionType.DEVICE_STATUS -> "Check device status"
                ActionType.SCREEN_CAST -> if (lower == "off") "Turn Screen Cast OFF" else "Turn Screen Cast ON"
                ActionType.TAKE_SCREENSHOT -> "Take screenshot"
                ActionType.SCREEN_RECORD -> if (lower == "stop") "Stop & save recording" else "Start screen recording"
                ActionType.OPEN_SCANNER -> when {
                    lower.startsWith("lidar") -> "Open 3D LiDAR Scanner"
                    lower.startsWith("lens") -> "Open Visual Lens"
                    lower.startsWith("ocr") -> "Open OCR scanner"
                    lower.startsWith("solve") -> "Open Smart Solve"
                    else -> "Open Document Scanner"
                }
                ActionType.SCREEN_ACTION -> formatScreenActionTitle(t, isHindi = false)
                ActionType.NONE -> "Respond"
            }.take(54)
        }
    }

    private fun formatScreenActionTitle(target: String, isHindi: Boolean): String {
        val lower = target.lowercase()
        return when {
            lower.startsWith("read_screen") -> {
                val q = if (target.contains(':')) target.substringAfter(':').trim() else ""
                if (isHindi) {
                    if (q.isNotEmpty()) "Info padho: ${q.take(20)}" else "Screen se jankari lo"
                } else {
                    if (q.isNotEmpty()) "Read: ${q.take(22)}" else "Read screen info"
                }
            }
            lower.startsWith("type_into_label:") -> {
                val payload = target.substringAfter(":")
                val parts = payload.split("|")
                val field = parts.getOrNull(0)?.trim().orEmpty().ifBlank { "box" }
                val text = parts.getOrNull(1)?.trim().orEmpty()
                if (isHindi) {
                    if (text.isNotEmpty()) "${field.take(14)} me '${text.take(16)}' likho" else "${field.take(18)} me likho"
                } else {
                    if (text.isNotEmpty()) "Type '${text.take(16)}' in ${field.take(14)}" else "Type in ${field.take(18)}"
                }
            }
            lower.startsWith("type_into:") -> {
                val parts = target.substringAfter(":").split("|")
                val text = parts.getOrNull(1)?.trim().orEmpty()
                if (isHindi) {
                    if (text.isNotEmpty()) "'${text.take(20)}' type karo" else "Box me type karo"
                } else {
                    if (text.isNotEmpty()) "Type '${text.take(20)}'" else "Type into field"
                }
            }
            lower.startsWith("type_text:") -> {
                val text = target.substringAfter(":").substringBefore("|").trim()
                if (isHindi) {
                    if (text.isNotEmpty()) "'${text.take(20)}' likho" else "Text type karo"
                } else {
                    if (text.isNotEmpty()) "Type '${text.take(20)}'" else "Type text"
                }
            }
            lower.startsWith("click_text:") -> {
                val label = target.substringAfter(":").trim()
                if (isHindi) "'${label.take(22)}' par tap karo" else "Tap '${label.take(22)}'"
            }
            lower.startsWith("tap_id:") -> {
                val id = target.substringAfter(":").trim()
                if (isHindi) "Item #$id par tap karo" else "Tap item #$id"
            }
            lower.startsWith("tap_xy:") -> {
                if (isHindi) "Screen par tap karo" else "Tap on screen"
            }
            lower.startsWith("long_press_xy:") -> {
                if (isHindi) "Screen par hold karo" else "Long-press on screen"
            }
            lower == "scroll_down" -> if (isHindi) "Neeche scroll karo" else "Scroll down"
            lower == "scroll_up" -> if (isHindi) "Upar scroll karo" else "Scroll up"
            lower == "swipe_left" -> if (isHindi) "Baayein swipe karo" else "Swipe left"
            lower == "swipe_right" -> if (isHindi) "Daayein swipe karo" else "Swipe right"
            lower == "go_back" || lower == "back" -> if (isHindi) "Back jao" else "Go back"
            lower == "go_home" || lower == "home" -> if (isHindi) "Home screen par jao" else "Go home"
            lower == "open_recents" -> if (isHindi) "Recent apps kholo" else "Open recents"
            lower == "open_notifications" -> if (isHindi) "Notifications kholo" else "Open notifications"
            lower == "open_quick_settings" -> if (isHindi) "Quick settings kholo" else "Open quick settings"
            else -> if (isHindi) "Screen action karo" else "Perform screen action"
        }
    }

    fun buildTaskTitle(
        goal: String,
        steps: List<PlannedStep>,
        explicitTitle: String = "",
        localeTag: String = "hi-IN"
    ): String {
        val cleanExplicit = explicitTitle.trim()
        if (cleanExplicit.isNotEmpty()) return cleanExplicit.take(44)
        val cleanGoal = stripTaskPrefix(goal).replace(Regex("\\s+"), " ").trim()
        if (cleanGoal.isNotEmpty()) return cleanGoal.take(40)
        val isHindi = localeTag.trim().lowercase().startsWith("hi")
        return if (isHindi) "Task (${steps.size} charan)" else "Task (${steps.size} steps)"
    }

    fun createPlanning(
        id: Long,
        goal: String,
        localeTag: String = "hi-IN",
        nowMs: Long = 0L
    ): ActiveTaskPlan {
        val cleanGoal = stripTaskPrefix(goal)
        val isHindi = localeTag.trim().lowercase().startsWith("hi")
        return ActiveTaskPlan(
            id = id,
            goal = cleanGoal,
            title = cleanGoal.take(40).ifBlank { if (isHindi) "Naya Task" else "New Task" },
            status = TaskRunStatus.PLANNING,
            steps = emptyList(),
            currentStepNumber = 0,
            summary = if (isHindi) "चरण-दर-चरण योजना बना रही हूँ, सर..." else "Planning step-by-step, Sir...",
            startedAtMs = nowMs
        )
    }

    fun populatePlan(
        plan: ActiveTaskPlan,
        title: String,
        steps: List<PlannedStep>,
        localeTag: String = "hi-IN"
    ): ActiveTaskPlan {
        val items = steps.mapIndexed { idx, step ->
            TaskStepItem(
                index = idx + 1,
                title = formatStepTitle(step, localeTag),
                action = step.action,
                target = step.target,
                status = TaskStepStatus.PENDING
            )
        }
        return plan.copy(
            title = title.ifBlank { plan.title },
            status = if (items.isEmpty()) TaskRunStatus.COMPLETED else TaskRunStatus.RUNNING,
            steps = items,
            currentStepNumber = if (items.isEmpty()) 0 else 1,
            summary = ""
        )
    }

    fun markStepRunning(
        plan: ActiveTaskPlan,
        stepNumber: Int,
        detail: String = ""
    ): ActiveTaskPlan {
        val updated = plan.steps.map { item ->
            if (item.index == stepNumber) {
                item.copy(status = TaskStepStatus.RUNNING, detail = detail.ifBlank { item.detail })
            } else {
                item
            }
        }
        return plan.copy(
            status = TaskRunStatus.RUNNING,
            steps = updated,
            currentStepNumber = stepNumber.coerceIn(1, plan.steps.size.coerceAtLeast(1))
        )
    }

    fun markStepAwaitingConfirmation(
        plan: ActiveTaskPlan,
        stepNumber: Int,
        reason: String
    ): ActiveTaskPlan {
        val updated = plan.steps.map { item ->
            if (item.index == stepNumber) {
                item.copy(status = TaskStepStatus.AWAITING_CONFIRMATION, detail = reason)
            } else {
                item
            }
        }
        return plan.copy(
            status = TaskRunStatus.AWAITING_CONFIRMATION,
            steps = updated,
            currentStepNumber = stepNumber.coerceIn(1, plan.steps.size.coerceAtLeast(1))
        )
    }

    fun markStepCompleted(
        plan: ActiveTaskPlan,
        stepNumber: Int,
        detail: String = "",
        isAdaptiveVision: Boolean = false
    ): ActiveTaskPlan {
        val updated = plan.steps.map { item ->
            if (item.index == stepNumber) {
                item.copy(
                    status = TaskStepStatus.COMPLETED,
                    detail = detail.ifBlank { item.detail },
                    isAdaptiveVisionStep = item.isAdaptiveVisionStep || isAdaptiveVision
                )
            } else {
                item
            }
        }
        return plan.copy(
            steps = updated,
            currentStepNumber = stepNumber.coerceIn(1, plan.steps.size.coerceAtLeast(1))
        )
    }

    fun markStepFailed(
        plan: ActiveTaskPlan,
        stepNumber: Int,
        error: String,
        nowMs: Long = 0L
    ): ActiveTaskPlan {
        val updated = plan.steps.map { item ->
            when {
                item.index == stepNumber -> item.copy(status = TaskStepStatus.FAILED, detail = error)
                item.status == TaskStepStatus.PENDING || item.status == TaskStepStatus.RUNNING ->
                    item.copy(status = TaskStepStatus.SKIPPED)
                else -> item
            }
        }
        return plan.copy(
            status = TaskRunStatus.FAILED,
            steps = updated,
            currentStepNumber = stepNumber.coerceIn(0, plan.steps.size),
            summary = error,
            finishedAtMs = nowMs
        )
    }

    fun markStepBlocked(
        plan: ActiveTaskPlan,
        stepNumber: Int,
        reason: String,
        nowMs: Long = 0L
    ): ActiveTaskPlan {
        val updated = plan.steps.map { item ->
            when {
                item.index == stepNumber -> item.copy(status = TaskStepStatus.BLOCKED, detail = reason)
                item.status == TaskStepStatus.PENDING || item.status == TaskStepStatus.RUNNING ->
                    item.copy(status = TaskStepStatus.SKIPPED)
                else -> item
            }
        }
        return plan.copy(
            status = TaskRunStatus.BLOCKED,
            steps = updated,
            currentStepNumber = stepNumber.coerceIn(0, plan.steps.size),
            summary = reason,
            finishedAtMs = nowMs
        )
    }

    fun markCancelled(
        plan: ActiveTaskPlan,
        reason: String,
        nowMs: Long = 0L
    ): ActiveTaskPlan {
        val updated = plan.steps.map { item ->
            if (item.status == TaskStepStatus.PENDING ||
                item.status == TaskStepStatus.RUNNING ||
                item.status == TaskStepStatus.AWAITING_CONFIRMATION
            ) {
                item.copy(status = TaskStepStatus.SKIPPED)
            } else {
                item
            }
        }
        return plan.copy(
            status = TaskRunStatus.CANCELLED,
            steps = updated,
            summary = reason,
            finishedAtMs = nowMs
        )
    }

    fun markAllCompleted(
        plan: ActiveTaskPlan,
        summary: String,
        nowMs: Long = 0L
    ): ActiveTaskPlan {
        return plan.copy(
            status = TaskRunStatus.COMPLETED,
            currentStepNumber = plan.steps.size,
            summary = summary,
            finishedAtMs = nowMs
        )
    }

    /**
     * Resets the failed step and all subsequent steps to PENDING so execution can resume cleanly.
     */
    fun prepareRetryFromStep(
        plan: ActiveTaskPlan,
        stepNumber: Int
    ): ActiveTaskPlan {
        val updated = plan.steps.map { item ->
            if (item.index >= stepNumber) {
                item.copy(status = TaskStepStatus.PENDING, detail = "")
            } else {
                item
            }
        }
        return plan.copy(
            status = TaskRunStatus.RUNNING,
            steps = updated,
            currentStepNumber = stepNumber.coerceIn(1, plan.steps.size.coerceAtLeast(1)),
            summary = "",
            finishedAtMs = 0L
        )
    }

    /**
     * Marks the failed step SKIPPED and resets all subsequent steps to PENDING so remaining steps run.
     */
    fun prepareSkipFailedStep(
        plan: ActiveTaskPlan,
        stepNumber: Int
    ): ActiveTaskPlan {
        val updated = plan.steps.map { item ->
            when {
                item.index == stepNumber -> item.copy(status = TaskStepStatus.SKIPPED, detail = "Skipped")
                item.index > stepNumber -> item.copy(status = TaskStepStatus.PENDING, detail = "")
                else -> item
            }
        }
        val nextPending = updated.firstOrNull { it.status == TaskStepStatus.PENDING }
        return plan.copy(
            status = if (nextPending != null) TaskRunStatus.RUNNING else TaskRunStatus.COMPLETED,
            steps = updated,
            currentStepNumber = nextPending?.index ?: plan.steps.size,
            summary = if (nextPending != null) "" else "Remaining steps skipped.",
            finishedAtMs = 0L
        )
    }
}
