import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { DunningMetrics, DunningCaseItem } from '../types/system-admin-billing.types';
import { EMPTY_DUNNING_METRICS } from '../data/system-admin-billing.data';

export const systemAdminDunningApi = {
  async getDunningMetrics(): Promise<DunningMetrics> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/dunning/metrics', headers);
      if (res?.ok) {
        const body = await res.json();
        const d = body.data || body;
        return {
          activeCases: Number(d.activeCases || 0),
          casesInGracePeriod: Number(d.casesInGracePeriod || 0),
          casesPastDue: Number(d.casesPastDue || 0),
          recoveredRevenue: Number(d.recoveredRevenue || 0),
          recoveryRatePercent: Number(d.recoveryRatePercent || 0),
          currency: d.currency || 'INR',
        };
      }
    } catch {
      // empty metrics
    }
    return EMPTY_DUNNING_METRICS;
  },

  async getDunningCases(): Promise<DunningCaseItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/operations/recovery-cases', headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data || body;
        const arr = Array.isArray(list) ? list : list.content || [];
        return arr.map((item: any) => ({
          id: item.id,
          subscriptionId: item.subscriptionId,
          customerName: item.customerName || item.companyName || 'Tenant',
          customerEmail: item.customerEmail || '',
          overdueAmount: Number(item.overdueAmount || item.amount || 0),
          currency: item.currency || 'INR',
          failedAttempts: Number(item.failedAttempts || 0),
          maxAttempts: Number(item.maxAttempts || 4),
          status: item.status || 'IN_GRACE_PERIOD',
          lastAttemptAt: item.lastAttemptAt,
          nextRetryAt: item.nextRetryAt,
          gracePeriodExpiresAt: item.gracePeriodExpiresAt,
        }));
      }
    } catch {
      // empty list
    }
    return [];
  },

  async retryDunningCase(caseId: number): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/dunning/cases/${caseId}/retry`, headers, {
      method: 'POST',
    });
    return res?.json();
  },

  async rescheduleDunningCase(caseId: number, retryDate: string, reason?: string): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/dunning/cases/${caseId}/reschedule`, headers, {
      method: 'POST',
      body: JSON.stringify({ newRetryAt: retryDate, reason }),
    });
    return res?.json();
  },

  async closeDunningCase(caseId: number, reason: string): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/dunning/cases/${caseId}/close`, headers, {
      method: 'POST',
      body: JSON.stringify({ reason }),
    });
    return res?.json();
  },

  async triggerDunningSweep(): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/system-roles/billing/dunning/trigger-job', headers, {
      method: 'POST',
    });
    return res?.json();
  },
};
