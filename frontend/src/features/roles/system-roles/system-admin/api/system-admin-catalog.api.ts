import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { CatalogFeatureItem } from '../types/system-admin-billing.types';

export const systemAdminCatalogApi = {
  async getCatalog(): Promise<CatalogFeatureItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/subscription/catalog', headers);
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
};
