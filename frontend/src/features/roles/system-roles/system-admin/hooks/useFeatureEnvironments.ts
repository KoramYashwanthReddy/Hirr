import { useState, useEffect, useCallback } from 'react';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';
import type { EnvironmentItem, EnvironmentStats } from '../types/system-admin-features.types';
import type { CreateEnvironmentPayload } from '../types/system-admin-features-extra.types';

export const useFeatureEnvironments = () => {
  const [environments, setEnvironments] = useState<EnvironmentItem[]>([]);
  const [stats, setStats] = useState<EnvironmentStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('ALL');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, statsRes] = await Promise.all([
        systemAdminFeaturesApi.getEnvironments({ search, status, size: 50 }),
        systemAdminFeaturesApi.getEnvironmentStats(),
      ]);
      setEnvironments(res);
      setStats(statsRes);
    } catch {
      setError('Failed to load environments topology.');
    } finally {
      setLoading(false);
    }
  }, [search, status]);

  useEffect(() => { load(); }, [load]);

  const create = async (payload: CreateEnvironmentPayload) => {
    try {
      const res = await systemAdminFeaturesApi.createEnvironment(payload);
      if (res) await load();
      return res;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Environment creation failed.');
      return null;
    }
  };

  const archive = async (id: number) => {
    try {
      await systemAdminFeaturesApi.archiveEnvironment(id);
      await load();
      return true;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Environment archive failed.');
      return false;
    }
  };

  return { environments, stats, loading, error, search, setSearch, status, setStatus, refresh: load, create, archive };
};
