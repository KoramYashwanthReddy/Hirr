import { useState, useEffect, useCallback } from 'react';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';
import type {
  CompanyOverrideItem,
  CompanyOverrideStats,
  CreateCompanyOverridePayload,
} from '../types/system-admin-features.types';

export const useCompanyOverrides = () => {
  const [overrides, setOverrides] = useState<CompanyOverrideItem[]>([]);
  const [stats, setStats] = useState<CompanyOverrideStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('ALL');
  const [overrideType, setOverrideType] = useState('ALL');
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, statsRes] = await Promise.all([
        systemAdminFeaturesApi.getCompanyOverrides({ page, size: 10, search, status, overrideType }),
        systemAdminFeaturesApi.getCompanyOverrideStats(),
      ]);
      setOverrides(res.content);
      setTotal(res.totalElements);
      setStats(statsRes);
    } catch {
      setError('Failed to load company overrides.');
    } finally {
      setLoading(false);
    }
  }, [page, search, status, overrideType]);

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

  const update = async (id: number, payload: Partial<CreateCompanyOverridePayload>) => {
    try {
      const res = await systemAdminFeaturesApi.updateCompanyOverride(id, payload);
      if (res) await load();
      return res;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Company override update failed.');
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

  return {
    overrides, stats, loading, error,
    search, setSearch: (v: string) => { setSearch(v); setPage(0); },
    status, setStatus: (v: string) => { setStatus(v); setPage(0); },
    overrideType, setOverrideType: (v: string) => { setOverrideType(v); setPage(0); },
    page, setPage, total, refresh: load, create, update, revoke,
  };
};
