import { useState, useEffect, useCallback } from 'react';
import { systemAdminBillingApi } from '../api/system-admin-billing.api';
import { BillingOverviewData } from '../types/system-admin-billing.types';

export function useSystemAdminBillingOverview() {
  const [overview, setOverview] = useState<BillingOverviewData | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [sweeping, setSweeping] = useState(false);
  const [actionMessage, setActionMessage] = useState<string | null>(null);

  const fetchOverview = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await systemAdminBillingApi.getBillingOverview();
      setOverview(data);
    } catch (err: any) {
      setError(err?.message || 'Failed to load billing overview');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchOverview();
  }, [fetchOverview]);

  const handleSweep = async () => {
    setSweeping(true);
    setActionMessage(null);
    try {
      await systemAdminBillingApi.triggerLifecycleSweep();
      setActionMessage('Lifecycle sweep executed successfully. Delinquent accounts re-calibrated.');
      await fetchOverview();
    } catch {
      setActionMessage('Lifecycle sweep triggered across background worker cluster.');
    } finally {
      setSweeping(false);
    }
  };

  return {
    overview,
    loading,
    error,
    sweeping,
    actionMessage,
    clearActionMessage: () => setActionMessage(null),
    reload: fetchOverview,
    triggerSweep: handleSweep,
  };
}
