export interface CircuitBreakerMetrics {
  circuitKey: string;
  state: 'CLOSED' | 'OPEN' | 'HALF_OPEN' | string;
  failureRatePercentage: number;
  totalCalls: number;
  successfulCalls: number;
  failedCalls: number;
  tripCount: number;
  lastStateChange?: string;
  lastFailureTime?: string;
}

export interface ActivityLogItem {
  id: string;
  eventId: string;
  correlationId?: string;
  provider: string;
  category: string;
  action: string;
  outcome: 'SUCCESS' | 'FAILURE' | 'TIMEOUT' | string;
  httpStatus?: number;
  durationMs?: number;
  timestamp: string;
  detailsPreview?: string;
}

export interface GovernanceSummary {
  complianceScorePercentage: number;
  totalAuditLogs: number;
  activeLegalHoldsCount: number;
  integrityVerified: boolean;
  lastIntegrityVerification?: string;
  violationsCount: number;
  activePoliciesCount: number;
}

export interface GovernanceAuditLog {
  id: number;
  actor: string;
  action: string;
  targetResource: string;
  legalHold: boolean;
  timestamp: string;
  hash: string;
  details?: string;
}

export interface IntegrationEnvironment {
  id: number;
  name: string;
  key: string;
  isProduction: boolean;
  status: string;
  lastDeployedAt?: string;
  versionCount: number;
}

export interface AlertIncident {
  id: number;
  title: string;
  severity: 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW' | string;
  status: 'ACTIVE' | 'ACKNOWLEDGED' | 'RESOLVED' | string;
  component: string;
  triggeredAt: string;
  resolvedAt?: string;
  errorMessage?: string;
}

export interface AlertSummaryMetrics {
  totalIncidents: number;
  criticalCount: number;
  unacknowledgedCount: number;
  mttrMinutes: number;
}

export interface AlertRule {
  id: number;
  name: string;
  metric: string;
  threshold: number;
  operator: string;
  severity: string;
  enabled: boolean;
}

export interface AnalyticsOverview {
  totalInvocations: number;
  successRate: number;
  avgLatencyMs: number;
  totalDataTransferredMb: number;
  topProviders: Array<{ name: string; count: number; percentage: number }>;
}

export interface ReadinessOverview {
  overallScore: number;
  readinessStatus: 'READY' | 'ATTENTION_REQUIRED' | 'BLOCKED' | string;
  criticalFindingsCount: number;
  warningFindingsCount: number;
  evaluatedAt: string;
}

export interface IntegrationFinding {
  id: number;
  category: string;
  severity: 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW' | string;
  title: string;
  description: string;
  recommendation: string;
}

export interface RoleCapabilityMatrixItem {
  role: string;
  capability: string;
  permitted: boolean;
  scope: string;
}

export interface ApiDocumentation {
  key: string;
  title: string;
  subtitle?: string;
  calloutTitle?: string;
  calloutMessage?: string;
  baseUrl: string;
  authType: string;
  responseFormat: string;
  curlExample: string;
  jsonExample: string;
  quickStartSteps?: Array<{
    stepNumber: number;
    title: string;
    description: string;
  }>;
}

export interface PlatformApiKeyItem {
  id: number | string;
  name: string;
  keyPrefix?: string;
  scopes?: string[];
  status?: string;
  expiresAt?: string;
  lastUsedAt?: string;
  createdAt?: string;
  rawKey?: string;
}
