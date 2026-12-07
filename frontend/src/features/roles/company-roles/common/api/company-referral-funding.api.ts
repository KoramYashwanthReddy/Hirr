import { companyRequest, resolveActiveCompanyId } from './company-api.client';
import {
  CampaignBudget,
  CampaignBudgetAllocation,
  FundingAccount,
  FundingTransaction,
  ReferralCampaignSummary,
  ReferralFinancialLimits,
} from '../types/company-referral-finance.types';

export function unwrapPage<T>(res: T[] | { content?: T[]; items?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  return [];
}

async function requireCompanyId(): Promise<string> {
  const companyId = await resolveActiveCompanyId();
  if (!companyId) throw new Error('Active company context is required.');
  return encodeURIComponent(companyId);
}

export const companyReferralFundingApi = {
  async getFundingAccount(currency?: string): Promise<FundingAccount> {
    const cid = await requireCompanyId();
    const qs = currency ? `?currency=${encodeURIComponent(currency)}` : '';
    return companyRequest<FundingAccount>(`/api/v1/companies/${cid}/referral-funding/account${qs}`);
  },
  async getTransactions(status?: string): Promise<FundingTransaction[]> {
    const cid = await requireCompanyId();
    const qs = status ? `?status=${encodeURIComponent(status)}` : '';
    return unwrapPage(await companyRequest<FundingTransaction[] | { content?: FundingTransaction[] }>(
      `/api/v1/companies/${cid}/referral-funding/transactions${qs}`,
    ));
  },
  async initiateFunding(payload: { amount: number; currency?: string; fundingMethod?: string; notes?: string; isSimulation?: boolean }): Promise<FundingTransaction> {
    const cid = await requireCompanyId();
    return companyRequest<FundingTransaction>(`/api/v1/companies/${cid}/referral-funding/transactions`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  async confirmFunding(txRef: string, gatewayPaymentId: string, verificationNotes?: string): Promise<FundingTransaction> {
    const cid = await requireCompanyId();
    return companyRequest<FundingTransaction>(`/api/v1/companies/${cid}/referral-funding/transactions/${encodeURIComponent(txRef)}/confirm`, {
      method: 'POST',
      body: JSON.stringify({ gatewayPaymentId, verificationNotes }),
    });
  },
  async cancelFunding(txRef: string, reason?: string): Promise<FundingTransaction> {
    const cid = await requireCompanyId();
    return companyRequest<FundingTransaction>(`/api/v1/companies/${cid}/referral-funding/transactions/${encodeURIComponent(txRef)}/cancel`, {
      method: 'POST',
      body: JSON.stringify({ reason }),
    });
  },
  async listCampaigns(): Promise<ReferralCampaignSummary[]> {
    const cid = await requireCompanyId();
    return unwrapPage(await companyRequest<ReferralCampaignSummary[] | { content?: ReferralCampaignSummary[] }>(
      `/api/v1/referrals/campaigns?companyId=${cid}&size=50`,
    ));
  },
  async getCampaignBudget(campaignId: number): Promise<CampaignBudget> {
    const cid = await requireCompanyId();
    return companyRequest<CampaignBudget>(`/api/v1/companies/${cid}/referral-campaigns/${campaignId}/budget`);
  },
  async getCampaignAllocations(campaignId: number): Promise<CampaignBudgetAllocation[]> {
    const cid = await requireCompanyId();
    return unwrapPage(await companyRequest<CampaignBudgetAllocation[] | { content?: CampaignBudgetAllocation[] }>(
      `/api/v1/companies/${cid}/referral-campaigns/${campaignId}/budget/allocations`,
    ));
  },
  async allocateCampaignBudget(campaignId: number, payload: { amount: number; currency?: string; notes?: string }): Promise<CampaignBudgetAllocation> {
    const cid = await requireCompanyId();
    return companyRequest<CampaignBudgetAllocation>(`/api/v1/companies/${cid}/referral-campaigns/${campaignId}/budget/allocations`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  async getFinancialLimits(): Promise<ReferralFinancialLimits> {
    const cid = await requireCompanyId();
    return companyRequest<ReferralFinancialLimits>(`/api/v1/companies/${cid}/financial-limits`);
  },
  async configureFinancialLimits(payload: { currency: string; maxMonthlySpend?: number; maxIndividualReservation?: number; maxOutstandingReservationsAmount?: number }): Promise<ReferralFinancialLimits> {
    const cid = await requireCompanyId();
    return companyRequest<ReferralFinancialLimits>(`/api/v1/companies/${cid}/financial-limits`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },
  async setFinancialLock(locked: boolean, reason: string): Promise<ReferralFinancialLimits> {
    const cid = await requireCompanyId();
    return companyRequest<ReferralFinancialLimits>(`/api/v1/companies/${cid}/financial-limits/lock`, {
      method: 'POST',
      body: JSON.stringify({ locked, reason }),
    });
  },
};
