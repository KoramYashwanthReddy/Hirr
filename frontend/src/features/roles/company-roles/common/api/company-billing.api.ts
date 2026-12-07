import { companyRequest, ensureCompanyToken, resolveActiveCompanyId } from './company-api.client';
import { companyPlanUpgradeApi } from './company-plan-upgrade.api';
import {
  CancellationPreview,
  CustomerTransaction,
  EligiblePlan,
  InvoiceDetail,
  LedgerJournalEntry,
  SubscriptionHistoryEvent,
  SubscriptionSummary,
  TaxProfile,
  TaxProfileUpdatePayload,
} from '../types/company-billing.types';

function unwrapList<T>(res: T[] | { content?: T[]; items?: T[]; eligiblePlans?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  if (res && Array.isArray(res.eligiblePlans)) return res.eligiblePlans;
  return [];
}

async function requireCompanyId(): Promise<string> {
  const cid = await resolveActiveCompanyId();
  if (!cid) throw { status: 400, message: 'No active company selected.' };
  return encodeURIComponent(cid);
}

export const companyBillingApi = {
  async getCurrentSubscription(): Promise<SubscriptionSummary> {
    const cid = await requireCompanyId();
    return companyRequest<SubscriptionSummary>(`/api/v1/subscriptions/current?companyId=${cid}`);
  },

  async getSubscriptionHistory(): Promise<SubscriptionHistoryEvent[]> {
    const cid = await requireCompanyId();
    return unwrapList(await companyRequest<SubscriptionHistoryEvent[]>(`/api/v1/subscriptions/history?companyId=${cid}`));
  },

  async getEligiblePlans(subscriptionId?: number): Promise<EligiblePlan[]> {
    if (subscriptionId) {
      const res = await companyRequest<{ eligiblePlans?: EligiblePlan[] }>(
        `/api/v1/billing/subscriptions/${subscriptionId}/plan-change/eligible-plans`
      );
      const list = unwrapList(res);
      if (list.length > 0) return list;
    }
    return companyPlanUpgradeApi.getCatalogPlans();
  },

  changePlan: companyPlanUpgradeApi.changePlan,

  async previewCancellation(): Promise<CancellationPreview> {
    const cid = await requireCompanyId();
    return companyRequest<CancellationPreview>(`/api/v1/billing/subscriptions/lifecycle/cancel/preview?companyId=${cid}`);
  },

  async cancelSubscription(reason: string): Promise<void> {
    const cid = await requireCompanyId();
    const key = `cancel-${cid}-${Date.now()}`;
    await companyRequest<unknown>(`/api/v1/billing/subscriptions/lifecycle/cancel?companyId=${cid}`, {
      method: 'POST',
      headers: { 'Idempotency-Key': key },
      body: JSON.stringify({ immediate: false, reason, companyId: Number(cid), idempotencyKey: key }),
    });
  },

  async reverseCancellation(): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest<unknown>(`/api/v1/billing/subscriptions/lifecycle/cancel/reverse?companyId=${cid}`, { method: 'POST' });
  },

  async getInvoices(): Promise<InvoiceDetail[]> {
    const cid = await requireCompanyId();
    return unwrapList(await companyRequest<InvoiceDetail[]>(`/api/v1/billing/invoices?companyId=${cid}`));
  },

  async resendInvoice(invoiceId: number): Promise<void> {
    await companyRequest<unknown>(`/api/v1/billing/invoices/${invoiceId}/resend`, { method: 'POST', body: '{}' });
  },

  async downloadInvoicePdf(invoiceId: number, invoiceNumber?: string): Promise<void> {
    const token = await ensureCompanyToken();
    const res = await fetch(`/api/v1/billing/invoices/${invoiceId}/download`, {
      headers: token ? { Authorization: `Bearer ${token}` } : {},
    });
    if (!res.ok) throw { status: res.status, message: 'Unable to download invoice PDF.' };
    const blob = await res.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `Invoice-${invoiceNumber || invoiceId}.pdf`;
    a.click();
    URL.revokeObjectURL(url);
  },

  async getTaxProfile(): Promise<TaxProfile | null> {
    const cid = await requireCompanyId();
    return companyRequest<TaxProfile | null>(`/api/v1/billing/customer/tax/profile?companyId=${cid}`);
  },

  async updateTaxProfile(payload: TaxProfileUpdatePayload): Promise<TaxProfile> {
    const cid = await requireCompanyId();
    return companyRequest<TaxProfile>(`/api/v1/billing/customer/tax/profile?companyId=${cid}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },

  async verifyTaxProfile(): Promise<TaxProfile> {
    const cid = await requireCompanyId();
    return companyRequest<TaxProfile>(`/api/v1/billing/customer/tax/verify?companyId=${cid}`, { method: 'POST' });
  },

  async getLedgerJournals(): Promise<LedgerJournalEntry[]> {
    const cid = await requireCompanyId();
    return unwrapList(await companyRequest<LedgerJournalEntry[]>(`/api/v1/companies/${cid}/ledger/journals`));
  },

  async getTransactions(): Promise<CustomerTransaction[]> {
    const cid = await requireCompanyId();
    return unwrapList(await companyRequest<CustomerTransaction[]>(`/api/v1/billing/customer/transactions?companyId=${cid}`));
  },
};
