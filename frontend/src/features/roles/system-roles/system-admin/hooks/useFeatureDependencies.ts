import { useState, useEffect, useCallback } from 'react';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';
import type { FeatureDependencyItem } from '../types/system-admin-features.types';
import type { FeatureDependencyStats } from '../types/system-admin-features-extra.types';

export const useFeatureDependencies = () => {
  const [dependencies, setDependencies] = useState<FeatureDependencyItem[]>([]);
  const [stats, setStats] = useState<FeatureDependencyStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('ALL');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, statsRes] = await Promise.all([
        systemAdminFeaturesApi.getDependencies({ search, status, size: 50 }),
        systemAdminFeaturesApi.getDependencyStats(),
      ]);
      setDependencies(res);
      setStats(statsRes);
    } catch {
      setError('Failed to load feature dependencies.');
    } finally {
      setLoading(false);
    }
  }, [search, status]);

  useEffect(() => { load(); }, [load]);

  const create = async (payload: { dependentFlagId: number; requiredFlagId: number; description?: string }) => {
    try {
      const res = await systemAdminFeaturesApi.createDependency(payload);
      if (res) await load();
      return res;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Failed to create dependency.');
      return null;
    }
  };

  const deactivate = async (id: number) => {
    try {
      await systemAdminFeaturesApi.deactivateDependency(id);
      await load();
      return true;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Failed to deactivate dependency.');
      return false;
    }
  };

  const remove = async (id: number, permanent = false) => {
    try {
      await systemAdminFeaturesApi.deleteDependency(id, permanent);
      await load();
      return true;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Failed to delete dependency.');
      return false;
    }
  };

  return {
    dependencies, stats, loading, error,
    search, setSearch, status, setStatus,
    refresh: load, create, deactivate, remove,
  };
};
