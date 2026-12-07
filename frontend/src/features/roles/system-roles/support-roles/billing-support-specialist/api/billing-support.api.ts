import { supportRequest } from '../../common/api/support-http';
import {
  BillingDisputeItem,
  BillingTicketItem,
  RefundRequestItem,
  RefundStatsSummary,
} from '../types/billing-support.types';

function unwrapList<T>(raw: unknown): T[] {
  if (Array.isArray(raw)) return raw as T[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    if (Array.isArray(obj.content)) return obj.content as T[];
    if (Array.isArray(obj.items)) return obj.items as T[];
  }
  return [];
}

export const billingSupportApi = {
  getTickets: async () => {
    const res = await supportRequest<unknown>('/api/v1/support/tickets/agent?page=0&size=50');
    const all = unwrapList<BillingTicketItem>(res.data);
    return {
      ...res,
      data: all.filter((t) => {
        const c = (t.category || '').toUpperCase();
        const s = (t.subject || '').toUpperCase();
        return c.includes('BILL') || c.includes('REFUND') || c.includes('PAYMENT') || s.includes('INVOICE') || c === 'GENERAL' || !c;
      }),
    };
  },
  getRefundStats: () => supportRequest<RefundStatsSummary>('/api/v1/support/billing/refund-requests/stats'),
  getRefundRequests: async () => {
    const res = await supportRequest<unknown>('/api/v1/support/billing/refund-requests?page=0&size=50');
    return { ...res, data: unwrapList<RefundRequestItem>(res.data) };
  },
  createRefundRequest: (payload: { transactionReference: string; amount: number; reason: string }) =>
    supportRequest<RefundRequestItem>('/api/v1/support/billing/refund-requests', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  decideRefund: (id: string | number, decision: 'APPROVE' | 'REJECT', reason: string) =>
    supportRequest<unknown>(`/api/v1/support/billing/refund-approvals/${encodeURIComponent(String(id))}/decision`, {
      method: 'POST',
      body: JSON.stringify({ decision, reason }),
    }),
  executeRefund: (id: string | number) =>
    supportRequest<unknown>(`/api/v1/support/billing/refund-approvals/${encodeURIComponent(String(id))}/execute`, {
      method: 'POST',
    }),
  getDisputes: async () => {
    const res = await supportRequest<unknown>('/api/v1/support/billing/disputes?page=0&size=50');
    return { ...res, data: unwrapList<BillingDisputeItem>(res.data) };
  },
};
