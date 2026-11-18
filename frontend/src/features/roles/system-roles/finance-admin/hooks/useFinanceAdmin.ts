import { useState, useEffect, useCallback } from 'react';
import { FinanceMetricsData, FinanceOperationResult } from '../types/finance-admin.types';
import { financeAdminApi } from '../api/finance-admin.api';
import { DEFAULT_FINANCE_DATA } from '../data/finance-admin.data';

export const useFinanceAdmin = () => {
  const [data, setData] = useState<FinanceMetricsData>(DEFAULT_FINANCE_DATA);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isExecuting, setIsExecuting] = useState<boolean>(false);
  const [lastResult, setLastResult] = useState<FinanceOperationResult | null>(null);

  const fetchFinanceData = useCallback(async () => {
    try {
      const res = await financeAdminApi.getFinanceData();
      setData(res);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchFinanceData();
    const timer = setInterval(fetchFinanceData, 15000);
    return () => clearInterval(timer);
  }, [fetchFinanceData]);

  const adjudicateRefund = async (refundId: string, decision: 'APPROVED' | 'REJECTED') => {
    setIsExecuting(true);
    try {
      const res = await financeAdminApi.adjudicateRefund(refundId, decision);
      setLastResult(res);
      await fetchFinanceData();
    } finally {
      setIsExecuting(false);
    }
  };

  const runReconciliation = async () => {
    setIsExecuting(true);
    try {
      const res = await financeAdminApi.reconcileSubscriptions();
      setLastResult(res);
      await fetchFinanceData();
    } finally {
      setIsExecuting(false);
    }
  };

  return {
    data,
    isLoading,
    isExecuting,
    lastResult,
    refreshFinanceData: fetchFinanceData,
    adjudicateRefund,
    runReconciliation,
  };
};
