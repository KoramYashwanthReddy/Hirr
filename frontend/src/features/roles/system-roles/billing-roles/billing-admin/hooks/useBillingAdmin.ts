import { useState, useCallback } from 'react';
import { BillingAdminMetrics } from '../types/billing-admin.types';
import { DEFAULT_BILLING_ADMIN_METRICS } from '../data/billing-admin.data';
import { billingAdminApi } from '../api/billing-admin.api';

export const useBillingAdmin = () => {
  const [metrics, setMetrics] = useState<BillingAdminMetrics>(DEFAULT_BILLING_ADMIN_METRICS);
  const [isLoading, setIsLoading] = useState(false);
  const [isExecuting, setIsExecuting] = useState(false);
  const [lastActionMessage, setLastActionMessage] = useState<string | null>(null);

  const refreshMetrics = useCallback(async () => {
    setIsLoading(true);
    try {
      const data = await billingAdminApi.fetchMetrics();
      setMetrics(data);
    } finally {
      setIsLoading(false);
    }
  }, []);

  const syncGateway = useCallback(async (gatewayId: string) => {
    setIsExecuting(true);
    try {
      const res = await billingAdminApi.syncGateway(gatewayId);
      setLastActionMessage(res.message);
    } finally {
      setIsExecuting(false);
    }
  }, []);

  return {
    metrics,
    isLoading,
    isExecuting,
    lastActionMessage,
    refreshMetrics,
    syncGateway,
  };
};
