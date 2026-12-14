import { useState, useEffect, useCallback } from 'react';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';
import type {
  FeatureFlagItem,
  FeatureFlagStats,
  CreateFeatureFlagPayload,
  EnvironmentItem,
} from '../types/system-admin-features.types';
import type { UpdateFeatureFlagPayload } from '../types/system-admin-features-extra.types';

export const useFeatureFlagRegistry = () => {
  const [features, setFeatures] = useState<FeatureFlagItem[]>([]);
  const [environments, setEnvironments] = useState<EnvironmentItem[]>([]);
  const [stats, setStats] = useState<FeatureFlagStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('ALL');
  const [status, setStatus] = useState('ALL');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(10);
  const [total, setTotal] = useState(0);
  const [sortBy, setSortBy] = useState('updatedAt');
  const [sortDirection, setSortDirection] = useState<'ASC' | 'DESC'>('DESC');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, statsRes, envRes] = await Promise.all([
        systemAdminFeaturesApi.getFeatures({ page, size, search, category, status, sortBy, sortDirection }),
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
  }, [page, size, search, category, status, sortBy, sortDirection]);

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
    const res = await systemAdminFeaturesApi.createFeature(payload);
    if (res) await load();
    return res;
  };

  const update = async (id: number, payload: UpdateFeatureFlagPayload) => {
    try {
      const res = await systemAdminFeaturesApi.updateFeature(id, payload);
      if (res) await load();
      return res;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Feature update failed.');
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

  const resetFilters = () => {
    setSearch('');
    setCategory('ALL');
    setStatus('ALL');
    setPage(0);
  };

  return {
    features, environments, stats, loading, error,
    search, setSearch: (v: string) => { setSearch(v); setPage(0); },
    category, setCategory: (v: string) => { setCategory(v); setPage(0); },
    status, setStatus: (v: string) => { setStatus(v); setPage(0); },
    page, setPage, size, setSize: (v: number) => { setSize(v); setPage(0); },
    total, sortBy, setSortBy, sortDirection, setSortDirection,
    refresh: load, toggle, create, update, archive, resetFilters,
  };
};
