export interface IntegrationProvider {
  id?: number;
  providerId: string;
  providerKey?: string;
  name: string;
  description?: string;
  category?: string;
  authType?: string;
  providerType?: string;
  supportedScopes?: string[];
  supportedCapabilities?: string[];
  docsUrl?: string;
  status?: string;
  adapterImplemented?: boolean;
  connectionSupported?: boolean;
}

export interface IntegrationCategoryCount {
  category: string;
  displayName?: string;
  count: number;
}

export interface IntegrationInstance {
  id: number;
  instanceKey?: string;
  providerId: string;
  providerName?: string;
  providerCategory?: string;
  name: string;
  scope?: string;
  companyId?: number;
  status: string;
  enabled: boolean;
  configMetadata?: string;
  statusMessage?: string;
  lastHealthCheckedAt?: string;
  lastValidatedAt?: string;
  lastValidationStatus?: string;
  lastErrorSummary?: string;
  healthStatus?: string;
  createdAt?: string;
}

export interface ConfigFieldSchema {
  key: string;
  label: string;
  fieldType: 'TEXT' | 'URL' | 'BOOLEAN' | 'SELECT' | 'SECRET' | 'INTEGER' | string;
  required: boolean;
  defaultValue?: string;
  options?: string[];
  placeholder?: string;
  helpText?: string;
}

export interface WizardRequirements {
  providerId: string;
  providerName?: string;
  authType?: string;
  supportedScopes?: string[];
  requiredPermissions?: string[];
  configFields?: ConfigFieldSchema[];
  callbackUrl?: string;
  instructions?: string;
}

export interface SynchronizationRun {
  id: number;
  status?: string;
  syncType?: string;
  recordsProcessed?: number;
  recordsFailed?: number;
  startedAt?: string;
  completedAt?: string;
  errorMessage?: string;
}

export interface IntegrationActivityLog {
  id?: number | string;
  eventId?: string;
  action?: string;
  category?: string;
  outcome?: string;
  description?: string;
  actorName?: string;
  timestamp?: string;
  createdAt?: string;
}

export interface ApiKeyMetadata {
  id: number;
  keyIdentifier?: string;
  name: string;
  description?: string;
  keyPrefix?: string;
  scopes?: string[];
  status: string;
  environment?: string;
  rateLimitPerMinute?: number;
  lastUsedAt?: string;
  expiresAt?: string;
  createdAt?: string;
}

export interface CreateApiKeyPayload {
  name: string;
  description?: string;
  scopes: string[];
  environment?: string;
  rateLimitPerMinute?: number;
}

export interface CreateApiKeyResult {
  metadata: ApiKeyMetadata;
  rawApiKey: string;
  warning?: string;
}

export interface IntegrationHealthAlert {
  alertId: string;
  severity?: string;
  title?: string;
  message?: string;
  acknowledged?: boolean;
  createdAt?: string;
}

export interface IntegrationHealthSummary {
  overallHealth: string;
  healthyCount: number;
  degradedCount: number;
  unhealthyCount: number;
  disabledCount: number;
  unknownCount: number;
  activeAlerts?: IntegrationHealthAlert[];
}

export interface ActivityFilterOptions {
  categories?: string[];
  outcomes?: string[];
}
