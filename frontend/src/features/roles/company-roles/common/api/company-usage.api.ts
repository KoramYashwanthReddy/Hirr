import { companyRequest, resolveActiveCompanyId } from './company-api.client';
import {
  EligibleSeatMember,
  FeatureAccessItem,
  QuotaSummary,
  SeatAllocation,
  SeatInventory,
  UsageDashboardSummary,
} from '../types/company-billing.types';

function unwrapList<T>(res: T[] | { content?: T[]; items?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  return [];
}

async function requireCompanyId(): Promise<string> {
  const cid = await resolveActiveCompanyId();
  if (!cid) throw { status: 400, message: 'No active company selected.' };
  return encodeURIComponent(cid);
}

export const companyUsageApi = {
  async getQuotaSummary(): Promise<QuotaSummary> {
    const cid = await requireCompanyId();
    return companyRequest<QuotaSummary>(`/api/v1/billing/quotas?companyId=${cid}`);
  },

  async getUsageDashboard(): Promise<UsageDashboardSummary> {
    const cid = await requireCompanyId();
    return companyRequest<UsageDashboardSummary>(`/api/v1/billing/usage-dashboard/summary?companyId=${cid}`);
  },

  async getFeatureAccess(): Promise<FeatureAccessItem[]> {
    const cid = await requireCompanyId();
    return unwrapList(await companyRequest<FeatureAccessItem[]>(`/api/v1/billing/usage-dashboard/features?companyId=${cid}`));
  },

  async getSeatInventory(): Promise<SeatInventory> {
    const cid = await requireCompanyId();
    return companyRequest<SeatInventory>(`/api/v1/billing/company/${cid}/seats/inventory`);
  },

  async getSeatAllocations(): Promise<SeatAllocation[]> {
    const cid = await requireCompanyId();
    return unwrapList(await companyRequest<SeatAllocation[]>(`/api/v1/billing/company/${cid}/seats/allocations`));
  },

  async getEligibleSeatMembers(): Promise<EligibleSeatMember[]> {
    const cid = await requireCompanyId();
    return unwrapList(await companyRequest<EligibleSeatMember[]>(`/api/v1/billing/company/${cid}/seats/eligible-members`));
  },

  async allocateSeat(memberId: number): Promise<SeatAllocation> {
    const cid = await requireCompanyId();
    return companyRequest<SeatAllocation>(`/api/v1/billing/company/${cid}/seats/allocate`, {
      method: 'POST',
      body: JSON.stringify({ memberId }),
    });
  },

  async releaseSeat(allocationId: number): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest<unknown>(`/api/v1/billing/company/${cid}/seats/allocations/${allocationId}/release`, {
      method: 'POST',
      body: '{}',
    });
  },
};
