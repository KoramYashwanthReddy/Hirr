import { useState, useEffect, useCallback } from 'react';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';
import type {
  RolloutItem,
  RolloutStats,
  CreateRolloutPayload,
} from '../types/system-admin-features.types';
import type { UpdateRolloutPayload } from '../types/system-admin-features-extra.types';

export const useFeatureRollouts = () => {
  const [rollouts, setRollouts] = useState<RolloutItem[]>([]);
  const [stats, setStats] = useState<RolloutStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('ALL');
  const [rolloutUnit, setRolloutUnit] = useState('ALL');
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, statsRes] = await Promise.all([
        systemAdminFeaturesApi.getRollouts({ page, size: 10, search, status, rolloutUnit }),
        systemAdminFeaturesApi.getRolloutStats(),
      ]);
      setRollouts(res.content);
      setTotal(res.totalElements);
      setStats(statsRes);
    } catch {
      setError('Failed to load progressive canary rollouts.');
    } finally {
      setLoading(false);
    }
  }, [page, search, status, rolloutUnit]);

  useEffect(() => { load(); }, [load]);

  const updateStatus = async (id: number, action: 'activate' | 'pause' | 'resume' | 'stop' | 'archive') => {
    try {
      const ok = await systemAdminFeaturesApi.updateRolloutStatus(id, action);
      if (ok) await load();
      return ok;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Rollout update failed.');
      return false;
    }
  };

  const create = async (payload: CreateRolloutPayload) => {
    try {
      const res = await systemAdminFeaturesApi.createRollout(payload);
      if (res) await load();
      return res;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Rollout creation failed.');
      return null;
    }
  };

  const update = async (id: number, payload: UpdateRolloutPayload) => {
    try {
      const res = await systemAdminFeaturesApi.updateRollout(id, payload);
      if (res) await load();
      return res;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Rollout update failed.');
      return null;
    }
  };

  return {
    rollouts, stats, loading, error,
    search, setSearch: (v: string) => { setSearch(v); setPage(0); },
    status, setStatus: (v: string) => { setStatus(v); setPage(0); },
    rolloutUnit, setRolloutUnit: (v: string) => { setRolloutUnit(v); setPage(0); },
    page, setPage, total,
    refresh: load, updateStatus, create, update,
  };
};
