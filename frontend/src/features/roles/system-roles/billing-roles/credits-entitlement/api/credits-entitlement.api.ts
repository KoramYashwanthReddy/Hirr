import { ensureAdminAuthHeaders, adminFetch } from '../../../system-admin/api/system-admin.api';
import { CreditsEntitlementMetrics, EnterpriseCreditPoolItem } from '../types/credits-entitlement.types';
import { DEFAULT_CREDITS_ENTITLEMENT_METRICS } from '../data/credits-entitlement.data';

type JsonRecord = Record<string, unknown>;

export const creditsEntitlementApi = {
  fetchMetrics: async (): Promise<CreditsEntitlementMetrics> => {
    const headers = await ensureAdminAuthHeaders();
    try {
      const [entRes, quotaRes] = await Promise.all([
        adminFetch('/api/super-admin/billing/entitlements/metrics', headers),
        adminFetch('/api/super-admin/billing/quotas', headers),
      ]);
      const ent = entRes?.ok ? ((await entRes.json())?.data as JsonRecord) ?? {} : {};
      const quotaRaw = quotaRes?.ok ? (await quotaRes.json())?.data : null;
      const quotaList = Array.isArray((quotaRaw as JsonRecord)?.content)
        ? ((quotaRaw as JsonRecord).content as JsonRecord[])
        : Array.isArray(quotaRaw) ? (quotaRaw as JsonRecord[]) : [];

      const pools: EnterpriseCreditPoolItem[] = quotaList.length > 0
        ? quotaList.slice(0, 20).map((q, idx) => {
            const allocated = Number(q.limitValue ?? q.allocated ?? 100);
            const consumed = Number(q.usedValue ?? q.consumed ?? 0);
            const remaining = Math.max(0, allocated - consumed);
            const ratio = allocated > 0 ? consumed / allocated : 0;
            return {
              id: String(q.id ?? q.companyId ?? idx),
              companyName: String(q.companyName ?? `Company #${q.companyId ?? idx + 1}`),
              planTier: String(q.planName ?? q.metricKey ?? 'ENTERPRISE'),
              allocatedCredits: allocated,
              consumedCredits: consumed,
              remainingCredits: remaining,
              status: ratio >= 1 ? 'exhausted' : ratio >= 0.8 ? 'warning' : 'active',
            };
          })
        : DEFAULT_CREDITS_ENTITLEMENT_METRICS.pools;

      return {
        totalCirculatingCredits: Number(ent.totalCirculatingCredits ?? DEFAULT_CREDITS_ENTITLEMENT_METRICS.totalCirculatingCredits),
        escrowHeldCredits: Number(ent.escrowHeldCredits ?? DEFAULT_CREDITS_ENTITLEMENT_METRICS.escrowHeldCredits),
        allocatedEnterprisePools: Number(ent.allocatedPools ?? pools.length),
        monthlyBurnRate: Number(ent.monthlyBurnRate ?? DEFAULT_CREDITS_ENTITLEMENT_METRICS.monthlyBurnRate),
        pools,
        escrows: DEFAULT_CREDITS_ENTITLEMENT_METRICS.escrows,
      };
    } catch {
      return DEFAULT_CREDITS_ENTITLEMENT_METRICS;
    }
  },
  grantCredits: async (companyId: string, credits: number, reason: string): Promise<boolean> => {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/super-admin/billing/ledger/adjustments', headers, {
        method: 'POST',
        body: JSON.stringify({ companyId: Number(companyId) || companyId, amount: credits, type: 'CREDIT_GRANT', reason }),
      });
      return Boolean(res?.ok);
    } catch {
      return false;
    }
  },
};
