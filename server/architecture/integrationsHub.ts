import {
  CALENDAR_READONLY_SCOPE,
  CalendarServiceError,
  TARGET_CALENDAR_GCP_PROJECT_ID,
  fetchPrimaryCalendarEvents,
  getPublicCalendarOAuthConfig,
} from '../calendarService';
import { ConfirmationsCenter } from './confirmationsCenter';
import { NotificationsCenter } from './notificationsCenter';
import { PermissionsManager } from './permissionsManager';
import { TaskManager } from './taskManager';
import {
  ConnectorActionDraft,
  ConnectorExecutionContext,
  ConnectorHealthReport,
  ConnectorReadResult,
  IntegrationConnector,
  IntegrationId,
  IntegrationLifecycleStatus,
  IntegrationOperation,
} from './types';

export class GoogleCalendarConnector implements IntegrationConnector {
  readonly id: IntegrationId = 'google_calendar';
  readonly displayName = 'Google Agenda';
  readonly provider = 'Google Workspace (OAuth 2.0)';
  readonly gcpProjectId = TARGET_CALENDAR_GCP_PROJECT_ID;
  readonly preparedOnly = false;
  readonly scopes = [CALENDAR_READONLY_SCOPE];
  readonly supportedOperations: IntegrationOperation[] = ['read', 'create', 'edit'];

  getStatus(): IntegrationLifecycleStatus {
    return 'active_readonly';
  }

  getHealth(): ConnectorHealthReport {
    const cfg = getPublicCalendarOAuthConfig();
    return {
      integrationId: this.id,
      status: this.getStatus(),
      configured: cfg.offlineAccessConfigured,
      preparedOnly: false,
      gcpProjectId: cfg.projectId,
      diagnosticMessage: cfg.diagnosticMessage,
      missingRequirements: cfg.missingRequirements,
    };
  }

  async executeRead(
    action: string,
    params: Record<string, unknown>,
    ctx?: ConnectorExecutionContext
  ): Promise<ConnectorReadResult> {
    if (action !== 'list_events' && action !== 'events') {
      return {
        ok: false,
        integrationId: this.id,
        preparedOnly: false,
        code: 'UNSUPPORTED_ACTION',
        error: `Ação de leitura não suportada no conector Google Agenda: ${action}`,
      };
    }

    try {
      const data = await fetchPrimaryCalendarEvents(ctx?.calendarAuth || {}, {
        dateQuery: typeof params.dateQuery === 'string' ? params.dateQuery : 'hoje',
        startDateIso: typeof params.startDateIso === 'string' ? params.startDateIso : undefined,
        endDateIso: typeof params.endDateIso === 'string' ? params.endDateIso : undefined,
        maxResults: typeof params.maxResults === 'number' ? params.maxResults : 15,
      });
      return {
        ok: true,
        integrationId: this.id,
        preparedOnly: false,
        data,
      };
    } catch (err: any) {
      if (err instanceof CalendarServiceError) {
        return {
          ok: false,
          integrationId: this.id,
          preparedOnly: false,
          code: err.code,
          error: err.message,
        };
      }
      return {
        ok: false,
        integrationId: this.id,
        preparedOnly: false,
        code: 'API_UNAVAILABLE',
        error: 'Erro ao consultar Google Agenda.',
      };
    }
  }

  prepareAction(
    operation: Exclude<IntegrationOperation, 'read'>,
    actionType: string,
    payload: Record<string, unknown>
  ): ConnectorActionDraft {
    return {
      integrationId: this.id,
      operation,
      actionType,
      title: 'Operação de escrita na agenda bloqueada (Fase 1)',
      description: 'O Google Agenda está bloqueado em modo somente leitura até a conclusão dos testes reais no Android.',
      payloadPreview: payload,
      requiresExplicitConfirmation: true,
      blockedByPolicy: true,
      blockReason: 'Fase 1: somente calendar.events.readonly permitido.',
    };
  }
}

export class GmailPreparedConnector implements IntegrationConnector {
  readonly id: IntegrationId = 'gmail';
  readonly displayName = 'Gmail';
  readonly provider = 'Google Workspace (Preparado)';
  readonly gcpProjectId = TARGET_CALENDAR_GCP_PROJECT_ID;
  readonly preparedOnly = true;
  readonly scopes: string[] = [];
  readonly supportedOperations: IntegrationOperation[] = ['read', 'create', 'edit', 'send'];

  getStatus(): IntegrationLifecycleStatus {
    return 'prepared_not_configured';
  }

  getHealth(): ConnectorHealthReport {
    return {
      integrationId: this.id,
      status: this.getStatus(),
      configured: false,
      preparedOnly: true,
      gcpProjectId: this.gcpProjectId,
      diagnosticMessage: 'Conector Gmail preparado estruturalmente (ainda não ativado nem configurado com escopos OAuth).',
      missingRequirements: ['Ativação futura da Gmail API em pivotal-myth-399017', 'Consentimento OAuth explícito para Gmail'],
    };
  }

  async executeRead(): Promise<ConnectorReadResult> {
    return {
      ok: false,
      integrationId: this.id,
      preparedOnly: true,
      code: 'INTEGRATION_NOT_CONFIGURED',
      error: 'Gmail está preparado apenas na arquitetura modular e ainda não foi ativado.',
    };
  }

  prepareAction(
    operation: Exclude<IntegrationOperation, 'read'>,
    actionType: string,
    payload: Record<string, unknown>
  ): ConnectorActionDraft {
    const isSend = operation === 'send';
    return {
      integrationId: this.id,
      operation,
      actionType,
      title: isSend ? 'Envio de e-mail Gmail (Requer Confirmação)' : 'Rascunho Gmail (Preparado)',
      description: isSend
        ? 'Envio automático bloqueado nesta etapa. Conector Gmail ainda não ativado.'
        : 'Estrutura preparada para criação/edição de rascunho após ativação futura.',
      payloadPreview: payload,
      requiresExplicitConfirmation: true,
      blockedByPolicy: true,
      blockReason: isSend
        ? 'Envio automático de e-mails desabilitado e conector Gmail ainda não configurado.'
        : 'Conector Gmail preparado estruturalmente (não ativado).',
    };
  }
}

export class OutlookPreparedConnector implements IntegrationConnector {
  readonly id: IntegrationId = 'outlook';
  readonly displayName = 'Microsoft Outlook';
  readonly provider = 'Microsoft Graph (Preparado)';
  readonly preparedOnly = true;
  readonly scopes: string[] = [];
  readonly supportedOperations: IntegrationOperation[] = ['read', 'create', 'edit', 'send'];

  getStatus(): IntegrationLifecycleStatus {
    return 'prepared_not_configured';
  }

  getHealth(): ConnectorHealthReport {
    return {
      integrationId: this.id,
      status: this.getStatus(),
      configured: false,
      preparedOnly: true,
      diagnosticMessage: 'Conector Outlook preparado estruturalmente para Microsoft Graph OAuth futuro.',
      missingRequirements: ['Registro OAuth futuro no Microsoft Entra / Azure'],
    };
  }

  async executeRead(): Promise<ConnectorReadResult> {
    return {
      ok: false,
      integrationId: this.id,
      preparedOnly: true,
      code: 'INTEGRATION_NOT_CONFIGURED',
      error: 'Outlook está preparado apenas na arquitetura modular e ainda não foi ativado.',
    };
  }

  prepareAction(
    operation: Exclude<IntegrationOperation, 'read'>,
    actionType: string,
    payload: Record<string, unknown>
  ): ConnectorActionDraft {
    const isSend = operation === 'send';
    return {
      integrationId: this.id,
      operation,
      actionType,
      title: isSend ? 'Envio Outlook (Requer Confirmação)' : 'Rascunho Outlook (Preparado)',
      description: 'Conector Outlook preparado estruturalmente (não ativado nesta etapa).',
      payloadPreview: payload,
      requiresExplicitConfirmation: true,
      blockedByPolicy: true,
      blockReason: isSend
        ? 'Envio automático bloqueado e conector Outlook ainda não configurado.'
        : 'Conector Outlook preparado estruturalmente (não ativado).',
    };
  }
}

export class AndroidNotificationsConnector implements IntegrationConnector {
  readonly id: IntegrationId = 'android_notifications';
  readonly displayName = 'Central de Notificações Android';
  readonly provider = 'Android NotificationManager';
  readonly preparedOnly = true;
  readonly scopes = ['android.permission.POST_NOTIFICATIONS'];
  readonly supportedOperations: IntegrationOperation[] = ['read', 'create', 'edit'];

  constructor(private readonly notificationsCenter: NotificationsCenter) {}

  getStatus(): IntegrationLifecycleStatus {
    return 'prepared_not_configured';
  }

  getHealth(): ConnectorHealthReport {
    return {
      integrationId: this.id,
      status: this.getStatus(),
      configured: true,
      preparedOnly: true,
      diagnosticMessage: 'Estrutura de lembretes e alertas preparada em canais separados do JarvisForegroundService.',
      missingRequirements: [],
    };
  }

  async executeRead(): Promise<ConnectorReadResult> {
    return {
      ok: true,
      integrationId: this.id,
      preparedOnly: true,
      data: {
        reminders: this.notificationsCenter.listNotifications(),
      },
    };
  }

  prepareAction(
    operation: Exclude<IntegrationOperation, 'read'>,
    actionType: string,
    payload: Record<string, unknown>
  ): ConnectorActionDraft {
    return {
      integrationId: this.id,
      operation,
      actionType,
      title: 'Agendar Lembrete / Alerta Local',
      description: 'Prepara lembrete ou alerta para notificação nativa sem interferir no canal do ForegroundService.',
      payloadPreview: payload,
      requiresExplicitConfirmation: true,
      blockedByPolicy: operation === 'send',
      blockReason: operation === 'send' ? 'Envio externo por notificação bloqueado.' : undefined,
    };
  }
}

export class JarvisArchitectureHub {
  readonly permissionsManager = new PermissionsManager();
  readonly confirmationsCenter = new ConfirmationsCenter();
  readonly taskManager = new TaskManager();
  readonly notificationsCenter = new NotificationsCenter();

  private readonly connectors = new Map<IntegrationId, IntegrationConnector>();

  constructor() {
    const calendar = new GoogleCalendarConnector();
    const gmail = new GmailPreparedConnector();
    const outlook = new OutlookPreparedConnector();
    const notifications = new AndroidNotificationsConnector(this.notificationsCenter);

    this.connectors.set(calendar.id, calendar);
    this.connectors.set(gmail.id, gmail);
    this.connectors.set(outlook.id, outlook);
    this.connectors.set(notifications.id, notifications);
  }

  getConnector(id: IntegrationId): IntegrationConnector | undefined {
    return this.connectors.get(id);
  }

  listConnectorHealth(): ConnectorHealthReport[] {
    return Array.from(this.connectors.values()).map((c) => c.getHealth() as ConnectorHealthReport);
  }

  getOverviewSnapshot() {
    const configs = this.permissionsManager.listConfigs();
    const health = this.listConnectorHealth();
    return {
      gcpProjectId: TARGET_CALENDAR_GCP_PROJECT_ID,
      integrations: configs.map((cfg) => ({
        ...cfg,
        health: health.find((h) => h.integrationId === cfg.integrationId),
      })),
      confirmations: this.confirmationsCenter.listConfirmations(),
      tasks: this.taskManager.listTasks(),
      notifications: this.notificationsCenter.listNotifications(),
      safeguards: {
        calendarReadOnlyLocked: true,
        autoSendBlocked: true,
        whatsappExcluded: true,
        foregroundServicePreserved: true,
      },
    };
  }

  async submitModularRequest(input: {
    title: string;
    integrationId: IntegrationId;
    operation: IntegrationOperation;
    actionType?: string;
    payload?: Record<string, unknown>;
  }) {
    const task = this.taskManager.createTask({
      title: input.title,
      integrationId: input.integrationId,
      operation: input.operation,
    });

    const connector = this.getConnector(input.integrationId);
    if (!connector) {
      return this.taskManager.advanceStage(task.id, 'failed', 'Conector não encontrado.', {
        errorDetail: 'Integração não registrada na Central de Integrações.',
      });
    }

    const permCheck = this.permissionsManager.checkOperationAllowed(input.integrationId, input.operation);
    this.taskManager.advanceStage(
      task.id,
      'checking_permissions',
      `Verificando permissão "${input.operation}" em ${connector.displayName}.`
    );

    if (input.operation === 'read') {
      if (!permCheck.allowed) {
        return this.taskManager.advanceStage(
          task.id,
          'failed',
          permCheck.reason || 'Leitura não permitida pela configuração atual.',
          { errorDetail: permCheck.reason }
        );
      }

      const health = await connector.getHealth();
      if (health.preparedOnly && input.integrationId !== 'android_notifications') {
        return this.taskManager.advanceStage(
          task.id,
          'failed',
          `${connector.displayName} está preparado estruturalmente, mas ainda não foi ativado.`,
          { errorDetail: health.diagnosticMessage }
        );
      }

      return this.taskManager.advanceStage(
        task.id,
        'ready',
        `Leitura autorizada em ${connector.displayName}. Pronta para execução pelo módulo conector.`,
        { resultSummary: health.diagnosticMessage }
      );
    }

    const draft = connector.prepareAction(
      input.operation,
      input.actionType || input.operation,
      input.payload || {}
    );

    const isBlocked = !permCheck.allowed || draft.blockedByPolicy;
    const confirmation = this.confirmationsCenter.createConfirmation({
      taskId: task.id,
      integrationId: input.integrationId,
      operation: input.operation,
      actionType: draft.actionType,
      title: draft.title,
      description: draft.description,
      payloadSummary: JSON.stringify(draft.payloadPreview),
      blocked: isBlocked,
      decisionNote: isBlocked ? (permCheck.reason || draft.blockReason) : undefined,
    });

    if (isBlocked) {
      return this.taskManager.advanceStage(
        task.id,
        'failed',
        permCheck.reason || draft.blockReason || 'Ação bloqueada por política de segurança.',
        {
          confirmationId: confirmation.id,
          errorDetail: permCheck.reason || draft.blockReason,
        }
      );
    }

    return this.taskManager.advanceStage(
      task.id,
      'awaiting_confirmation',
      'Aguardando confirmação explícita do usuário na Central de Confirmações.',
      { confirmationId: confirmation.id }
    );
  }
}

export const jarvisArchitectureHub = new JarvisArchitectureHub();
