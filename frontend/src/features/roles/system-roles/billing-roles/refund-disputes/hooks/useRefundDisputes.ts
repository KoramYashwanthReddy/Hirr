import { useState, useCallback } from 'react';
import { RefundDisputesMetrics } from '../types/refund-disputes.types';
import { DEFAULT_REFUND_DISPUTES_METRICS } from '../data/refund-disputes.data';
import { refundDisputesApi } from '../api/refund-disputes.api';

export const useRefundDisputes = () => {
  const [metrics, setMetrics] = useState<RefundDisputesMetrics>(DEFAULT_REFUND_DISPUTES_METRICS);
  const [isLoading, setIsLoading] = useState(false);
  const [isExecuting, setIsExecuting] = useState(false);
  const [lastActionMessage, setLastActionMessage] = useState<string | null>(null);

  const refreshMetrics = useCallback(async () => {
    setIsLoading(true);
    try {
      const data = await refundDisputesApi.fetchMetrics();
      setMetrics(data);
    } finally {
      setIsLoading(false);
    }
  }, []);

  const handleApproveRefund = useCallback(async (refundId: string) => {
    setIsExecuting(true);
    try {
      const res = await refundDisputesApi.approveRefund(refundId);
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
    handleApproveRefund,
  };
};
