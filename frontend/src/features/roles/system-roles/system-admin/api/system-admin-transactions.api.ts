import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { TransactionMetrics, TransactionItem } from '../types/system-admin-billing.types';
import { EMPTY_TRANSACTION_METRICS } from '../data/system-admin-billing.data';

export const systemAdminTransactionsApi = {
  async getTransactionStats(): Promise<TransactionMetrics> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/transactions/stats', headers);
      if (res?.ok) {
        const body = await res.json();
        const d = body.data || body;
        return {
          totalTransactions: Number(d.totalTransactions || 0),
          successfulTransactions: Number(d.successfulTransactions || 0),
          failedTransactions: Number(d.failedTransactions || 0),
          refundedTransactions: Number(d.refundedTransactions || 0),
          totalVolume: Number(d.totalVolume || 0),
          refundVolume: Number(d.refundVolume || 0),
          currency: d.currency || 'INR',
        };
      }
    } catch {
      // empty metrics
    }
    return EMPTY_TRANSACTION_METRICS;
  },

  async getTransactions(
    status?: string,
    customerType?: string,
    provider?: string,
    search?: string
  ): Promise<TransactionItem[]> {
    const headers = await ensureAdminAuthHeaders();
    const params = new URLSearchParams();
    if (status && status !== 'ALL') params.append('status', status);
    if (customerType && customerType !== 'ALL') params.append('customerType', customerType);
    if (provider && provider !== 'ALL') params.append('provider', provider);
    if (search?.trim()) params.append('search', search.trim());

    try {
      const res = await adminFetch(`/api/v1/system-roles/billing/transactions?${params.toString()}`, headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data || body;
        const arr = Array.isArray(list) ? list : list.content || [];
        return arr.map((t: any) => ({
          id: t.id,
          transactionReference: t.transactionReference || t.reference || `TXN-${t.id}`,
          orderId: t.orderId || '-',
          provider: t.provider || 'RAZORPAY',
          providerPaymentId: t.providerPaymentId || '-',
          amount: Number(t.amount || 0),
          currency: t.currency || 'INR',
          status: t.status || 'CAPTURED',
          customerName: t.customerName || 'Tenant',
          customerEmail: t.customerEmail || '',
          customerType: t.customerType || 'COMPANY',
          paymentMethod: t.paymentMethod || 'Online Gateway',
          createdAt: t.createdAt || new Date().toISOString(),
        }));
      }
    } catch {
      // empty array
    }
    return [];
  },

  async processRefund(
    transactionId: number,
    amount: number,
    reason: string,
    adminNotes?: string
  ): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/transactions/${transactionId}/refund`, headers, {
      method: 'POST',
      body: JSON.stringify({ amount, reason, adminNotes }),
    });
    return res?.json();
  },
};
