import { useState, useEffect, useCallback } from 'react';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';
import type { FeatureScheduleItem } from '../types/system-admin-features.types';
import type {
  FeatureScheduleStats,
  CreateFeatureSchedulePayload,
} from '../types/system-admin-features-extra.types';

export const useFeatureSchedules = () => {
  const [schedules, setSchedules] = useState<FeatureScheduleItem[]>([]);
  const [stats, setStats] = useState<FeatureScheduleStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('ALL');
  const [operationType, setOperationType] = useState('ALL');
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, statsRes] = await Promise.all([
        systemAdminFeaturesApi.getSchedules({ page, size: 10, search, status, operationType }),
        systemAdminFeaturesApi.getScheduleStats(),
      ]);
      setSchedules(res.content);
      setTotal(res.totalElements);
      setStats(statsRes);
    } catch {
      setError('Failed to load feature schedules.');
    } finally {
      setLoading(false);
    }
  }, [page, search, status, operationType]);

  useEffect(() => { load(); }, [load]);

  const create = async (payload: CreateFeatureSchedulePayload) => {
    try {
      const res = await systemAdminFeaturesApi.createSchedule(payload);
      if (res) await load();
      return res;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Failed to create schedule.');
      return null;
    }
  };

  const update = async (id: number, payload: Partial<CreateFeatureSchedulePayload>) => {
    try {
      const res = await systemAdminFeaturesApi.updateSchedule(id, payload);
      if (res) await load();
      return res;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Failed to update schedule.');
      return null;
    }
  };

  const cancel = async (id: number, reason?: string) => {
    try {
      const ok = await systemAdminFeaturesApi.cancelSchedule(id, reason);
      if (ok) await load();
      return ok;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Schedule cancellation failed.');
      return false;
    }
  };

  const retry = async (id: number) => {
    try {
      await systemAdminFeaturesApi.retrySchedule(id);
      await load();
      return true;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Schedule retry failed.');
      return false;
    }
  };

  return {
    schedules, stats, loading, error,
    search, setSearch: (v: string) => { setSearch(v); setPage(0); },
    status, setStatus: (v: string) => { setStatus(v); setPage(0); },
    operationType, setOperationType: (v: string) => { setOperationType(v); setPage(0); },
    page, setPage, total,
    refresh: load, create, update, cancel, retry,
  };
};
