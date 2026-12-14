import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';

export interface BillingOperationsOverview {
  activeSubscriptions: number;
  failedPayments: number;
  openRecoveryCases: number;
  pendingRefunds: number;
  openDiscrepancies: number;
  failedWebhooks: number;
}

export interface BackgroundJobItem {
  id: string;
  jobName: string;
  status: string;
  lastRunAt: string;
  processedCount: number;
}

type JsonRecord = Record<string, unknown>;

export const systemAdminBillingOpsApi = {
  async fetchOperations(): Promise<{ overview: BillingOperationsOverview; jobs: BackgroundJobItem[] }> {
    const headers = await ensureAdminAuthHeaders();
    const emptyOverview: BillingOperationsOverview = {
      activeSubscriptions: 0, failedPayments: 0, openRecoveryCases: 0,
      pendingRefunds: 0, openDiscrepancies: 0, failedWebhooks: 0,
    };
    try {
      const [ovRes, jobsRes] = await Promise.all([
        adminFetch('/api/super-admin/billing/operations/overview', headers),
        adminFetch('/api/super-admin/billing/operations/background-jobs', headers),
      ]);
      const ov = ovRes?.ok ? ((await ovRes.json())?.data as JsonRecord) ?? {} : {};
      const jobsRaw = jobsRes?.ok ? (await jobsRes.json())?.data : null;
      const jobsList = Array.isArray((jobsRaw as JsonRecord)?.content) ? ((jobsRaw as JsonRecord).content as JsonRecord[]) : Array.isArray(jobsRaw) ? (jobsRaw as JsonRecord[]) : [];
      return {
        overview: {
          activeSubscriptions: Number(ov.activeSubscriptions ?? 0),
          failedPayments: Number(ov.failedPayments ?? 0),
          openRecoveryCases: Number(ov.openRecoveryCases ?? 0),
          pendingRefunds: Number(ov.pendingRefunds ?? 0),
          openDiscrepancies: Number(ov.openDiscrepancies ?? 0),
          failedWebhooks: Number(ov.failedWebhooks ?? 0),
        },
        jobs: jobsList.map((j, idx) => ({
          id: String(j.id ?? j.jobName ?? idx),
          jobName: String(j.jobName ?? j.name ?? `Job #${idx + 1}`),
          status: String(j.status ?? 'IDLE').toUpperCase(),
          lastRunAt: String(j.lastRunAt ?? j.updatedAt ?? '').slice(0, 16).replace('T', ' ') || '—',
          processedCount: Number(j.processedCount ?? j.itemsProcessed ?? 0),
        })),
      };
    } catch {
      return { overview: emptyOverview, jobs: [] };
    }
  },

  async runAction(action: string): Promise<{ success: boolean; message: string }> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/super-admin/billing/operations/actions', headers, {
        method: 'POST',
        body: JSON.stringify({ action }),
      });
      if (res?.ok) return { success: true, message: `Operation ${action} dispatched.` };
      return { success: false, message: `Operation ${action} failed (HTTP ${res?.status ?? 'error'}).` };
    } catch {
      return { success: false, message: `Network error running ${action}.` };
    }
  },

  async flushBillingCache(): Promise<{ success: boolean; message: string }> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/super-admin/cache/flush?namespace=billing', headers, { method: 'POST' });
      if (res?.ok) return { success: true, message: 'Billing & entitlement cache flushed.' };
      return { success: false, message: `Cache flush returned HTTP ${res?.status ?? 'error'}.` };
    } catch {
      return { success: false, message: 'Unable to reach cache flush endpoint.' };
    }
  },
};
