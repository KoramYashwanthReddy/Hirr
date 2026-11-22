import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { CatalogProvider } from '../types/system-admin-integrations.types';

export const systemAdminIntegrationsConnectorsApi = {
  async getCatalog(category?: string, search?: string): Promise<CatalogProvider[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const params = new URLSearchParams();
      if (category && category !== 'ALL') params.set('category', category);
      if (search) params.set('search', search);
      const res = await adminFetch(`/api/v1/integrations/catalog?${params.toString()}`, headers);
      if (res?.ok) {
        const json = await res.json();
        const content = json.data?.content || json.data || [];
        return Array.isArray(content) ? content : [];
      }
    } catch {
      // return empty array
    }
    return [];
  },

  async getCategories(): Promise<string[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/integrations/catalog/categories', headers);
      if (res?.ok) {
        const json = await res.json();
        const list = json.data || [];
        if (Array.isArray(list)) {
          return list.map((item: { category?: string } | string) =>
            typeof item === 'string' ? item : (item?.category ?? '')
          ).filter(Boolean);
        }
      }
    } catch {
      // return default
    }
    return ['AUTHENTICATION', 'DATABASE', 'COMMUNICATION', 'STORAGE', 'PAYMENTS', 'AI', 'WEBHOOKS'];
  },

  async getInstances(): Promise<Array<{ id: number; name: string; providerId: string; status: string; enabled: boolean }>> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/integrations/instances', headers);
      if (res?.ok) {
        const json = await res.json();
        const content = json.data?.content || json.data || [];
        return Array.isArray(content) ? content : [];
      }
    } catch {
      // return empty
    }
    return [];
  },

  async toggleInstance(id: number, action: 'enable' | 'disable' | 'decommission'): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/integrations/instances/${id}/${action}`, {
      ...headers,
      method: 'POST',
    });
    return Boolean(res?.ok);
  },
};
