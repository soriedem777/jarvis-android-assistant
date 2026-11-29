export type ModularIntegrationId =
  | 'google_calendar'
  | 'gmail'
  | 'outlook'
  | 'android_notifications';

export type ModularOperation = 'read' | 'create' | 'edit' | 'send';

export type IntegrationLifecycleStatus =
  | 'active_readonly'
  | 'prepared_not_configured'
  | 'disabled';

export interface OperationPermissionItem {
  operation: ModularOperation;
  enabled: boolean;
  lockedByPolicy: boolean;
  requiresConfirmation: boolean;
  policyReason?: string;
}

export interface ConnectorHealthSummary {
  integrationId: ModularIntegrationId;
  status: IntegrationLifecycleStatus;
  configured: boolean;
  preparedOnly: boolean;
  gcpProjectId?: string;
  diagnosticMessage: string;
  missingRequirements: string[];
}

export interface ModularIntegrationEntry {
  integrationId: ModularIntegrationId;
  displayName: string;
  provider: string;
  gcpProjectId?: string;
  enabled: boolean;
  status: IntegrationLifecycleStatus;
  preparedOnly: boolean;
  notes: string;
  scopes: string[];
  permissions: Record<ModularOperation, OperationPermissionItem>;
  updatedAt: string;
  health?: ConnectorHealthSummary;
}

export interface ModularConfirmationItem {
  id: string;
  taskId?: string;
  integrationId: ModularIntegrationId;
  operation: ModularOperation;
  actionType: string;
  title: string;
  description: string;
  payloadSummary: string;
  requiresExplicitConfirmation: true;
  status: 'pending' | 'approved' | 'edited_and_approved' | 'rejected' | 'blocked';
  decisionNote?: string;
  createdAt: string;
  decidedAt?: string;
}

export interface ModularTaskStep {
  stage: string;
  message: string;
  timestamp: string;
}

export interface ModularTaskItem {
  id: string;
  title: string;
  integrationId: ModularIntegrationId;
  operation: ModularOperation;
  stage:
    | 'queued'
    | 'checking_permissions'
    | 'awaiting_confirmation'
    | 'ready'
    | 'completed'
    | 'failed'
    | 'cancelled';
  nonBlockingForLive: true;
  confirmationId?: string;
  steps: ModularTaskStep[];
  resultSummary?: string;
  errorDetail?: string;
  createdAt: string;
  updatedAt: string;
}

export interface ScheduledNotificationItem {
  id: string;
  channel: 'reminders' | 'alerts' | 'assistant';
  title: string;
  message: string;
  scheduledForIso: string;
  sourceIntegration: ModularIntegrationId | 'system';
  status: 'scheduled' | 'acknowledged' | 'cancelled';
  foregroundServiceChannelProtected: true;
  createdAt: string;
}

export interface ArchitectureOverviewSnapshot {
  gcpProjectId: string;
  integrations: ModularIntegrationEntry[];
  confirmations: ModularConfirmationItem[];
  tasks: ModularTaskItem[];
  notifications: ScheduledNotificationItem[];
  safeguards: {
    calendarReadOnlyLocked: boolean;
    autoSendBlocked: boolean;
    whatsappExcluded: boolean;
    foregroundServicePreserved: boolean;
  };
}
