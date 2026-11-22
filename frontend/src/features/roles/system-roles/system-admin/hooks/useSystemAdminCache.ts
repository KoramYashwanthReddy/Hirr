import { useState, useEffect, useCallback } from 'react';
import { CacheClusterStats } from '../types/system-admin-billing.types';
import { systemAdminCacheApi } from '../api/system-admin-cache.api';

export const useSystemAdminCache = () => {
  const [stats, setStats] = useState<CacheClusterStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const loadStats = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await systemAdminCacheApi.getCacheStats();
      setStats(data);
    } catch (err: any) {
      setError(err.message || 'Failed to load cache cluster stats');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadStats();
  }, [loadStats]);

  const flushPrefix = async (prefix: string) => {
    const ok = await systemAdminCacheApi.clearPrefix(prefix);
    if (ok) {
      setActionSuccess(`Flushed cache keys with prefix '${prefix}'.`);
      await loadStats();
    } else {
      setError(`Failed to flush cache keys for prefix '${prefix}'.`);
    }
  };

  return {
    stats,
    loading,
    error,
    actionSuccess,
    clearSuccess: () => setActionSuccess(null),
    refresh: loadStats,
    flushPrefix,
  };
};
