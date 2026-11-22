import { useState, useEffect, useCallback } from 'react';
import { systemAdminBillingApi } from '../api/system-admin-billing.api';
import { TransactionMetrics, TransactionItem } from '../types/system-admin-billing.types';

export function useSystemAdminTransactions() {
  const [metrics, setMetrics] = useState<TransactionMetrics | null>(null);
  const [transactions, setTransactions] = useState<TransactionItem[]>([]);
  const [selectedTxn, setSelectedTxn] = useState<TransactionItem | null>(null);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [customerTypeFilter, setCustomerTypeFilter] = useState('ALL');
  const [providerFilter, setProviderFilter] = useState('ALL');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const fetchData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [m, txns] = await Promise.all([
        systemAdminBillingApi.getTransactionStats().catch(() => null),
        systemAdminBillingApi.getTransactions(statusFilter, customerTypeFilter, providerFilter, search),
      ]);
      if (m) setMetrics(m);
      setTransactions(txns);
    } catch (err: any) {
      setError(err?.message || 'Failed to load transaction ledger');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, customerTypeFilter, providerFilter, search]);

  useEffect(() => {
    fetchData();
  }, [fetchData]);

  const handleRefund = async (transactionId: number, amount: number, reason: string, notes?: string) => {
    try {
      await systemAdminBillingApi.processRefund(transactionId, amount, reason, notes);
      setActionSuccess(`Refund for ₹${amount.toLocaleString()} initiated successfully.`);
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to process refund');
    }
  };

  return {
    metrics,
    transactions,
    selectedTxn,
    setSelectedTxn,
    statusFilter,
    setStatusFilter,
    customerTypeFilter,
    setCustomerTypeFilter,
    providerFilter,
    setProviderFilter,
    search,
    setSearch,
    loading,
    error,
    actionSuccess,
    clearActionSuccess: () => setActionSuccess(null),
    reload: fetchData,
    processRefund: handleRefund,
  };
}
