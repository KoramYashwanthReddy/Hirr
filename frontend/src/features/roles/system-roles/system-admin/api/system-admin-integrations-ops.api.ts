import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  IntegrationEnvironment,
  AlertIncident,
  AlertSummaryMetrics,
  AlertRule,
} from '../types/system-admin-integrations.types';

export const systemAdminIntegrationsOpsApi = {
  async getEnvironments(): Promise<IntegrationEnvironment[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/integrations/environments', headers);
      if (res?.ok) {
        const json = await res.json();
        return Array.isArray(json.data) ? json.data : [];
      }
    } catch {
      // fallback
    }
    return [];
  },

  async getAlertMetrics(): Promise<AlertSummaryMetrics> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/integrations/alerts/metrics', headers);
      if (res?.ok) {
        const json = await res.json();
        const d = json.data || {};
        return {
          totalIncidents: Number(d.totalIncidents ?? 0),
          criticalCount: Number(d.criticalCount ?? 0),
          unacknowledgedCount: Number(d.unacknowledgedCount ?? 0),
          mttrMinutes: Number(d.mttrMinutes ?? 0),
        };
      }
    } catch {
      // fallback
    }
    return { totalIncidents: 0, criticalCount: 0, unacknowledgedCount: 0, mttrMinutes: 0 };
  },

  async getAlertIncidents(page: number = 0, size: number = 20): Promise<AlertIncident[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/integrations/alerts?page=${page}&size=${size}`, headers);
      if (res?.ok) {
        const json = await res.json();
        const content = json.data?.content || json.data || [];
        return Array.isArray(content) ? content : [];
      }
    } catch {
      // fallback
    }
    return [];
  },

  async acknowledgeAlert(id: number): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/integrations/alerts/${id}/acknowledge`, {
      ...headers,
      method: 'POST',
    });
    return Boolean(res?.ok);
  },

  async resolveAlert(id: number): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/integrations/alerts/${id}/resolve`, {
      ...headers,
      method: 'POST',
    });
    return Boolean(res?.ok);
  },

  async getAlertRules(): Promise<AlertRule[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/integrations/alerts/rules', headers);
      if (res?.ok) {
        const json = await res.json();
        return Array.isArray(json.data) ? json.data : [];
      }
    } catch {
      // fallback
    }
    return [];
  },

  async toggleAlertRule(ruleId: number): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/integrations/alerts/rules/${ruleId}/toggle`, {
      ...headers,
      method: 'PATCH',
    });
    return Boolean(res?.ok);
  },
};
