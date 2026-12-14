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

export * from './system-admin-integrations-ops.types';
