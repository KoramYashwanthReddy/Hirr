import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { CacheClusterStats } from '../types/system-admin-billing.types';

export const systemAdminCacheApi = {
  async getCacheStats(): Promise<CacheClusterStats> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/admin/cache/stats', headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // return empty metrics
    }
    return {
      status: 'DISCONNECTED',
      usedMemoryBytes: 0,
      totalKeys: 0,
      hitRatio: 0,
      connectedClients: 0,
      uptimeSeconds: 0,
      keyPrefixes: [],
    };
  },

  async clearPrefix(prefix: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/admin/cache/clear', headers, {
        method: 'POST',
        body: JSON.stringify({ prefix }),
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },
};
