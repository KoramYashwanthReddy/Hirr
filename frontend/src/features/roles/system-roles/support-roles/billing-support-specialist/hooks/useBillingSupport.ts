import { useCallback, useEffect, useState } from 'react';
import { billingSupportApi } from '../api/billing-support.api';
import {
  BillingDisputeItem,
  BillingSupportTab,
  BillingTicketItem,
  RefundRequestItem,
  RefundStatsSummary,
} from '../types/billing-support.types';

export function useBillingSupport() {
  const [activeTab, setActiveTab] = useState<BillingSupportTab>('tickets');
  const [tickets, setTickets] = useState<BillingTicketItem[]>([]);
  const [refunds, setRefunds] = useState<RefundRequestItem[]>([]);
  const [disputes, setDisputes] = useState<BillingDisputeItem[]>([]);
  const [stats, setStats] = useState<RefundStatsSummary>({});
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const [tRes, rRes, sRes, dRes] = await Promise.all([
      billingSupportApi.getTickets(),
      billingSupportApi.getRefundRequests(),
      billingSupportApi.getRefundStats(),
      billingSupportApi.getDisputes(),
    ]);
    if (!tRes.ok && !rRes.ok) {
      setError(tRes.error || rRes.error || 'Failed to load billing support workspace.');
      setCorrelationId(tRes.correlationId || rRes.correlationId);
    }
    if (tRes.ok) setTickets(tRes.data || []);
    if (rRes.ok) setRefunds(rRes.data || []);
    if (sRes.ok && sRes.data) setStats(sRes.data);
    if (dRes.ok) setDisputes(dRes.data || []);
    setIsLoading(false);
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const handleRefundAction = async (id: string | number, action: 'APPROVE' | 'REJECT' | 'EXECUTE') => {
    if (action === 'EXECUTE') {
      await billingSupportApi.executeRefund(id);
    } else {
      await billingSupportApi.decideRefund(id, action, `Billing specialist ${action.toLowerCase()}`);
    }
    await refresh();
  };

  return {
    activeTab,
    setActiveTab,
    tickets,
    refunds,
    disputes,
    stats,
    isLoading,
    error,
    correlationId,
    refresh,
    handleRefundAction,
  };
}
