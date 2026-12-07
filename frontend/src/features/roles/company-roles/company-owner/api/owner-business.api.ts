import { companyRequest, resolveActiveCompanyId } from '../../common/api/company-api.client';

export interface InvoiceRow {
  id: number | string;
  invoiceNumber?: string;
  totalAmount?: number;
  currency?: string;
  status?: string;
  createdAt?: string;
}

export interface GenericFinanceRow {
  id?: number | string;
  title?: string;
  name?: string;
  code?: string;
  amount?: number;
  balance?: number;
  currency?: string;
  status?: string;
  createdAt?: string;
  [key: string]: unknown;
}

function unwrapList<T>(res: T[] | { content?: T[]; items?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  return [];
}

export const ownerBusinessApi = {
  async getSubscription(): Promise<Record<string, unknown>> {
    const companyId = await resolveActiveCompanyId();
    if (!companyId) return {};
    return companyRequest<Record<string, unknown>>(`/api/v1/subscriptions/current?companyId=${encodeURIComponent(companyId)}`);
  },
  async getUsageQuotas(): Promise<Record<string, unknown>> {
    const companyId = await resolveActiveCompanyId();
    if (!companyId) return {};
    return companyRequest<Record<string, unknown>>(`/api/v1/billing/quotas?companyId=${encodeURIComponent(companyId)}`);
  },
  async getInvoices(): Promise<InvoiceRow[]> {
    const companyId = await resolveActiveCompanyId();
    if (!companyId) return [];
    return unwrapList(await companyRequest<InvoiceRow[] | { content?: InvoiceRow[] }>(
      `/api/v1/billing/invoices?companyId=${encodeURIComponent(companyId)}`
    ));
  },
  async getFinanceList(endpointSuffix: string): Promise<GenericFinanceRow[]> {
    const companyId = await resolveActiveCompanyId();
    if (!companyId) return [];
    const resolvedPath = endpointSuffix.startsWith('/api/')
      ? endpointSuffix.replace('{companyId}', encodeURIComponent(companyId))
      : `/api/v1/companies/${encodeURIComponent(companyId)}/${endpointSuffix}`;
    const res = await companyRequest<
      GenericFinanceRow | GenericFinanceRow[] | { content?: GenericFinanceRow[]; items?: GenericFinanceRow[] }
    >(resolvedPath);
    if (Array.isArray(res)) return res;
    if (res && ('content' in res || 'items' in res)) return unwrapList(res as { content?: GenericFinanceRow[]; items?: GenericFinanceRow[] });
    return res && typeof res === 'object' ? [res as GenericFinanceRow] : [];
  },
  async getBountyPolicies(): Promise<GenericFinanceRow[]> {
    const companyId = await resolveActiveCompanyId();
    if (!companyId) return [];
    return unwrapList(await companyRequest<GenericFinanceRow[] | { content?: GenericFinanceRow[] }>(
      `/api/v1/referral-credits-domain/reward-policies/company/${encodeURIComponent(companyId)}`
    ));
  },
};
