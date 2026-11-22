import { useState, useEffect, useCallback } from 'react';
import { systemAdminBillingApi } from '../api/system-admin-billing.api';
import { DunningMetrics, DunningCaseItem } from '../types/system-admin-billing.types';

export function useSystemAdminDunning() {
  const [metrics, setMetrics] = useState<DunningMetrics | null>(null);
  const [cases, setCases] = useState<DunningCaseItem[]>([]);
  const [selectedCase, setSelectedCase] = useState<DunningCaseItem | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const fetchData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [m, c] = await Promise.all([
        systemAdminBillingApi.getDunningMetrics().catch(() => null),
        systemAdminBillingApi.getDunningCases(),
      ]);
      if (m) setMetrics(m);
      setCases(c);
    } catch (err: any) {
      setError(err?.message || 'Failed to load dunning cases');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchData();
  }, [fetchData]);

  const retryCase = async (caseId: number) => {
    try {
      await systemAdminBillingApi.retryDunningCase(caseId);
      setActionSuccess(`Payment retry dispatched for Case #${caseId}.`);
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to dispatch payment retry');
    }
  };

  const rescheduleCase = async (caseId: number, newDate: string, reason?: string) => {
    try {
      await systemAdminBillingApi.rescheduleDunningCase(caseId, newDate, reason);
      setActionSuccess(`Case #${caseId} rescheduled for retry on ${new Date(newDate).toLocaleDateString()}.`);
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to reschedule retry');
    }
  };

  const closeCase = async (caseId: number, reason: string) => {
    try {
      await systemAdminBillingApi.closeDunningCase(caseId, reason);
      setActionSuccess(`Case #${caseId} closed: ${reason}`);
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to close case');
    }
  };

  const triggerSweep = async () => {
    try {
      await systemAdminBillingApi.triggerDunningSweep();
      setActionSuccess('Dunning auto-retry worker sweep completed.');
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to trigger dunning sweep');
    }
  };

  return {
    metrics,
    cases,
    selectedCase,
    setSelectedCase,
    loading,
    error,
    actionSuccess,
    clearActionSuccess: () => setActionSuccess(null),
    reload: fetchData,
    retryCase,
    rescheduleCase,
    closeCase,
    triggerSweep,
  };
}
