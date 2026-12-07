import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { CacheClusterStats } from '../types/system-admin-billing.types';
import type { DistributedCacheMetrics, DistributedCachePolicy, CacheInvalidationEvent } from '../types/distributed-cache.types';

async function distributedRequest<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = await ensureAdminAuthHeaders();
  const response = await adminFetch(`/api/v1/admin/cache/distributed${path}`, {
    ...headers,
    'X-Correlation-ID': globalThis.crypto?.randomUUID?.() ?? `cache-${Date.now()}`,
  }, init);
  if (!response) throw new Error('Cache management service is unreachable.');
  const body = await response.json().catch(() => null);
  if (!response.ok) throw new Error(body?.message || `Cache management request failed (${response.status}).`);
  return body as T;
}

export const systemAdminCacheApi = {
  getDistributedMetrics: () => distributedRequest<DistributedCacheMetrics>('/metrics'),
  getDistributedPolicies: () => distributedRequest<DistributedCachePolicy[]>('/policies'),
  getRecentInvalidations: () => distributedRequest<CacheInvalidationEvent[]>('/invalidations/recent'),
  evictNamespace: (namespace: string, tenantId: string, reason: string) =>
    distributedRequest<{ status: string; message: string }>('/evict', {
      method: 'POST',
      body: JSON.stringify({ namespace, tenantId, reason, dryRun: false }),
    }),
  async getCacheStats(): Promise<CacheClusterStats> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/admin/cache/stats', headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      throw new Error('Cache statistics could not be loaded.');
    }
    throw new Error('Cache statistics could not be loaded.');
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
