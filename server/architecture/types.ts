import { CalendarAuthContext } from '../calendarService';

export type IntegrationId = 'google_calendar' | 'gmail' | 'outlook' | 'android_notifications';

export type IntegrationOperation = 'read' | 'create' | 'edit' | 'send';

export type IntegrationLifecycleStatus =
  | 'active_readonly'
  | 'prepared_not_configured'
  | 'disabled';

export interface OperationPermissionPolicy {
  operation: IntegrationOperation;
  enabled: boolean;
  lockedByPolicy: boolean;
  requiresConfirmation: boolean;
  policyReason?: string;
}

export type OperationPermissionsMap = Record<IntegrationOperation, OperationPermissionPolicy>;

export interface IntegrationConfigRecord {
  integrationId: IntegrationId;
  displayName: string;
  provider: string;
  gcpProjectId?: string;
  enabled: boolean;
  status: IntegrationLifecycleStatus;
  preparedOnly: boolean;
  notes: string;
  scopes: string[];
  permissions: OperationPermissionsMap;
  updatedAt: string;
}

export interface ConnectorHealthReport {
  integrationId: IntegrationId;
  status: IntegrationLifecycleStatus;
  configured: boolean;
  preparedOnly: boolean;
  gcpProjectId?: string;
  diagnosticMessage: string;
  missingRequirements: string[];
}

export interface ConnectorExecutionContext {
  calendarAuth?: CalendarAuthContext;
  timeZone?: string;
}

export interface ConnectorReadResult<T = unknown> {
  ok: boolean;
  integrationId: IntegrationId;
  preparedOnly: boolean;
  code?: string;
  data?: T;
  error?: string;
}

export interface ConnectorActionDraft {
  integrationId: IntegrationId;
  operation: IntegrationOperation;
  actionType: string;
  title: string;
  description: string;
  payloadPreview: Record<string, unknown>;
  requiresExplicitConfirmation: true;
  blockedByPolicy: boolean;
  blockReason?: string;
}

export interface IntegrationConnector {
  readonly id: IntegrationId;
  readonly displayName: string;
  readonly provider: string;
  readonly gcpProjectId?: string;
  readonly preparedOnly: boolean;
  readonly scopes: string[];
  readonly supportedOperations: IntegrationOperation[];
  getStatus(): IntegrationLifecycleStatus;
  getHealth(ctx?: ConnectorExecutionContext): Promise<ConnectorHealthReport> | ConnectorHealthReport;
  executeRead(
    action: string,
    params: Record<string, unknown>,
    ctx?: ConnectorExecutionContext
  ): Promise<ConnectorReadResult>;
  prepareAction(
    operation: Exclude<IntegrationOperation, 'read'>,
    actionType: string,
    payload: Record<string, unknown>
  ): ConnectorActionDraft;
}

export type ConfirmationStatus =
  | 'pending'
  | 'approved'
  | 'edited_and_approved'
  | 'rejected'
  | 'blocked';

export interface ConfirmationRequestRecord {
  id: string;
  taskId?: string;
  integrationId: IntegrationId;
  operation: IntegrationOperation;
  actionType: string;
  title: string;
  description: string;
  payloadSummary: string;
  requiresExplicitConfirmation: true;
  status: ConfirmationStatus;
  decisionNote?: string;
  createdAt: string;
  decidedAt?: string;
}

export type TaskStage =
  | 'queued'
  | 'checking_permissions'
  | 'awaiting_confirmation'
  | 'ready'
  | 'completed'
  | 'failed'
  | 'cancelled';

export interface TaskStepRecord {
  stage: TaskStage;
  message: string;
  timestamp: string;
}

export interface JarvisTaskRecord {
  id: string;
  title: string;
  integrationId: IntegrationId;
  operation: IntegrationOperation;
  stage: TaskStage;
  nonBlockingForLive: true;
  confirmationId?: string;
  steps: TaskStepRecord[];
  resultSummary?: string;
  errorDetail?: string;
  createdAt: string;
  updatedAt: string;
}

export type NotificationChannelType = 'reminders' | 'alerts' | 'assistant';

export interface ScheduledNotificationRecord {
  id: string;
  channel: NotificationChannelType;
  title: string;
  message: string;
  scheduledForIso: string;
  sourceIntegration: IntegrationId | 'system';
  status: 'scheduled' | 'acknowledged' | 'cancelled';
  foregroundServiceChannelProtected: true;
  createdAt: string;
}
