import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { TenantQuotaItem } from '../types/system-admin-billing.types';

export const systemAdminQuotasApi = {
  async getTenantQuotas(): Promise<TenantQuotaItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/quotas', headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data || body;
        if (Array.isArray(list)) {
          return list.map((item: any, idx: number) => ({
            companyId: item.companyId || idx + 1,
            companyName: item.companyName || `Company #${item.companyId || idx + 1}`,
            planName: item.planName || 'Standard Tier',
            activeJobsUsed: Number(item.activeJobsUsed ?? item.jobsUsed ?? 0),
            activeJobsLimit: Number(item.activeJobsLimit ?? item.jobsLimit ?? 25),
            recruiterSeatsUsed: Number(item.recruiterSeatsUsed ?? item.seatsUsed ?? 0),
            recruiterSeatsLimit: Number(item.recruiterSeatsLimit ?? item.seatsLimit ?? 5),
            resumeViewsUsed: Number(item.resumeViewsUsed ?? item.viewsUsed ?? 0),
            resumeViewsLimit: Number(item.resumeViewsLimit ?? item.viewsLimit ?? 500),
            unlimitedJobs: Boolean(item.unlimitedJobs),
            unlimitedSeats: Boolean(item.unlimitedSeats),
            unlimitedViews: Boolean(item.unlimitedViews),
            updatedAt: item.updatedAt || new Date().toISOString(),
          }));
        }
      }
    } catch {
      // Return empty list
    }
    return [];
  },

  async adjustTenantQuota(companyId: number, adjustment: { resource: string; newLimit: number; reason: string }): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/super-admin/billing/entitlements/overrides', headers, {
      method: 'POST',
      body: JSON.stringify({
        billingAccountId: companyId,
        companyId,
        featureCode: adjustment.resource,
        numericLimit: adjustment.newLimit,
        reason: adjustment.reason,
      }),
    });
    return res?.json();
  },
};
