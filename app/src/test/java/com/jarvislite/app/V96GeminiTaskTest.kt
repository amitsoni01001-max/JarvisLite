package com.jarvislite.app

import com.jarvislite.app.model.ActionType
import com.jarvislite.app.model.PlannedStep
import com.jarvislite.app.model.TaskPlanFormatter
import com.jarvislite.app.model.TaskRunStatus
import com.jarvislite.app.model.TaskStepStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V96GeminiTaskTest {

    @Test
    fun detectsTaskRequestsAndStripsPrefixesCleanly() {
        assertTrue(TaskPlanFormatter.looksLikeTaskRequest("Task: YouTube kholo"))
        assertTrue(TaskPlanFormatter.looksLikeTaskRequest("step by step settings khol kar screenshot lo"))
        assertTrue(TaskPlanFormatter.looksLikeTaskRequest("charan dar charan torch on karo phir volume 50 karo"))
        assertTrue(TaskPlanFormatter.looksLikeTaskRequest("चरण दर चरण कैमरा खोलो"))
        assertTrue(TaskPlanFormatter.looksLikeTaskRequest("YouTube khol kar Arijit search karo"))
        assertTrue(TaskPlanFormatter.looksLikeTaskRequest("torch on karo aur volume 50% karo"))
        assertFalse(TaskPlanFormatter.looksLikeTaskRequest("time kya hua"))
        assertFalse(TaskPlanFormatter.looksLikeTaskRequest(""))

        assertEquals("YouTube kholo", TaskPlanFormatter.stripTaskPrefix("Task: YouTube kholo"))
        assertEquals("camera kholo", TaskPlanFormatter.stripTaskPrefix("step by step camera kholo"))
        assertEquals("torch on karo", TaskPlanFormatter.stripTaskPrefix("चरण दर चरण torch on karo"))
        assertEquals("Task:", TaskPlanFormatter.stripTaskPrefix("Task:"))
    }

    @Test
    fun formatsHindiAndEnglishStepTitlesAndPrefersExplicitTitle() {
        val explicit = PlannedStep(ActionType.OPEN_APP, "open_app", "YouTube", "", title = "यूट्यूब ऐप खोलें")
        assertEquals("यूट्यूब ऐप खोलें", TaskPlanFormatter.formatStepTitle(explicit, "hi-IN"))

        val torch = PlannedStep(ActionType.TOGGLE_FLASHLIGHT, "toggle_flashlight", "on", "")
        assertEquals("Torch ON karo", TaskPlanFormatter.formatStepTitle(torch, "hi-IN"))
        assertEquals("Turn flashlight ON", TaskPlanFormatter.formatStepTitle(torch, "en-IN"))

        val typeLabel = PlannedStep(
            ActionType.SCREEN_ACTION,
            "screen_action",
            "type_into_label:Search|Arijit|enter",
            ""
        )
        assertTrue(TaskPlanFormatter.formatStepTitle(typeLabel, "hi-IN").contains("Search"))
        assertTrue(TaskPlanFormatter.formatStepTitle(typeLabel, "hi-IN").contains("Arijit"))
        assertTrue(TaskPlanFormatter.formatStepTitle(typeLabel, "en-IN").startsWith("Type 'Arijit'"))

        val title = TaskPlanFormatter.buildTaskTitle("Task: Torch aur YouTube", listOf(torch), "", "hi-IN")
        assertEquals("Torch aur YouTube", title)
        val explicitTaskTitle = TaskPlanFormatter.buildTaskTitle("Goal", listOf(torch), "My Custom Goal", "hi-IN")
        assertEquals("My Custom Goal", explicitTaskTitle)
    }

    @Test
    fun tracksFullLifecycleAndAdaptiveVisionFlag() {
        val steps = listOf(
            PlannedStep(ActionType.TOGGLE_FLASHLIGHT, "toggle_flashlight", "on", ""),
            PlannedStep(ActionType.OPEN_APP, "open_app", "YouTube", ""),
            PlannedStep(ActionType.SCREEN_ACTION, "screen_action", "type_into_label:Search|Arijit|enter", "")
        )
        var plan = TaskPlanFormatter.createPlanning(id = 42L, goal = "Task: Music mode", localeTag = "hi-IN", nowMs = 1000L)
        assertEquals(TaskRunStatus.PLANNING, plan.status)
        assertTrue(plan.isActive)
        assertEquals(0f, plan.progressFraction, 0f)
        assertNull(plan.activeStep)

        plan = TaskPlanFormatter.populatePlan(plan, "Music Mode", steps, "hi-IN")
        assertEquals(TaskRunStatus.RUNNING, plan.status)
        assertEquals(3, plan.totalCount)
        assertEquals(0, plan.completedCount)

        plan = TaskPlanFormatter.markStepRunning(plan, 1, "Chalu ho raha hai")
        assertEquals(TaskStepStatus.RUNNING, plan.steps[0].status)
        assertEquals(1, plan.activeStep?.index)
        plan = TaskPlanFormatter.markStepCompleted(plan, 1, "Torch ON")
        assertEquals(1, plan.completedCount)
        assertEquals(1f / 3f, plan.progressFraction, 0.001f)

        plan = TaskPlanFormatter.markStepAwaitingConfirmation(plan, 2, "Confirm app open")
        assertEquals(TaskRunStatus.AWAITING_CONFIRMATION, plan.status)
        assertEquals(TaskStepStatus.AWAITING_CONFIRMATION, plan.steps[1].status)
        plan = TaskPlanFormatter.markStepRunning(plan, 2, "Opening")
        assertEquals(TaskRunStatus.RUNNING, plan.status)
        plan = TaskPlanFormatter.markStepCompleted(plan, 2, "Opened")

        plan = TaskPlanFormatter.markStepCompleted(plan, 3, "Screen dekh kar poora kiya", isAdaptiveVision = true)
        assertTrue(plan.steps[2].isAdaptiveVisionStep)
        assertEquals(1f, plan.progressFraction, 0.001f)

        plan = TaskPlanFormatter.markAllCompleted(plan, "Sabhi 3 charan poore hue", nowMs = 4000L)
        assertEquals(TaskRunStatus.COMPLETED, plan.status)
        assertFalse(plan.isActive)
        assertEquals(4000L, plan.finishedAtMs)
    }

    @Test
    fun failedBlockedAndCancelledSkipRemainingPendingSteps() {
        val steps = listOf(
            PlannedStep(ActionType.TOGGLE_FLASHLIGHT, "toggle_flashlight", "on", ""),
            PlannedStep(ActionType.OPEN_APP, "open_app", "YouTube", ""),
            PlannedStep(ActionType.TAKE_SCREENSHOT, "take_screenshot", "", "")
        )
        val base = TaskPlanFormatter.populatePlan(
            TaskPlanFormatter.createPlanning(1L, "Test", "hi-IN", 10L),
            "Test",
            steps,
            "hi-IN"
        )

        val failed = TaskPlanFormatter.markStepFailed(
            TaskPlanFormatter.markStepCompleted(base, 1, "OK"),
            2,
            "App not found",
            nowMs = 50L
        )
        assertEquals(TaskRunStatus.FAILED, failed.status)
        assertEquals(TaskStepStatus.COMPLETED, failed.steps[0].status)
        assertEquals(TaskStepStatus.FAILED, failed.steps[1].status)
        assertEquals(TaskStepStatus.SKIPPED, failed.steps[2].status)
        assertFalse(failed.isActive)

        val blocked = TaskPlanFormatter.markStepBlocked(base, 1, "Banking shield", nowMs = 60L)
        assertEquals(TaskRunStatus.BLOCKED, blocked.status)
        assertEquals(TaskStepStatus.BLOCKED, blocked.steps[0].status)
        assertEquals(TaskStepStatus.SKIPPED, blocked.steps[1].status)
        assertEquals(TaskStepStatus.SKIPPED, blocked.steps[2].status)

        val cancelled = TaskPlanFormatter.markCancelled(
            TaskPlanFormatter.markStepRunning(base, 2),
            "Stopped by user",
            nowMs = 70L
        )
        assertEquals(TaskRunStatus.CANCELLED, cancelled.status)
        assertEquals(TaskStepStatus.SKIPPED, cancelled.steps[0].status)
        assertEquals(TaskStepStatus.SKIPPED, cancelled.steps[1].status)
        assertEquals(TaskStepStatus.SKIPPED, cancelled.steps[2].status)
        assertFalse(cancelled.isActive)
    }
}
