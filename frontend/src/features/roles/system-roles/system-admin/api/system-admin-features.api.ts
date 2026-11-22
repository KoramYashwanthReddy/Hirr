import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { FeatureFlagDefinition } from '../types/system-admin-billing.types';

export const systemAdminFeaturesApi = {
  async getFeatures(): Promise<FeatureFlagDefinition[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/super-admin/features', headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data || body;
        if (Array.isArray(list)) return list;
      }
    } catch {
      // empty
    }
    return [];
  },

  async toggleFeature(id: number, enabled: boolean): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/super-admin/features/${id}/toggle`, headers, {
        method: 'PATCH',
        body: JSON.stringify({ enabled }),
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },
};
