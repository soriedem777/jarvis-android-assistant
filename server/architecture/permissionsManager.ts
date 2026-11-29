import {
  IntegrationConfigRecord,
  IntegrationId,
  IntegrationOperation,
  OperationPermissionsMap,
} from './types';
import {
  CALENDAR_READONLY_SCOPE,
  TARGET_CALENDAR_GCP_PROJECT_ID,
} from '../calendarService';

const VALID_INTEGRATIONS: IntegrationId[] = [
  'google_calendar',
  'gmail',
  'outlook',
  'android_notifications',
];

const VALID_OPERATIONS: IntegrationOperation[] = ['read', 'create', 'edit', 'send'];

function createDefaultPermissions(integrationId: IntegrationId): OperationPermissionsMap {
  switch (integrationId) {
    case 'google_calendar':
      return {
        read: {
          operation: 'read',
          enabled: true,
          lockedByPolicy: false,
          requiresConfirmation: false,
          policyReason: 'Fase 1 ativa exclusivamente para leitura do calendário principal.',
        },
        create: {
          operation: 'create',
          enabled: false,
          lockedByPolicy: true,
          requiresConfirmation: true,
          policyReason: 'Bloqueado na Fase 1 (agenda mantida somente leitura até testes reais no Android).',
        },
        edit: {
          operation: 'edit',
          enabled: false,
          lockedByPolicy: true,
          requiresConfirmation: true,
          policyReason: 'Bloqueado na Fase 1 (agenda mantida somente leitura até testes reais no Android).',
        },
        send: {
          operation: 'send',
          enabled: false,
          lockedByPolicy: true,
          requiresConfirmation: true,
          policyReason: 'Não aplicável na Fase 1 de leitura do calendário.',
        },
      };

    case 'gmail':
      return {
        read: {
          operation: 'read',
          enabled: false,
          lockedByPolicy: false,
          requiresConfirmation: false,
          policyReason: 'Preparado estruturalmente; requer OAuth Gmail futuro em pivotal-myth-399017.',
        },
        create: {
          operation: 'create',
          enabled: false,
          lockedByPolicy: false,
          requiresConfirmation: true,
          policyReason: 'Criação de rascunho sempre requer confirmação explícita.',
        },
        edit: {
          operation: 'edit',
          enabled: false,
          lockedByPolicy: false,
          requiresConfirmation: true,
          policyReason: 'Edição de rascunhos requer confirmação explícita.',
        },
        send: {
          operation: 'send',
          enabled: false,
          lockedByPolicy: true,
          requiresConfirmation: true,
          policyReason: 'Envio automático de e-mails bloqueado por segurança nesta etapa.',
        },
      };

    case 'outlook':
      return {
        read: {
          operation: 'read',
          enabled: false,
          lockedByPolicy: false,
          requiresConfirmation: false,
          policyReason: 'Preparado estruturalmente para Microsoft Graph OAuth futuro.',
        },
        create: {
          operation: 'create',
          enabled: false,
          lockedByPolicy: false,
          requiresConfirmation: true,
          policyReason: 'Criação externa requer confirmação explícita.',
        },
        edit: {
          operation: 'edit',
          enabled: false,
          lockedByPolicy: false,
          requiresConfirmation: true,
          policyReason: 'Edição externa requer confirmação explícita.',
        },
        send: {
          operation: 'send',
          enabled: false,
          lockedByPolicy: true,
          requiresConfirmation: true,
          policyReason: 'Envio automático de mensagens/e-mails bloqueado por segurança nesta etapa.',
        },
      };

    case 'android_notifications':
      return {
        read: {
          operation: 'read',
          enabled: false,
          lockedByPolicy: false,
          requiresConfirmation: false,
          policyReason: 'Preparado para leitura autorizada de notificações Android (NotificationListener).',
        },
        create: {
          operation: 'create',
          enabled: true,
          lockedByPolicy: false,
          requiresConfirmation: false,
          policyReason: 'Permite preparar lembretes/alertas locais em canal separado do JarvisForegroundService.',
        },
        edit: {
          operation: 'edit',
          enabled: false,
          lockedByPolicy: false,
          requiresConfirmation: true,
          policyReason: 'Atualização de lembretes agendados.',
        },
        send: {
          operation: 'send',
          enabled: false,
          lockedByPolicy: true,
          requiresConfirmation: true,
          policyReason: 'Respostas automáticas por notificação permanecem desativadas nesta etapa.',
        },
      };
  }
}

export class PermissionsManager {
  private readonly configs = new Map<IntegrationId, IntegrationConfigRecord>();

  constructor() {
    const now = new Date().toISOString();
    this.configs.set('google_calendar', {
      integrationId: 'google_calendar',
      displayName: 'Google Agenda',
      provider: 'Google Workspace (OAuth 2.0)',
      gcpProjectId: TARGET_CALENDAR_GCP_PROJECT_ID,
      enabled: true,
      status: 'active_readonly',
      preparedOnly: false,
      notes: 'Fase 1 ativa exclusivamente para leitura com OAuth Preflight em pivotal-myth-399017.',
      scopes: [CALENDAR_READONLY_SCOPE],
      permissions: createDefaultPermissions('google_calendar'),
      updatedAt: now,
    });

    this.configs.set('gmail', {
      integrationId: 'gmail',
      displayName: 'Gmail',
      provider: 'Google Workspace (Preparado)',
      gcpProjectId: TARGET_CALENDAR_GCP_PROJECT_ID,
      enabled: false,
      status: 'prepared_not_configured',
      preparedOnly: true,
      notes: 'Conector estrutural preparado. OAuth e escopos Gmail ainda não ativados.',
      scopes: [],
      permissions: createDefaultPermissions('gmail'),
      updatedAt: now,
    });

    this.configs.set('outlook', {
      integrationId: 'outlook',
      displayName: 'Microsoft Outlook',
      provider: 'Microsoft Graph (Preparado)',
      enabled: false,
      status: 'prepared_not_configured',
      preparedOnly: true,
      notes: 'Conector estrutural preparado. Registro Azure/Graph ainda não ativado.',
      scopes: [],
      permissions: createDefaultPermissions('outlook'),
      updatedAt: now,
    });

    this.configs.set('android_notifications', {
      integrationId: 'android_notifications',
      displayName: 'Central de Notificações Android',
      provider: 'Android NotificationManager / Lembretes',
      enabled: true,
      status: 'prepared_not_configured',
      preparedOnly: true,
      notes: 'Arquitetura de canais separados para lembretes/alertas preservando o canal do JarvisForegroundService.',
      scopes: ['android.permission.POST_NOTIFICATIONS'],
      permissions: createDefaultPermissions('android_notifications'),
      updatedAt: now,
    });
  }

  isValidIntegrationId(id: string): id is IntegrationId {
    return VALID_INTEGRATIONS.includes(id as IntegrationId);
  }

  isValidOperation(op: string): op is IntegrationOperation {
    return VALID_OPERATIONS.includes(op as IntegrationOperation);
  }

  listConfigs(): IntegrationConfigRecord[] {
    return Array.from(this.configs.values()).map((c) => ({
      ...c,
      scopes: [...c.scopes],
      permissions: {
        read: { ...c.permissions.read },
        create: { ...c.permissions.create },
        edit: { ...c.permissions.edit },
        send: { ...c.permissions.send },
      },
    }));
  }

  getConfig(id: IntegrationId): IntegrationConfigRecord | undefined {
    const item = this.configs.get(id);
    if (!item) return undefined;
    return {
      ...item,
      scopes: [...item.scopes],
      permissions: {
        read: { ...item.permissions.read },
        create: { ...item.permissions.create },
        edit: { ...item.permissions.edit },
        send: { ...item.permissions.send },
      },
    };
  }

  updateIntegrationSettings(
    integrationId: IntegrationId,
    patch: {
      enabled?: boolean;
      operations?: Partial<Record<IntegrationOperation, boolean>>;
    }
  ): {
    ok: boolean;
    config?: IntegrationConfigRecord;
    rejectedChanges: string[];
  } {
    const existing = this.configs.get(integrationId);
    if (!existing) {
      return { ok: false, rejectedChanges: ['Integração não registrada.'] };
    }

    const rejectedChanges: string[] = [];

    if (typeof patch.enabled === 'boolean') {
      if (existing.preparedOnly && integrationId !== 'android_notifications' && patch.enabled) {
        rejectedChanges.push(
          `${existing.displayName} está preparado apenas estruturalmente e não pode ser ativado antes da configuração OAuth.`
        );
      } else {
        existing.enabled = patch.enabled;
        if (!existing.preparedOnly) {
          existing.status = patch.enabled ? 'active_readonly' : 'disabled';
        }
      }
    }

    if (patch.operations && typeof patch.operations === 'object') {
      for (const op of VALID_OPERATIONS) {
        const requestedValue = patch.operations[op];
        if (typeof requestedValue !== 'boolean') continue;

        const policy = existing.permissions[op];
        if (policy.lockedByPolicy && requestedValue) {
          rejectedChanges.push(
            `Operação "${op}" bloqueada por política em ${existing.displayName}: ${policy.policyReason}`
          );
          continue;
        }
        policy.enabled = requestedValue;
      }
    }

    existing.updatedAt = new Date().toISOString();
    return {
      ok: true,
      config: this.getConfig(integrationId),
      rejectedChanges,
    };
  }

  checkOperationAllowed(
    integrationId: IntegrationId,
    operation: IntegrationOperation
  ): {
    allowed: boolean;
    requiresConfirmation: boolean;
    reason?: string;
  } {
    const cfg = this.configs.get(integrationId);
    if (!cfg) {
      return {
        allowed: false,
        requiresConfirmation: true,
        reason: 'Integração desconhecida.',
      };
    }

    const perm = cfg.permissions[operation];
    if (perm.lockedByPolicy) {
      return {
        allowed: false,
        requiresConfirmation: true,
        reason: perm.policyReason || `Operação "${operation}" bloqueada por política de segurança.`,
      };
    }

    if (!cfg.enabled && integrationId !== 'android_notifications') {
      return {
        allowed: false,
        requiresConfirmation: perm.requiresConfirmation,
        reason: `${cfg.displayName} não está ativado.`,
      };
    }

    if (!perm.enabled) {
      return {
        allowed: false,
        requiresConfirmation: perm.requiresConfirmation,
        reason: `Permissão "${operation}" desabilitada para ${cfg.displayName}.`,
      };
    }

    return {
      allowed: true,
      requiresConfirmation: perm.requiresConfirmation,
    };
  }
}
