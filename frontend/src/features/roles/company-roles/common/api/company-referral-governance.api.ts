import { companyRequest, resolveActiveCompanyId } from './company-api.client';
import { unwrapPage } from './company-referral-funding.api';
import {
  BountyPolicy,
  EscrowAllocation,
  PendingPayable,
  RewardDistribution,
} from '../types/company-referral-finance.types';
import {
  BudgetDiscrepancy,
  BudgetRecoveryRecord,
  ReconciliationRun,
  ReconciliationSummary,
  RecoverableBudget,
} from '../types/company-referral-governance.types';

async function requireCompanyId(): Promise<string> {
  const companyId = await resolveActiveCompanyId();
  if (!companyId) throw new Error('Active company context is required.');
  return encodeURIComponent(companyId);
}

export const companyReferralGovernanceApi = {
  async listBountyPolicies(campaignId: number): Promise<BountyPolicy[]> {
    const cid = await requireCompanyId();
    return unwrapPage(await companyRequest<BountyPolicy[] | { content?: BountyPolicy[] }>(
      `/api/v1/companies/${cid}/referral-campaigns/${campaignId}/bounty-policies`,
    ));
  },
  async createBountyPolicy(campaignId: number, payload: { name: string; description?: string; bountyType: string; currency?: string; fixedBountyAmount?: number; maxBountyCap?: number; accumulationRule?: string }): Promise<BountyPolicy> {
    const cid = await requireCompanyId();
    return companyRequest<BountyPolicy>(`/api/v1/companies/${cid}/referral-campaigns/${campaignId}/bounty-policies`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  async activateBountyPolicy(campaignId: number, policyId: number): Promise<BountyPolicy> {
    const cid = await requireCompanyId();
    return companyRequest<BountyPolicy>(`/api/v1/companies/${cid}/referral-campaigns/${campaignId}/bounty-policies/${policyId}/activate`, { method: 'POST' });
  },
  async retireBountyPolicy(campaignId: number, policyId: number): Promise<BountyPolicy> {
    const cid = await requireCompanyId();
    return companyRequest<BountyPolicy>(`/api/v1/companies/${cid}/referral-campaigns/${campaignId}/bounty-policies/${policyId}/retire`, { method: 'POST' });
  },
  async getEscrowAllocations(campaignId?: number): Promise<EscrowAllocation[]> {
    const cid = await requireCompanyId();
    const qs = campaignId ? `?campaignId=${campaignId}` : '';
    return unwrapPage(await companyRequest<EscrowAllocation[] | { content?: EscrowAllocation[] }>(
      `/api/v1/companies/${cid}/referral/escrow/allocations${qs}`,
    ));
  },
  async getPendingPayables(campaignId?: number): Promise<PendingPayable[]> {
    const cid = await requireCompanyId();
    const qs = campaignId ? `?campaignId=${campaignId}` : '';
    return unwrapPage(await companyRequest<PendingPayable[] | { content?: PendingPayable[] }>(
      `/api/v1/companies/${cid}/referral/escrow/payables${qs}`,
    ));
  },
  async getRewardDistributions(campaignId: number): Promise<RewardDistribution[]> {
    const cid = await requireCompanyId();
    return unwrapPage(await companyRequest<RewardDistribution[] | { content?: RewardDistribution[] }>(
      `/api/v1/referral/companies/${cid}/referral-campaigns/${campaignId}/reward-distributions`,
    ));
  },
  async getReconciliationSummary(): Promise<ReconciliationSummary> {
    const cid = await requireCompanyId();
    return companyRequest<ReconciliationSummary>(`/api/v1/companies/${cid}/referral-budget/reconciliation-summary`);
  },
  async getReconciliationRuns(): Promise<ReconciliationRun[]> {
    const cid = await requireCompanyId();
    return unwrapPage(await companyRequest<ReconciliationRun[] | { content?: ReconciliationRun[] }>(
      `/api/v1/companies/${cid}/referral-budget/reconciliation-runs`,
    ));
  },
  async initiateReconciliation(): Promise<ReconciliationRun> {
    const cid = await requireCompanyId();
    return companyRequest<ReconciliationRun>(`/api/v1/companies/${cid}/referral-budget/reconciliation-runs`, {
      method: 'POST',
      body: JSON.stringify({}),
    });
  },
  async getDiscrepancies(status?: string): Promise<BudgetDiscrepancy[]> {
    const cid = await requireCompanyId();
    const qs = status ? `?status=${encodeURIComponent(status)}` : '';
    return unwrapPage(await companyRequest<BudgetDiscrepancy[] | { content?: BudgetDiscrepancy[] }>(
      `/api/v1/companies/${cid}/referral-budget/discrepancies${qs}`,
    ));
  },
  async updateDiscrepancyStatus(discrepancyId: number, status: string, resolutionReason?: string): Promise<BudgetDiscrepancy> {
    const cid = await requireCompanyId();
    return companyRequest<BudgetDiscrepancy>(`/api/v1/companies/${cid}/referral-budget/discrepancies/${discrepancyId}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status, resolutionReason }),
    });
  },
  async getRecoverableBudget(campaignId: number): Promise<RecoverableBudget> {
    const cid = await requireCompanyId();
    return companyRequest<RecoverableBudget>(`/api/v1/companies/${cid}/referral-campaigns/${campaignId}/recoverable-budget`);
  },
  async getBudgetRecoveries(campaignId: number): Promise<BudgetRecoveryRecord[]> {
    const cid = await requireCompanyId();
    return unwrapPage(await companyRequest<BudgetRecoveryRecord[] | { content?: BudgetRecoveryRecord[] }>(
      `/api/v1/companies/${cid}/referral-campaigns/${campaignId}/budget-recoveries`,
    ));
  },
  async recoverUnusedBudget(campaignId: number, payload: { amount?: number; notes?: string }): Promise<BudgetRecoveryRecord> {
    const cid = await requireCompanyId();
    return companyRequest<BudgetRecoveryRecord>(`/api/v1/companies/${cid}/referral-campaigns/${campaignId}/budget-recovery`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  async suspendCampaign(campaignId: number, reasonCode: string, reason: string): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest(`/api/v1/companies/${cid}/referral-campaigns/${campaignId}/suspend`, {
      method: 'POST',
      body: JSON.stringify({ reasonCode, reason }),
    });
  },
  async resumeCampaign(campaignId: number): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest(`/api/v1/companies/${cid}/referral-campaigns/${campaignId}/resume`, {
      method: 'POST',
      body: JSON.stringify({}),
    });
  },
  async cancelCampaign(campaignId: number, reasonCode: string, reason: string): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest(`/api/v1/companies/${cid}/referral-campaigns/${campaignId}/cancel`, {
      method: 'POST',
      body: JSON.stringify({ reasonCode, reason, releaseUncommittedReservations: true }),
    });
  },
};
