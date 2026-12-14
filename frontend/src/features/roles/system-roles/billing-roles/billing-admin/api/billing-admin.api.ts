import { ensureAdminAuthHeaders, adminFetch } from '../../../system-admin/api/system-admin.api';
import { BillingAdminMetrics, GatewayConfiguration, SubscriptionTierItem } from '../types/billing-admin.types';
import { DEFAULT_BILLING_ADMIN_METRICS } from '../data/billing-admin.data';

type JsonRecord = Record<string, unknown>;

async function fetchJson(path: string, headers: Record<string, string>): Promise<JsonRecord | unknown[] | null> {
  try {
    const res = await adminFetch(path, headers);
    if (!res?.ok) return null;
    const body = (await res.json()) as { data?: JsonRecord | unknown[] };
    return body?.data ?? (body as JsonRecord);
  } catch {
    return null;
  }
}

function mapGateways(raw: unknown): GatewayConfiguration[] {
  if (!Array.isArray(raw) || raw.length === 0) return DEFAULT_BILLING_ADMIN_METRICS.gateways;
  return raw.map((item, idx) => {
    const g = item as JsonRecord;
    return {
      id: String(g.id ?? g.code ?? `gw-${idx}`),
      gatewayName: String(g.name ?? g.gatewayName ?? g.provider ?? 'Payment Gateway'),
      isPrimary: Boolean(g.isPrimary ?? g.primary ?? idx === 0),
      webhookLatencyMs: Number(g.webhookLatencyMs ?? g.latencyMs ?? 120),
      successRatePct: Number(g.successRatePct ?? g.successRate ?? 99.5),
      status: String(g.status ?? 'OPERATIONAL').toUpperCase() === 'DEGRADED' ? 'DEGRADED' : 'OPERATIONAL',
    };
  });
}

function mapTiers(raw: unknown): SubscriptionTierItem[] {
  if (!Array.isArray(raw) || raw.length === 0) return DEFAULT_BILLING_ADMIN_METRICS.subscriptionTiers;
  return raw.map((item, idx) => {
    const p = item as JsonRecord;
    return {
      id: String(p.id ?? p.code ?? `plan-${idx}`),
      name: String(p.name ?? p.planName ?? 'Plan'),
      monthlyPrice: Number(p.monthlyPrice ?? p.priceMonthly ?? p.price ?? 0),
      activeSubscribers: Number(p.activeSubscribers ?? p.subscriberCount ?? 0),
      jobPostLimit: Number(p.jobPostLimit ?? p.maxJobPosts ?? 0),
      candidateSearchLimit: Number(p.candidateSearchLimit ?? p.maxCandidateSearches ?? 0),
      status: String(p.status ?? 'ACTIVE').toUpperCase() === 'SUNSET' ? 'SUNSET' : 'ACTIVE',
    };
  });
}

export const billingAdminApi = {
  fetchMetrics: async (): Promise<BillingAdminMetrics> => {
    const headers = await ensureAdminAuthHeaders();
    const [statsRaw, gatewaysRaw, plansRaw, dunningRaw] = await Promise.all([
      fetchJson('/api/super-admin/billing/overview/stats', headers),
      fetchJson('/api/super-admin/billing/payment-providers', headers),
      fetchJson('/api/super-admin/billing/plans', headers),
      fetchJson('/api/super-admin/billing/recovery/metrics', headers),
    ]);
    const stats = (statsRaw && !Array.isArray(statsRaw) ? statsRaw : {}) as JsonRecord;
    const dunning = (dunningRaw && !Array.isArray(dunningRaw) ? dunningRaw : {}) as JsonRecord;
    const mrrNum = Number(stats.mrr ?? stats.currentMrr ?? stats.totalRevenue ?? 0);
    return {
      mrrFormatted: mrrNum > 0 ? `₹${mrrNum.toLocaleString('en-IN')}` : DEFAULT_BILLING_ADMIN_METRICS.mrrFormatted,
      activeSubscribersCount: Number(stats.activeSubscriptions ?? stats.activePayingSubscriptions ?? DEFAULT_BILLING_ADMIN_METRICS.activeSubscribersCount),
      failedDunningRatePct: Number(dunning.failureRatePercent ?? stats.dunningFailureRate ?? DEFAULT_BILLING_ADMIN_METRICS.failedDunningRatePct),
      gateways: mapGateways(gatewaysRaw),
      subscriptionTiers: mapTiers(plansRaw),
    };
  },
  syncGateway: async (gatewayId: string): Promise<{ success: boolean; message: string }> => {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/super-admin/billing/payment-providers/razorpay/sync', headers, {
        method: 'POST',
        body: JSON.stringify({ gatewayId }),
      });
      if (res?.ok) {
        const body = (await res.json().catch(() => null)) as { message?: string } | null;
        return { success: true, message: body?.message || `Gateway ${gatewayId} webhooks synced successfully.` };
      }
      return { success: false, message: `Gateway ${gatewayId} sync returned HTTP ${res?.status ?? 'error'}.` };
    } catch {
      return { success: false, message: `Unable to reach gateway sync endpoint for ${gatewayId}.` };
    }
  },
};
