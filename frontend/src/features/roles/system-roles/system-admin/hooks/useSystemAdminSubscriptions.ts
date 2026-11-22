import { useState, useEffect, useCallback } from 'react';
import { systemAdminBillingApi } from '../api/system-admin-billing.api';
import { SubscriptionLifecycleMetrics, SubscriptionItem } from '../types/system-admin-billing.types';

export function useSystemAdminSubscriptions() {
  const [metrics, setMetrics] = useState<SubscriptionLifecycleMetrics | null>(null);
  const [subscriptions, setSubscriptions] = useState<SubscriptionItem[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [audienceFilter, setAudienceFilter] = useState('ALL');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const fetchData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [m, s] = await Promise.all([
        systemAdminBillingApi.getLifecycleMetrics().catch(() => null),
        systemAdminBillingApi.getSubscriptions(page, 20, statusFilter, audienceFilter, search),
      ]);
      if (m) setMetrics(m);
      setSubscriptions(s.content || []);
      setTotalElements(s.totalElements || 0);
    } catch (err: any) {
      setError(err?.message || 'Failed to load subscriptions data');
    } finally {
      setLoading(false);
    }
  }, [page, statusFilter, audienceFilter, search]);

  useEffect(() => {
    fetchData();
  }, [fetchData]);

  const handleCancel = async (subId: number, immediate: boolean, reason: string) => {
    try {
      await systemAdminBillingApi.cancelSubscription(subId, immediate, reason);
      setActionSuccess(`Subscription #${subId} ${immediate ? 'cancelled immediately' : 'scheduled for period-end cancellation'}.`);
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to cancel subscription');
    }
  };

  const handlePause = async (subId: number, reason: string) => {
    try {
      await systemAdminBillingApi.pauseSubscription(subId, reason);
      setActionSuccess(`Subscription #${subId} placed on administrative hold.`);
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to pause subscription');
    }
  };

  const handleResume = async (subId: number) => {
    try {
      await systemAdminBillingApi.resumeSubscription(subId);
      setActionSuccess(`Subscription #${subId} reactivated.`);
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to reactivate subscription');
    }
  };

  const handleExtendGrace = async (subId: number, additionalDays: number, reason: string) => {
    try {
      await systemAdminBillingApi.extendGracePeriod(subId, additionalDays, reason);
      setActionSuccess(`Grace period extended by ${additionalDays} days for Subscription #${subId}.`);
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to extend grace period');
    }
  };

  const handleExtendTrial = async (subId: number, additionalDays: number) => {
    try {
      await systemAdminBillingApi.extendTrial(subId, additionalDays);
      setActionSuccess(`Trial extended by ${additionalDays} days for Subscription #${subId}.`);
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to extend trial');
    }
  };

  const handleChangePlan = async (subId: number, newPlanId: number, immediate: boolean) => {
    try {
      await systemAdminBillingApi.changeSubscriptionPlan(subId, newPlanId, immediate);
      setActionSuccess(`Subscription #${subId} migrated to new plan.`);
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to change plan');
    }
  };

  const handleSweep = async () => {
    try {
      await systemAdminBillingApi.triggerLifecycleSweep();
      setActionSuccess('Lifecycle sweep executed across worker cluster.');
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to trigger sweep');
    }
  };

  return {
    metrics,
    subscriptions,
    totalElements,
    statusFilter,
    setStatusFilter,
    audienceFilter,
    setAudienceFilter,
    search,
    setSearch,
    page,
    setPage,
    loading,
    error,
    actionSuccess,
    clearActionSuccess: () => setActionSuccess(null),
    reload: fetchData,
    cancelSubscription: handleCancel,
    pauseSubscription: handlePause,
    resumeSubscription: handleResume,
    extendGrace: handleExtendGrace,
    extendTrial: handleExtendTrial,
    changePlan: handleChangePlan,
    triggerSweep: handleSweep,
  };
}
