package com.jarvislite.app.model

import com.jarvislite.app.accessibility.ParsedScreenTarget
import kotlin.math.abs

/**
 * Compact fingerprint of the active non-sensitive Android window used to verify
 * that a screen finished transitioning and settled before running the next task step.
 */
data class UiWindowSignature(
    val packageName: String,
    val elementCount: Int,
    val topLabelsHash: Int,
    val hasEditableField: Boolean
) {
    fun hasChangedFrom(other: UiWindowSignature?): Boolean {
        if (other == null) return true
        if (!packageName.equals(other.packageName, ignoreCase = true)) return true
        if (topLabelsHash != other.topLabelsHash) return true
        return abs(elementCount - other.elementCount) >= 2
    }

    fun isStableMatch(other: UiWindowSignature?): Boolean {
        if (other == null) return false
        return packageName.equals(other.packageName, ignoreCase = true) &&
            topLabelsHash == other.topLabelsHash &&
            elementCount == other.elementCount
    }
}

/**
 * Pure-Kotlin timing and readiness rules that stop multi-step tasks from rushing ahead
 * before an app opens, navigates, or renders target buttons/input fields.
 */
object TaskStepTimingPolicy {

    private val APP_LAUNCH_ACTIONS = setOf(
        ActionType.OPEN_APP,
        ActionType.PLAY_YOUTUBE,
        ActionType.OPEN_SETTINGS,
        ActionType.SEARCH_WEB,
        ActionType.NAVIGATE_MAPS
    )

    private val GLOBAL_NO_WAIT_TARGETS = setOf(
        "scroll_down",
        "scroll_up",
        "swipe_left",
        "swipe_right",
        "go_back",
        "back",
        "go_home",
        "home",
        "open_recents",
        "recents",
        "open_notifications",
        "notifications",
        "open_quick_settings",
        "quick_settings"
    )

    fun shouldWaitForScreenChange(action: ActionType, target: String): Boolean {
        if (action in APP_LAUNCH_ACTIONS) return true
        if (action != ActionType.SCREEN_ACTION) return false
        val lower = target.trim().lowercase()
        if (lower.startsWith("read_screen")) return false
        return lower.startsWith("click_text:") ||
            lower.startsWith("tap_id:") ||
            lower.startsWith("tap_xy:") ||
            lower.startsWith("long_press_xy:") ||
            lower.startsWith("type_") ||
            lower in GLOBAL_NO_WAIT_TARGETS
    }

    fun minTransitionWaitMs(
        completedAction: ActionType,
        completedTarget: String,
        upcomingAction: ActionType?
    ): Long {
        val upcomingNeedsUi = upcomingAction == ActionType.SCREEN_ACTION ||
            upcomingAction == ActionType.TAKE_SCREENSHOT
        if (completedAction in APP_LAUNCH_ACTIONS) {
            return if (upcomingNeedsUi) 2200L else 1100L
        }
        if (completedAction == ActionType.SCREEN_ACTION && upcomingNeedsUi) {
            val lower = completedTarget.trim().lowercase()
            return if (lower.startsWith("scroll_") || lower.startsWith("swipe_")) {
                950L
            } else {
                1350L
            }
        }
        return 550L
    }

    fun maxSettleWaitMs(completedAction: ActionType, upcomingAction: ActionType?): Long {
        val upcomingNeedsUi = upcomingAction == ActionType.SCREEN_ACTION ||
            upcomingAction == ActionType.TAKE_SCREENSHOT
        return when {
            completedAction in APP_LAUNCH_ACTIONS -> if (upcomingNeedsUi) 6500L else 3000L
            completedAction == ActionType.SCREEN_ACTION -> if (upcomingNeedsUi) 4200L else 1200L
            else -> 1200L
        }
    }

    fun maxTargetAppearanceWaitMs(
        parsedTarget: ParsedScreenTarget,
        afterAppLaunch: Boolean
    ): Long {
        return when (parsedTarget) {
            is ParsedScreenTarget.ClickText,
            is ParsedScreenTarget.TypeIntoLabel,
            is ParsedScreenTarget.TypeText,
            is ParsedScreenTarget.ReadScreen -> if (afterAppLaunch) 5500L else 3800L

            is ParsedScreenTarget.TapId,
            is ParsedScreenTarget.TapXY,
            is ParsedScreenTarget.LongPressXY,
            is ParsedScreenTarget.TypeInto -> if (afterAppLaunch) 3200L else 1800L

            else -> 1200L
        }
    }

    fun isStepAlreadyDoneMarker(action: AssistantAction): Boolean {
        return action.action == ActionType.NONE &&
            action.target.trim().equals("step_already_done", ignoreCase = true)
    }
}
