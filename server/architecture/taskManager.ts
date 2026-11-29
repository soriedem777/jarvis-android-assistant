import crypto from 'crypto';
import {
  IntegrationId,
  IntegrationOperation,
  JarvisTaskRecord,
  TaskStage,
} from './types';

const MAX_TASKS = 80;

export class TaskManager {
  private readonly tasks: JarvisTaskRecord[] = [];

  createTask(input: {
    title: string;
    integrationId: IntegrationId;
    operation: IntegrationOperation;
  }): JarvisTaskRecord {
    const now = new Date().toISOString();
    const record: JarvisTaskRecord = {
      id: `task-${crypto.randomUUID()}`,
      title: input.title.trim().slice(0, 140),
      integrationId: input.integrationId,
      operation: input.operation,
      stage: 'queued',
      nonBlockingForLive: true,
      steps: [
        {
          stage: 'queued',
          message: 'Solicitação registrada no Gerenciador de Tarefas (assíncrono; sem bloqueio do Gemini Live).',
          timestamp: now,
        },
      ],
      createdAt: now,
      updatedAt: now,
    };

    this.tasks.unshift(record);
    if (this.tasks.length > MAX_TASKS) {
      this.tasks.length = MAX_TASKS;
    }

    return this.cloneTask(record);
  }

  advanceStage(
    taskId: string,
    stage: TaskStage,
    message: string,
    extras?: {
      confirmationId?: string;
      resultSummary?: string;
      errorDetail?: string;
    }
  ): JarvisTaskRecord | undefined {
    const task = this.tasks.find((t) => t.id === taskId);
    if (!task) return undefined;

    const now = new Date().toISOString();
    task.stage = stage;
    task.updatedAt = now;
    if (extras?.confirmationId) task.confirmationId = extras.confirmationId;
    if (extras?.resultSummary) task.resultSummary = extras.resultSummary.slice(0, 400);
    if (extras?.errorDetail) task.errorDetail = extras.errorDetail.slice(0, 300);

    task.steps.push({
      stage,
      message: message.slice(0, 240),
      timestamp: now,
    });

    return this.cloneTask(task);
  }

  listTasks(): JarvisTaskRecord[] {
    return this.tasks.map((t) => this.cloneTask(t));
  }

  getTask(taskId: string): JarvisTaskRecord | undefined {
    const found = this.tasks.find((t) => t.id === taskId);
    return found ? this.cloneTask(found) : undefined;
  }

  private cloneTask(t: JarvisTaskRecord): JarvisTaskRecord {
    return {
      ...t,
      steps: t.steps.map((s) => ({ ...s })),
    };
  }
}
