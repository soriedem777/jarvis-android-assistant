package com.druk.lmplayground.trynnity

import java.util.concurrent.atomic.AtomicBoolean

enum class TaskPlanStatus { COMPLETED, REQUIRES_CONFIRMATION, BLOCKED, FAILED, CANCELLED }
enum class TaskStepStatus { SUCCEEDED, FAILED, BLOCKED, CANCELLED }

data class PlannedTaskStep(
    val id: String, val title: String, val actionKey: String,
    val arguments: Map<String, String> = emptyMap(),
    val requiredPermissions: Set<String> = emptySet(),
    val risk: AuditRisk = AuditRisk.READ_ONLY,
)
data class TaskPlan(val id: String, val goal: String, val steps: List<PlannedTaskStep>)
data class TaskActionOutcome(val success: Boolean, val summary: String)
data class TaskStepResult(val stepId: String, val status: TaskStepStatus, val summary: String)
data class TaskPlanResult(
    val planId: String, val status: TaskPlanStatus,
    val steps: List<TaskStepResult>, val message: String,
)

interface TaskAuthorization {
    fun grantedPermissions(): Set<String>
    /** Show exact operations and consequences. Return true only after explicit user approval. */
    fun confirm(plan: TaskPlan, stepsRequiringConfirmation: List<PlannedTaskStep>): Boolean
}
fun interface TaskActionExecutor { fun execute(step: PlannedTaskStep): TaskActionOutcome }

/**
 * Deterministic plan runner. It checks every permission and obtains approval
 * before the first side effect, stops on failure, and supports cancellation.
 */
class TaskOrchestrator(
    private val authorization: TaskAuthorization,
    private val executor: TaskActionExecutor,
    private val audit: ActionAuditTrail,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val cancelled = AtomicBoolean(false)
    fun cancel() { cancelled.set(true) }

    fun execute(plan: TaskPlan): TaskPlanResult {
        validate(plan)
        cancelled.set(false)
        val granted = authorization.grantedPermissions()
        val missing = plan.steps.flatMap { step ->
            (step.requiredPermissions - granted).map { step.id to it }
        }
        if (missing.isNotEmpty()) {
            plan.steps.forEach { audit.append(entry(it, AuditStatus.BLOCKED, "Permissão ausente; nenhuma ação executada.")) }
            return TaskPlanResult(plan.id, TaskPlanStatus.BLOCKED, emptyList(),
                "Permissões necessárias não concedidas: ${missing.joinToString { "${it.first}: ${it.second}" }}. Nenhuma ação foi executada.")
        }

        val needsApproval = plan.steps.filter { it.risk != AuditRisk.READ_ONLY }
        if (needsApproval.isNotEmpty() && !authorization.confirm(plan, needsApproval)) {
            needsApproval.forEach { audit.append(entry(it, AuditStatus.BLOCKED, "Aguardando autorização; execução não iniciada.")) }
            return TaskPlanResult(plan.id, TaskPlanStatus.REQUIRES_CONFIRMATION, emptyList(),
                "A execução exige confirmação explícita. Nenhuma ação foi executada.")
        }

        val results = mutableListOf<TaskStepResult>()
        for (step in plan.steps) {
            if (cancelled.get()) {
                results += TaskStepResult(step.id, TaskStepStatus.CANCELLED, "Execução cancelada.")
                audit.append(entry(step, AuditStatus.CANCELLED, "Cancelada antes desta etapa."))
                return TaskPlanResult(plan.id, TaskPlanStatus.CANCELLED, results, "Execução cancelada.")
            }
            audit.append(entry(step, AuditStatus.STARTED, "Etapa iniciada: ${step.title}"))
            val outcome = runCatching { executor.execute(step) }
            if (outcome.isFailure || !outcome.getOrThrow().success) {
                val reason = outcome.exceptionOrNull()?.message?.take(180)
                    ?: outcome.getOrNull()?.summary?.take(180) ?: "Falha não identificada."
                results += TaskStepResult(step.id, TaskStepStatus.FAILED, reason)
                audit.append(entry(step, AuditStatus.FAILED, reason))
                return TaskPlanResult(plan.id, TaskPlanStatus.FAILED, results,
                    "A execução parou após uma falha. As etapas seguintes não foram iniciadas.")
            }
            val summary = outcome.getOrThrow().summary
            results += TaskStepResult(step.id, TaskStepStatus.SUCCEEDED, summary)
            audit.append(entry(step, AuditStatus.SUCCEEDED, summary))
        }
        return TaskPlanResult(plan.id, TaskPlanStatus.COMPLETED, results, "Todas as etapas foram concluídas.")
    }

    private fun entry(step: PlannedTaskStep, status: AuditStatus, summary: String) =
        ActionAuditEntry("${planSafeId(step.id)}-${clock()}", step.actionKey, status, step.risk, summary, clock())

    private fun planSafeId(id: String) = id.filter { it.isLetterOrDigit() || it == '-' }.take(40).ifBlank { "step" }

    private fun validate(plan: TaskPlan) {
        require(plan.id.isNotBlank() && plan.goal.isNotBlank())
        require(plan.steps.isNotEmpty() && plan.steps.size <= 20) { "A task plan must contain 1 to 20 steps" }
        require(plan.steps.all { it.id.isNotBlank() && it.title.isNotBlank() && it.actionKey.isNotBlank() })
        require(plan.steps.map { it.id }.distinct().size == plan.steps.size) { "Task step ids must be unique" }
    }
}
