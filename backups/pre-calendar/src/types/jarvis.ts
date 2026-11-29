export type EngineMode = 'local' | 'cloud' | 'hybrid';

export interface AndroidPermission {
  id: string;
  name: string;
  androidName: string;
  category: 'accessibility' | 'overlay' | 'core' | 'background' | 'data';
  description: string;
  granted: boolean;
  requiredFor: string;
  isSpecialAccess: boolean;
}

export interface MemoryItem {
  id: string;
  category: 'preference' | 'routine' | 'task' | 'reminder';
  title: string;
  content: string;
  createdAt: string;
  lastUpdated: string;
  confidence: number;
  sourceApp?: string;
}

export interface AuthorizationCard {
  id: string;
  title: string;
  description: string;
  reason: string;
  targetApp: string;
  usedData: string;
  proposedAction: string;
  isSensitive: boolean;
  isFinancial: boolean;
  status: 'pending' | 'authorized' | 'rejected' | 'edited';
  timestamp: string;
}

export interface ActionLog {
  id: string;
  action: string;
  app: string;
  timestamp: string;
  status: 'executed' | 'declined' | 'auto_blocked';
  details: string;
}

export interface DeviceTelemetry {
  jarvisActive: boolean;
  engineMode: EngineMode;
  batteryUsageHourly: number;
  ramAllocatedMb: number;
  backgroundUptimeMinutes: number;
  lastHeartbeat: string;
  localInferenceSpeedMs: number;
}

export interface ScreenContextData {
  appName: string;
  packageName: string;
  visibleText: string;
  hasSensitiveFields: boolean;
  suggestedAction?: {
    title: string;
    description: string;
    proposedDraft: string;
  };
}
