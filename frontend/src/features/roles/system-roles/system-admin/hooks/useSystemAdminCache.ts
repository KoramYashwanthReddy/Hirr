import { useState, useEffect, useCallback } from 'react';
import { systemAdminCacheApi } from '../api/system-admin-cache.api';
import type { CacheInvalidationEvent, DistributedCacheMetrics, DistributedCachePolicy } from '../types/distributed-cache.types';

export const useSystemAdminCache = () => {
  const [metrics, setMetrics] = useState<DistributedCacheMetrics | null>(null);
  const [policies, setPolicies] = useState<DistributedCachePolicy[]>([]);
  const [invalidations, setInvalidations] = useState<CacheInvalidationEvent[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [nextMetrics, nextPolicies, nextInvalidations] = await Promise.all([
        systemAdminCacheApi.getDistributedMetrics(),
        systemAdminCacheApi.getDistributedPolicies(),
        systemAdminCacheApi.getRecentInvalidations(),
      ]);
      setMetrics(nextMetrics);
      setPolicies(nextPolicies);
      setInvalidations(nextInvalidations);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Cache operations could not be loaded.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { void refresh(); }, [refresh]);

  const evict = async (namespace: string, tenantId: string, reason: string) => {
    setBusy(true);
    setError(null);
    setActionSuccess(null);
    try {
      const result = await systemAdminCacheApi.evictNamespace(namespace, tenantId, reason);
      if (result.status !== 'SUCCESS') throw new Error(result.message || 'Cache eviction failed.');
      setActionSuccess(`Eviction requested for ${namespace}, company ${tenantId}.`);
      await refresh();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Cache eviction failed.');
    } finally {
      setBusy(false);
    }
  };

  return { metrics, policies, invalidations, loading, busy, error, actionSuccess,
    clearSuccess: () => setActionSuccess(null), refresh, evict };
};
