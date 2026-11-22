import { useState, useEffect, useCallback } from 'react';
import { WorkerTaskLease, WorkerLeaseMetrics, WorkerExecutionSummary } from '../types/system-admin-referrals.types';
import { systemAdminReferralsInfraApi } from '../api/system-admin-referrals-infra.api';

export const useSystemAdminReferralWorkers = () => {
  const [metrics, setMetrics] = useState<WorkerLeaseMetrics | null>(null);
  const [leases, setLeases] = useState<WorkerTaskLease[]>([]);
  const [lastSweepResult, setLastSweepResult] = useState<WorkerExecutionSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [met, lss] = await Promise.all([
        systemAdminReferralsInfraApi.getWorkerMetrics(),
        systemAdminReferralsInfraApi.getWorkerLeases(),
      ]);
      setMetrics(met);
      setLeases(lss);
    } catch (err: any) {
      setError(err.message || 'Failed to load worker leases');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const recoverLeases = async () => {
    const ok = await systemAdminReferralsInfraApi.recoverStaleLeases();
    if (ok) {
      setActionSuccess('Triggered recovery for stale worker leases.');
      await loadData();
    } else {
      setError('Failed to trigger worker lease recovery.');
    }
  };

  const runMaturationSweep = async () => {
    const res = await systemAdminReferralsInfraApi.triggerMaturationSweep();
    if (res) {
      setLastSweepResult(res);
      setActionSuccess(`Maturation sweep completed: ${res.maturedCredits} credits matured.`);
      await loadData();
    } else {
      setError('Maturation sweep failed or returned no response.');
    }
  };

  const runExpirationSweep = async () => {
    const res = await systemAdminReferralsInfraApi.triggerExpirationSweep();
    if (res) {
      setLastSweepResult(res);
      setActionSuccess(`Expiration sweep completed: ${res.expiredCredits} credits expired.`);
      await loadData();
    } else {
      setError('Expiration sweep failed or returned no response.');
    }
  };

  return {
    metrics,
    leases,
    lastSweepResult,
    loading,
    error,
    actionSuccess,
    clearSuccess: () => setActionSuccess(null),
    recoverLeases,
    runMaturationSweep,
    runExpirationSweep,
    refresh: loadData,
  };
};
