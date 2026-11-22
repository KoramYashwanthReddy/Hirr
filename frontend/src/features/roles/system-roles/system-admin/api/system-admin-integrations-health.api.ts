import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { CircuitBreakerMetrics } from '../types/system-admin-integrations.types';

export const systemAdminIntegrationsHealthApi = {
  async getCircuitBreakers(): Promise<CircuitBreakerMetrics[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/integrations/resilience/circuits', headers);
      if (res?.ok) {
        const json = await res.json();
        return Array.isArray(json.data) ? json.data : [];
      }
    } catch {
      // return fallback
    }
    return [];
  },

  async tripCircuitBreaker(key: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/integrations/resilience/circuits/${encodeURIComponent(key)}/trip`, {
      ...headers,
      method: 'POST',
    });
    return Boolean(res?.ok);
  },

  async resetCircuitBreaker(key: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/integrations/resilience/circuits/${encodeURIComponent(key)}/reset`, {
      ...headers,
      method: 'POST',
    });
    return Boolean(res?.ok);
  },

  async getHealthSummary(windowMinutes: number = 1440): Promise<Record<string, unknown>> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/integrations/health/summary?windowMinutes=${windowMinutes}`, headers);
      if (res?.ok) {
        const json = await res.json();
        return json.data || {};
      }
    } catch {
      // return empty
    }
    return {};
  },
};
