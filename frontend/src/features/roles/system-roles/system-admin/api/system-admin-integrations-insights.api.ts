import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  AnalyticsOverview,
  ReadinessOverview,
  IntegrationFinding,
  RoleCapabilityMatrixItem,
  ApiDocumentation,
} from '../types/system-admin-integrations.types';

export const systemAdminIntegrationsInsightsApi = {
  async getAnalyticsOverview(interval: string = 'DAILY'): Promise<AnalyticsOverview> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/integrations/analytics/overview?interval=${interval}`, headers);
    if (!res?.ok) throw new Error(`Analytics overview failed (HTTP ${res?.status ?? 'network'})`);
    const json = await res.json();
    const d = json.data || {};
    return {
      totalInvocations: Number(d.totalInvocations ?? 0),
      successRate: Number(d.successRate ?? 0),
      avgLatencyMs: Number(d.avgLatencyMs ?? 0),
      totalDataTransferredMb: Number(d.totalDataTransferredMb ?? 0),
      topProviders: Array.isArray(d.topProviders) ? d.topProviders : [],
    };
  },

  async getReadinessOverview(): Promise<ReadinessOverview> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/integrations/readiness/overview', headers);
    if (!res?.ok) throw new Error(`Readiness overview failed (HTTP ${res?.status ?? 'network'})`);
    const json = await res.json();
    const d = json.data || {};
    return {
      overallScore: Number(d.overallScore ?? 0),
      readinessStatus: d.readinessStatus ?? 'UNKNOWN',
      criticalFindingsCount: Number(d.criticalFindingsCount ?? 0),
      warningFindingsCount: Number(d.warningFindingsCount ?? 0),
      evaluatedAt: d.evaluatedAt ?? '',
    };
  },

  async getReadinessFindings(): Promise<IntegrationFinding[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/integrations/readiness/findings', headers);
      if (res?.ok) {
        const json = await res.json();
        return Array.isArray(json.data) ? json.data : [];
      }
    } catch {
      // fallback
    }
    return [];
  },

  async getCapabilityMatrix(): Promise<RoleCapabilityMatrixItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/integrations/readiness/matrix', headers);
      if (res?.ok) {
        const json = await res.json();
        return Array.isArray(json.data) ? json.data : [];
      }
    } catch {
      // fallback
    }
    return [];
  },

  async runReadinessAudit(): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/integrations/readiness/audit', {
      ...headers,
      method: 'POST',
    });
    return Boolean(res?.ok);
  },

  async getApiDocs(topicKey: string = 'overview'): Promise<ApiDocumentation | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const path = topicKey === 'overview' ? '/api/v1/system-roles/integrations/docs' : `/api/v1/system-roles/integrations/docs/${topicKey}`;
      const res = await adminFetch(path, headers);
      if (res?.ok) {
        const json = await res.json();
        return json.data || null;
      }
    } catch {
      // fallback
    }
    return null;
  },
};
