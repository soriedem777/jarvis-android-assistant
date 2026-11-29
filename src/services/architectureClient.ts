import {
  ArchitectureOverviewSnapshot,
  ModularIntegrationId,
  ModularOperation,
} from '../types/architecture';

export async function fetchArchitectureOverview(): Promise<ArchitectureOverviewSnapshot> {
  const resp = await fetch('/api/architecture/overview');
  const data = await resp.json();
  if (!resp.ok) {
    throw new Error(data?.error || 'Não foi possível carregar a arquitetura modular.');
  }
  return data;
}

export async function updateIntegrationSetting(
  integrationId: ModularIntegrationId,
  patch: {
    enabled?: boolean;
    operations?: Partial<Record<ModularOperation, boolean>>;
  }
): Promise<{ rejectedChanges: string[] }> {
  const resp = await fetch(`/api/architecture/settings/${encodeURIComponent(integrationId)}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(patch),
  });
  const data = await resp.json();
  if (!resp.ok) {
    throw new Error(data?.error || 'Falha ao atualizar configuração da integração.');
  }
  return {
    rejectedChanges: Array.isArray(data?.rejectedChanges) ? data.rejectedChanges : [],
  };
}

export async function submitArchitectureTask(input: {
  title: string;
  integrationId: ModularIntegrationId;
  operation: ModularOperation;
  actionType?: string;
  payload?: Record<string, unknown>;
}) {
  const resp = await fetch('/api/architecture/tasks', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(input),
  });
  const data = await resp.json();
  if (!resp.ok) {
    throw new Error(data?.error || 'Falha ao registrar tarefa modular.');
  }
  return data.task;
}

export async function decideArchitectureConfirmation(
  id: string,
  decision: 'approve' | 'reject',
  editedPayloadSummary?: string
) {
  const resp = await fetch(`/api/architecture/confirmations/${encodeURIComponent(id)}/decide`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ decision, editedPayloadSummary }),
  });
  const data = await resp.json();
  if (!resp.ok) {
    throw new Error(data?.error || 'Falha ao processar confirmação.');
  }
  return data.confirmation;
}

export async function createNotificationBlueprint(input: {
  title: string;
  message: string;
  channel: 'reminders' | 'alerts' | 'assistant';
  scheduledForIso?: string;
}) {
  const resp = await fetch('/api/architecture/notifications', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(input),
  });
  const data = await resp.json();
  if (!resp.ok) {
    throw new Error(data?.error || 'Falha ao criar lembrete estrutural.');
  }
  return data.notification;
}

export async function updateNotificationBlueprintStatus(
  id: string,
  status: 'acknowledged' | 'cancelled'
) {
  const resp = await fetch(`/api/architecture/notifications/${encodeURIComponent(id)}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ status }),
  });
  const data = await resp.json();
  if (!resp.ok) {
    throw new Error(data?.error || 'Falha ao atualizar lembrete.');
  }
  return data.notification;
}
