import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { CompanyOverrideItem } from '../types/system-admin-billing.types';

export const systemAdminOverridesApi = {
  async getOverrides(): Promise<CompanyOverrideItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/company-overrides', headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data || body;
        if (Array.isArray(list)) return list;
      }
    } catch {
      // return empty
    }
    return [];
  },

  async createOverride(data: Partial<CompanyOverrideItem>): Promise<{ success: boolean; error?: string }> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/company-overrides', headers, {
        method: 'POST',
        body: JSON.stringify(data),
      });
      return { success: res?.ok || false };
    } catch (err: any) {
      return { success: false, error: err.message };
    }
  },

  async deleteOverride(id: number): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/system-roles/company-overrides/${id}`, headers, {
        method: 'DELETE',
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },
};
