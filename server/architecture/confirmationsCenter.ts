import crypto from 'crypto';
import {
  ConfirmationRequestRecord,
  IntegrationId,
  IntegrationOperation,
} from './types';

const MAX_CONFIRMATIONS = 100;

export class ConfirmationsCenter {
  private readonly items: ConfirmationRequestRecord[] = [];

  createConfirmation(input: {
    taskId?: string;
    integrationId: IntegrationId;
    operation: IntegrationOperation;
    actionType: string;
    title: string;
    description: string;
    payloadSummary: string;
    blocked?: boolean;
    decisionNote?: string;
  }): ConfirmationRequestRecord {
    const record: ConfirmationRequestRecord = {
      id: `conf-${crypto.randomUUID()}`,
      taskId: input.taskId,
      integrationId: input.integrationId,
      operation: input.operation,
      actionType: input.actionType.slice(0, 80),
      title: input.title.slice(0, 120),
      description: input.description.slice(0, 320),
      payloadSummary: input.payloadSummary.slice(0, 500),
      requiresExplicitConfirmation: true,
      status: input.blocked ? 'blocked' : 'pending',
      decisionNote: input.decisionNote,
      createdAt: new Date().toISOString(),
    };

    this.items.unshift(record);
    if (this.items.length > MAX_CONFIRMATIONS) {
      this.items.length = MAX_CONFIRMATIONS;
    }

    return { ...record };
  }

  listConfirmations(): ConfirmationRequestRecord[] {
    return this.items.map((item) => ({ ...item }));
  }

  getById(id: string): ConfirmationRequestRecord | undefined {
    const found = this.items.find((item) => item.id === id);
    return found ? { ...found } : undefined;
  }

  decideConfirmation(
    id: string,
    decision: 'approve' | 'reject',
    options?: {
      editedPayloadSummary?: string;
      note?: string;
    }
  ): {
    ok: boolean;
    record?: ConfirmationRequestRecord;
    error?: string;
  } {
    const target = this.items.find((item) => item.id === id);
    if (!target) {
      return { ok: false, error: 'Solicitação de confirmação não encontrada.' };
    }
    if (target.status === 'blocked') {
      return {
        ok: false,
        error: target.decisionNote || 'Esta operação está bloqueada por política da etapa atual.',
      };
    }
    if (target.status !== 'pending') {
      return {
        ok: false,
        error: `Confirmação já decidida anteriormente (${target.status}).`,
      };
    }

    if (decision === 'reject') {
      target.status = 'rejected';
      target.decisionNote = options?.note?.trim().slice(0, 200) || 'Recusado explicitamente pelo usuário.';
      target.decidedAt = new Date().toISOString();
      return { ok: true, record: { ...target } };
    }

    const edited = options?.editedPayloadSummary?.trim();
    if (edited) {
      target.payloadSummary = edited.slice(0, 500);
      target.status = 'edited_and_approved';
      target.decisionNote = options?.note?.trim().slice(0, 200) || 'Editado e autorizado explicitamente.';
    } else {
      target.status = 'approved';
      target.decisionNote = options?.note?.trim().slice(0, 200) || 'Autorizado explicitamente pelo usuário.';
    }
    target.decidedAt = new Date().toISOString();
    return { ok: true, record: { ...target } };
  }
}
