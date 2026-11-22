/**
 * System Admin Integrations Type Definitions
 * Enterprise-grade contracts mirroring backend modules and controllers
 */

export interface IntegrationCardData {
  id?: number;
  integrationKey: string;
  name: string;
  subtitle?: string;
  description?: string;
  status: string;
  statusColor?: string;
  clientId?: string;
  clientSecret?: string;
  redirectUri?: string;
  host?: string;
  port?: number;
  database?: string;
  username?: string;
  password?: string;
  connectionUrl?: string;
  connectionSpeed?: string;
  smtpHost?: string;
  smtpPort?: number;
  smtpUsername?: string;
  smtpPassword?: string;
  encryption?: string;
  baseUrl?: string;
  apiKey?: string;
  rateLimit?: string;
  lastVerified?: string;
  lastVerifiedMessage?: string;
}

export interface WebhookConfigData {
  id: number;
  name: string;
  url: string;
  events: string;
  secretToken?: string;
  active: boolean;
  lastTriggered?: string;
  lastStatus?: string;
}

export interface IntegrationLogData {
  id: number;
  integrationKey: string;
  eventTitle: string;
  detail: string;
  status: string;
  dotColor?: string;
  timestampStr?: string;
  createdAt?: string;
}

export interface SystemHealthData {
  overallStatus: string;
  statusColor?: string;
  uptimePercentage?: string;
  avgLatency?: string;
  activeWebhooksCount: number;
  totalIntegrationsCount: number;
  operationalIntegrationsCount: number;
  lastChecked?: string;
  components?: Array<{
    name: string;
    status: string;
    latencyMs?: number;
    details?: string;
  }>;
}

export interface ApiIntegrationsOverviewData {
  googleOAuth?: IntegrationCardData;
  database?: IntegrationCardData;
  smtp?: IntegrationCardData;
  restApi?: IntegrationCardData;
  recentLogs?: IntegrationLogData[];
  webhooks?: WebhookConfigData[];
  allSystemsOperational?: boolean;
}

export interface IntegrationTestResult {
  integrationKey: string;
  success: boolean;
  message: string;
  responseTimeMs?: number;
  testedAt?: string;
}

export interface CatalogProvider {
  id?: number;
  providerId?: string;
  providerKey: string;
  name: string;
  category: string;
  description: string;
  status: 'ACTIVE' | 'DRAFT' | 'DEPRECATED' | 'RETIRED' | string;
  authType?: string;
  documentationUrl?: string;
  websiteUrl?: string;
  logoUrl?: string;
  capabilities?: string[];
  installedCount?: number;
}

export interface InboundWebhookEvent {
  id: number;
  provider: string;
  instanceId?: number;
  eventId?: string;
  eventType?: string;
  status: 'ACCEPTED' | 'PROCESSED' | 'FAILED' | 'REPLAYED' | string;
  signatureVerified: boolean;
  receivedAt: string;
  processedAt?: string;
  deliveryDurationMs?: number;
  rawPayloadPreview?: string;
  errorMessage?: string;
}

export interface InboundWebhookStats {
  totalReceived: number;
  processedSuccessfully: number;
  failedEvents: number;
  signatureFailures: number;
  avgLatencyMs: number;
}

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
