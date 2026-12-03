import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { ActivityLogItem, IntegrationLogData } from '../types/system-admin-integrations.types';

export const systemAdminIntegrationsLogsApi = {
  async getActivities(page: number = 0, size: number = 20, query?: string): Promise<ActivityLogItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const params = new URLSearchParams({ page: String(page), size: String(size) });
      if (query) params.set('query', query);
      const res = await adminFetch(`/api/v1/integrations/logs/activities?${params.toString()}`, headers);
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

  async getActivityDetail(activityId: string): Promise<Record<string, unknown> | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/integrations/logs/activities/${encodeURIComponent(activityId)}`, headers);
      if (res?.ok) {
        const json = await res.json();
        return json.data || null;
      }
    } catch {
      // fallback
    }
    return null;
  },

  async getLegacyLogs(): Promise<IntegrationLogData[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/integrations/logs', headers);
      if (res?.ok) {
        const json = await res.json();
        return Array.isArray(json.data) ? json.data : [];
      }
    } catch {
      // fallback
    }
    return [];
  },
};
