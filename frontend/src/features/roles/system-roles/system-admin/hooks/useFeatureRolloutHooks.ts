import { useState, useEffect, useCallback } from 'react';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';
import {
  RolloutItem,
  RolloutStats,
  CreateRolloutPayload,
  CompanyOverrideItem,
  CompanyOverrideStats,
  CreateCompanyOverridePayload,
  EnvironmentItem,
  EnvironmentStats,
} from '../types/system-admin-features.types';

export const useFeatureRollouts = () => {
  const [rollouts, setRollouts] = useState<RolloutItem[]>([]);
  const [stats, setStats] = useState<RolloutStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('ALL');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, statsRes] = await Promise.all([
        systemAdminFeaturesApi.getRollouts({ search, status }),
        systemAdminFeaturesApi.getRolloutStats(),
      ]);
      setRollouts(res.content);
      setStats(statsRes);
    } catch {
      setError('Failed to load progressive canary rollouts.');
    } finally {
      setLoading(false);
    }
  }, [search, status]);

  useEffect(() => { load(); }, [load]);

  const updateStatus = async (id: number, action: 'activate' | 'pause' | 'resume' | 'stop') => {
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

  return { rollouts, stats, loading, error, search, setSearch, status, setStatus, refresh: load, updateStatus, create };
};

export const useCompanyOverrides = () => {
  const [overrides, setOverrides] = useState<CompanyOverrideItem[]>([]);
  const [stats, setStats] = useState<CompanyOverrideStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('ALL');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, statsRes] = await Promise.all([
        systemAdminFeaturesApi.getCompanyOverrides({ search, status }),
        systemAdminFeaturesApi.getCompanyOverrideStats(),
      ]);
      setOverrides(res.content);
      setStats(statsRes);
    } catch {
      setError('Failed to load company overrides.');
    } finally {
      setLoading(false);
    }
  }, [search, status]);

  useEffect(() => { load(); }, [load]);

  const create = async (payload: CreateCompanyOverridePayload) => {
    try {
      const res = await systemAdminFeaturesApi.createCompanyOverride(payload);
      if (res) await load();
      return res;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Company override creation failed.');
      return null;
    }
  };

  const revoke = async (overrideId: number, reason?: string) => {
    try {
      const ok = await systemAdminFeaturesApi.revokeCompanyOverride(overrideId, reason);
      if (ok) await load();
      return ok;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Company override revocation failed.');
      return false;
    }
  };

  return { overrides, stats, loading, error, search, setSearch, status, setStatus, refresh: load, create, revoke };
};

export const useFeatureEnvironments = () => {
  const [environments, setEnvironments] = useState<EnvironmentItem[]>([]);
  const [stats, setStats] = useState<EnvironmentStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, statsRes] = await Promise.all([
        systemAdminFeaturesApi.getEnvironments(),
        systemAdminFeaturesApi.getEnvironmentStats(),
      ]);
      setEnvironments(res);
      setStats(statsRes);
    } catch {
      setError('Failed to load environments topology.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  return { environments, stats, loading, error, refresh: load };
};
