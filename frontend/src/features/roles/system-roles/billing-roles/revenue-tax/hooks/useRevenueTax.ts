import { useState, useCallback } from 'react';
import { RevenueTaxMetrics } from '../types/revenue-tax.types';
import { DEFAULT_REVENUE_TAX_METRICS } from '../data/revenue-tax.data';
import { revenueTaxApi } from '../api/revenue-tax.api';

export const useRevenueTax = () => {
  const [metrics, setMetrics] = useState<RevenueTaxMetrics>(DEFAULT_REVENUE_TAX_METRICS);
  const [isLoading, setIsLoading] = useState(false);
  const [isExecuting, setIsExecuting] = useState(false);
  const [lastActionMessage, setLastActionMessage] = useState<string | null>(null);

  const refreshMetrics = useCallback(async () => {
    setIsLoading(true);
    try {
      const data = await revenueTaxApi.fetchMetrics();
      setMetrics(data);
    } finally {
      setIsLoading(false);
    }
  }, []);

  const triggerRecalculation = useCallback(async () => {
    setIsExecuting(true);
    try {
      const res = await revenueTaxApi.recalculateAmortization();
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
    triggerRecalculation,
  };
};
