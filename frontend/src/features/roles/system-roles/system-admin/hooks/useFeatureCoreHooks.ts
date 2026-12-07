import { useState, useEffect, useCallback } from 'react';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';
import {
  FeatureFlagItem,
  FeatureFlagStats,
  CreateFeatureFlagPayload,
  EnvironmentItem,
} from '../types/system-admin-features.types';

export const useFeatureFlagRegistry = () => {
  const [features, setFeatures] = useState<FeatureFlagItem[]>([]);
  const [environments, setEnvironments] = useState<EnvironmentItem[]>([]);
  const [stats, setStats] = useState<FeatureFlagStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('ALL');
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, statsRes, envRes] = await Promise.all([
        systemAdminFeaturesApi.getFeatures({ page, size: 10, search, category }),
        systemAdminFeaturesApi.getFeatureStats(),
        systemAdminFeaturesApi.getEnvironments(),
      ]);
      setFeatures(res.content);
      setTotal(res.totalElements);
      setStats(statsRes);
      setEnvironments(envRes);
    } catch {
      setError('Failed to load feature flag catalog.');
    } finally {
      setLoading(false);
    }
  }, [page, search, category]);

  useEffect(() => { load(); }, [load]);

  const toggle = async (id: number) => {
    try {
      const ok = await systemAdminFeaturesApi.toggleFeature(id);
      if (ok) await load();
      return ok;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Feature update failed.');
      return false;
    }
  };

  const create = async (payload: CreateFeatureFlagPayload) => {
    try {
      const res = await systemAdminFeaturesApi.createFeature(payload);
      if (res) await load();
      return res;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Feature creation failed.');
      return null;
    }
  };

  const archive = async (id: number, reason?: string) => {
    try {
      const ok = await systemAdminFeaturesApi.archiveFeature(id, reason);
      if (ok) await load();
      return ok;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Feature archive failed.');
      return false;
    }
  };

  return {
    features,
    environments,
    stats,
    loading,
    error,
    search,
    setSearch,
    category,
    setCategory,
    page,
    setPage,
    total,
    refresh: load,
    toggle,
    create,
    archive,
  };
};
