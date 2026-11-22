import { useState, useCallback } from 'react';
import { BillingOpsMetrics } from '../types/billing-operations.types';
import { DEFAULT_BILLING_OPS_METRICS } from '../data/billing-operations.data';
import { billingOperationsApi } from '../api/billing-operations.api';

export const useBillingOperations = () => {
  const [metrics, setMetrics] = useState<BillingOpsMetrics>(DEFAULT_BILLING_OPS_METRICS);
  const [isLoading, setIsLoading] = useState(false);
  const [isExecuting, setIsExecuting] = useState(false);
  const [lastActionMessage, setLastActionMessage] = useState<string | null>(null);

  const refreshMetrics = useCallback(async () => {
    setIsLoading(true);
    try {
      const data = await billingOperationsApi.fetchMetrics();
      setMetrics(data);
    } finally {
      setIsLoading(false);
    }
  }, []);

  const capturePayment = useCallback(async (invoiceId: string) => {
    setIsExecuting(true);
    try {
      const res = await billingOperationsApi.triggerManualCapture(invoiceId);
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
    capturePayment,
  };
};
