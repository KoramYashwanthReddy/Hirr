import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';

export interface RevenueAnalyticsSummary {
  currency: string;
  currentMrr: number;
  currentArr: number;
  newMrr: number;
  expansionMrr: number;
  contractionMrr: number;
  churnedMrr: number;
  netNewMrr: number;
  activePayingSubscriptions: number;
  arpa: number;
  mrrGrowthPercent: number;
}

export interface RetentionSummary {
  grossRetentionPercent: number;
  netDollarRetentionPercent: number;
  logoChurnPercent: number;
  upcomingRenewalsCount: number;
}

export interface BreakdownRow {
  label: string;
  mrr: number;
  count: number;
}

type JsonRecord = Record<string, unknown>;

export const systemAdminRevenueAnalyticsApi = {
  async fetchAnalytics(period = '30d'): Promise<{
    revenue: RevenueAnalyticsSummary;
    retention: RetentionSummary;
    byPlan: BreakdownRow[];
  }> {
    const headers = await ensureAdminAuthHeaders();
    const emptyRev: RevenueAnalyticsSummary = {
      currency: 'INR', currentMrr: 0, currentArr: 0, newMrr: 0, expansionMrr: 0,
      contractionMrr: 0, churnedMrr: 0, netNewMrr: 0, activePayingSubscriptions: 0,
      arpa: 0, mrrGrowthPercent: 0,
    };
    const emptyRet: RetentionSummary = {
      grossRetentionPercent: 0, netDollarRetentionPercent: 0, logoChurnPercent: 0, upcomingRenewalsCount: 0,
    };
    try {
      const [revRes, retRes, planRes] = await Promise.all([
        adminFetch(`/api/super-admin/billing/analytics/summary?period=${encodeURIComponent(period)}`, headers),
        adminFetch(`/api/super-admin/billing/retention/summary?period=${encodeURIComponent(period)}`, headers),
        adminFetch(`/api/super-admin/billing/analytics/by-plan?period=${encodeURIComponent(period)}`, headers),
      ]);
      const rev = revRes?.ok ? ((await revRes.json())?.data as JsonRecord) ?? {} : {};
      const ret = retRes?.ok ? ((await retRes.json())?.data as JsonRecord) ?? {} : {};
      const planRaw = planRes?.ok ? (await planRes.json())?.data : null;
      const planList = Array.isArray(planRaw) ? (planRaw as JsonRecord[]) : [];
      return {
        revenue: {
          currency: String(rev.currency ?? 'INR'),
          currentMrr: Number(rev.currentMrr ?? 0),
          currentArr: Number(rev.currentArr ?? 0),
          newMrr: Number(rev.newMrr ?? 0),
          expansionMrr: Number(rev.expansionMrr ?? 0),
          contractionMrr: Number(rev.contractionMrr ?? 0),
          churnedMrr: Number(rev.churnedMrr ?? 0),
          netNewMrr: Number(rev.netNewMrr ?? 0),
          activePayingSubscriptions: Number(rev.activePayingSubscriptions ?? 0),
          arpa: Number(rev.arpa ?? 0),
          mrrGrowthPercent: Number(rev.mrrGrowthPercent ?? 0),
        },
        retention: {
          grossRetentionPercent: Number(ret.grossRetentionPercent ?? 0),
          netDollarRetentionPercent: Number(ret.netDollarRetentionPercent ?? 0),
          logoChurnPercent: Number(ret.logoChurnPercent ?? 0),
          upcomingRenewalsCount: Number(ret.upcomingRenewalsCount ?? 0),
        },
        byPlan: planList.map((p, idx) => ({
          label: String(p.planName ?? p.segment ?? `Plan #${idx + 1}`),
          mrr: Number(p.mrr ?? p.revenue ?? 0),
          count: Number(p.subscriptions ?? p.count ?? 0),
        })),
      };
    } catch {
      return { revenue: emptyRev, retention: emptyRet, byPlan: [] };
    }
  },

  async generateSnapshot(): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/super-admin/billing/analytics/snapshots/generate', headers, { method: 'POST' });
      return Boolean(res?.ok);
    } catch {
      return false;
    }
  },
};
