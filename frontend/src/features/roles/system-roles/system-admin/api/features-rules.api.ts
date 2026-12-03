import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  TargetingRuleItem,
  EnvironmentItem,
  EnvironmentStats,
  FeatureScheduleItem,
  FeatureDependencyItem,
} from '../types/system-admin-features.types';

export const featureRulesApi = {
  async getTargetingRules(featureId: number, environmentId: number): Promise<TargetingRuleItem[]> {
    if (!featureId || !environmentId) return [];
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(
        `/api/v1/system-roles/features/${featureId}/environments/${environmentId}/targeting-rules`,
        headers
      );
      if (res?.ok) {
        const body = await res.json();
        const data = body.data || body;
        if (data?.content) return data.content;
        if (Array.isArray(data)) return data;
      }
    } catch { /* fallback */ }
    return [];
  },

  async archiveTargetingRule(ruleId: number): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/system-roles/targeting-rules/${ruleId}/archive`, headers, {
        method: 'POST',
      });
      return res?.ok || false;
    } catch { return false; }
  },

  async getEnvironments(): Promise<EnvironmentItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/environments', headers);
      if (res?.ok) {
        const body = await res.json();
        const data = body.data || body;
        if (data?.content) return data.content;
        if (Array.isArray(data)) return data;
      }
    } catch { /* fallback */ }
    return [];
  },

  async getEnvironmentStats(): Promise<EnvironmentStats | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/environments/stats', headers);
      if (res?.ok) return (await res.json()).data || (await res.json());
    } catch { /* fallback */ }
    return null;
  },

  async getSchedules(params?: {
    page?: number;
    size?: number;
    status?: string;
  }): Promise<{ content: FeatureScheduleItem[]; totalElements: number }> {
    const headers = await ensureAdminAuthHeaders();
    const q = new URLSearchParams();
    if (params?.page !== undefined) q.set('page', String(params.page));
    if (params?.size !== undefined) q.set('size', String(params.size));
    if (params?.status && params.status !== 'ALL') q.set('status', params.status);

    try {
      const res = await adminFetch(`/api/v1/system-roles/feature-schedules?${q.toString()}`, headers);
      if (res?.ok) {
        const body = await res.json();
        const data = body.data || body;
        if (data?.content) return { content: data.content, totalElements: data.totalElements ?? data.content.length };
        if (Array.isArray(data)) return { content: data, totalElements: data.length };
      }
    } catch { /* fallback */ }
    return { content: [], totalElements: 0 };
  },

  async cancelSchedule(id: number, reason?: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/system-roles/feature-schedules/${id}/cancel`, headers, {
        method: 'POST',
        body: JSON.stringify({ reason }),
      });
      return res?.ok || false;
    } catch { return false; }
  },

  async getDependencies(): Promise<FeatureDependencyItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/feature-dependencies', headers);
      if (res?.ok) {
        const body = await res.json();
        const data = body.data || body;
        if (data?.content) return data.content;
        if (Array.isArray(data)) return data;
      }
    } catch { /* fallback */ }
    return [];
  },
};
