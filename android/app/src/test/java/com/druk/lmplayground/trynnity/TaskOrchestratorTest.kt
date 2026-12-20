package com.druk.lmplayground.trynnity

import org.junit.Assert.*
import org.junit.Test

class TaskOrchestratorTest {
    private class Auth(var permissions: Set<String> = emptySet(), var approved: Boolean = false) : TaskAuthorization {
        var confirmations = 0
        override fun grantedPermissions() = permissions
        override fun confirm(plan: TaskPlan, stepsRequiringConfirmation: List<PlannedTaskStep>): Boolean {
            confirmations++; return approved
        }
    }
    private fun step(id: String, risk: AuditRisk = AuditRisk.READ_ONLY, permissions: Set<String> = emptySet()) =
        PlannedTaskStep(id, id, "skill.$id", requiredPermissions = permissions, risk = risk)

    @Test fun readOnlyRunsWithoutConfirmation() {
        val auth = Auth(); val calls = mutableListOf<String>()
        val result = TaskOrchestrator(auth, TaskActionExecutor { calls += it.id; TaskActionOutcome(true, "ok") },
            InMemoryActionAuditTrail()).execute(TaskPlan("p1", "read", listOf(step("read"))))
        assertEquals(TaskPlanStatus.COMPLETED, result.status)
        assertEquals(listOf("read"), calls); assertEquals(0, auth.confirmations)
    }

    @Test fun declinedApprovalPreventsPartialExecution() {
        val auth = Auth(approved = false); val calls = mutableListOf<String>()
        val result = TaskOrchestrator(auth, TaskActionExecutor { calls += it.id; TaskActionOutcome(true, "ok") },
            InMemoryActionAuditTrail()).execute(TaskPlan("p2", "mixed", listOf(step("read"), step("write", AuditRisk.SENSITIVE))))
        assertEquals(TaskPlanStatus.REQUIRES_CONFIRMATION, result.status)
        assertTrue(calls.isEmpty()); assertEquals(1, auth.confirmations)
    }

    @Test fun missingPermissionBlocksWholePlan() {
        var calls = 0
        val result = TaskOrchestrator(Auth(approved = true),
            TaskActionExecutor { calls++; TaskActionOutcome(true, "ok") }, InMemoryActionAuditTrail())
            .execute(TaskPlan("p3", "calendar", listOf(step("calendar", permissions = setOf("READ_CALENDAR")))))
        assertEquals(TaskPlanStatus.BLOCKED, result.status); assertEquals(0, calls)
    }

    @Test fun failureStopsFollowingSteps() {
        val calls = mutableListOf<String>()
        val result = TaskOrchestrator(Auth(), TaskActionExecutor {
            calls += it.id; TaskActionOutcome(it.id != "first", "result")
        }, InMemoryActionAuditTrail()).execute(TaskPlan("p4", "sequence", listOf(step("first"), step("second"))))
        assertEquals(TaskPlanStatus.FAILED, result.status); assertEquals(listOf("first"), calls)
    }

    @Test(expected = IllegalArgumentException::class)
    fun duplicateStepIdsAreRejected() {
        TaskOrchestrator(Auth(), TaskActionExecutor { TaskActionOutcome(true, "ok") }, InMemoryActionAuditTrail())
            .execute(TaskPlan("p5", "bad", listOf(step("same"), step("same"))))
    }
}
