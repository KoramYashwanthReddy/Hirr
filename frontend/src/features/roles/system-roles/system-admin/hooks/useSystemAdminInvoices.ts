import { useState, useEffect, useCallback } from 'react';
import { systemAdminBillingApi } from '../api/system-admin-billing.api';
import { InvoiceMetrics, InvoiceItem } from '../types/system-admin-billing.types';

export function useSystemAdminInvoices() {
  const [metrics, setMetrics] = useState<InvoiceMetrics | null>(null);
  const [invoices, setInvoices] = useState<InvoiceItem[]>([]);
  const [selectedInvoice, setSelectedInvoice] = useState<InvoiceItem | null>(null);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [paymentStatusFilter, setPaymentStatusFilter] = useState('ALL');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const fetchData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [m, invList] = await Promise.all([
        systemAdminBillingApi.getInvoiceMetrics().catch(() => null),
        systemAdminBillingApi.getInvoices(statusFilter, paymentStatusFilter, search),
      ]);
      if (m) setMetrics(m);
      setInvoices(invList);
    } catch (err: any) {
      setError(err?.message || 'Failed to load invoices');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, paymentStatusFilter, search]);

  useEffect(() => {
    fetchData();
  }, [fetchData]);

  const handleVoidInvoice = async (invoiceId: number, reason: string) => {
    try {
      await systemAdminBillingApi.voidInvoice(invoiceId, reason);
      setActionSuccess(`Invoice #${invoiceId} voided successfully.`);
      await fetchData();
    } catch (err: any) {
      setError(err?.message || 'Failed to void invoice');
    }
  };

  const handleResendInvoice = async (invoiceId: number) => {
    try {
      await systemAdminBillingApi.resendInvoice(invoiceId);
      setActionSuccess(`Invoice #${invoiceId} email dispatched to customer billing contact.`);
    } catch (err: any) {
      setError(err?.message || 'Failed to resend invoice');
    }
  };

  return {
    metrics,
    invoices,
    selectedInvoice,
    setSelectedInvoice,
    statusFilter,
    setStatusFilter,
    paymentStatusFilter,
    setPaymentStatusFilter,
    search,
    setSearch,
    loading,
    error,
    actionSuccess,
    clearActionSuccess: () => setActionSuccess(null),
    reload: fetchData,
    voidInvoice: handleVoidInvoice,
    resendInvoice: handleResendInvoice,
    getPdfUrl: systemAdminBillingApi.getInvoicePdfUrl,
  };
}
