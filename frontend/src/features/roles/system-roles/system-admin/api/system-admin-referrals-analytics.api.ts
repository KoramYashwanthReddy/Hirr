import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { ReferralFunnelStage } from '../types/system-admin-referrals.types';

export const systemAdminReferralsAnalyticsApi = {
  async getFunnel(): Promise<ReferralFunnelStage[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/analytics/funnel', headers);
      if (res?.ok) {
        const body = await res.json();
        const d = body.data || body;
        const rawStages = Array.isArray(d) ? d : Array.isArray(d.stages) ? d.stages : [];
        if (rawStages.length > 0) {
          return rawStages.map((s: any) => ({
            stage: s.stageDisplayName || s.stageName || s.stage || 'Stage',
            count: Number(s.count ?? 0),
            conversionPct: Number(s.conversionRateFromTotal ?? s.conversionPct ?? 0),
          }));
        }
      }
    } catch {
      // return default funnel
    }
    return [
      { stage: 'Submitted', count: 0, conversionPct: 100 },
      { stage: 'Screening Passed', count: 0, conversionPct: 0 },
      { stage: 'Interviewing', count: 0, conversionPct: 0 },
      { stage: 'Offer Extended', count: 0, conversionPct: 0 },
      { stage: 'Offer Accepted & Hired', count: 0, conversionPct: 0 },
      { stage: 'Reward Disbursed', count: 0, conversionPct: 0 },
    ];
  },

  async getDistribution(): Promise<Record<string, number>> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/analytics/distribution', headers);
      if (res?.ok) {
        const body = await res.json();
        const d = body.data || body || {};
        const map: Record<string, number> = {};

        if (Array.isArray(d.statusBreakdown)) {
          d.statusBreakdown.forEach((item: any) => {
            const key = item.displayName || item.statusCode || 'Status';
            map[key] = Number(item.count ?? 0);
          });
          return map;
        }

        if (Array.isArray(d)) {
          d.forEach((item: any) => {
            const key = item.displayName || item.statusCode || item.name || 'Status';
            map[key] = Number(item.count ?? 0);
          });
          return map;
        }

        if (typeof d === 'object') {
          for (const [k, v] of Object.entries(d)) {
            if (typeof v === 'number') {
              map[k] = v;
            } else if (v && typeof v === 'object' && 'count' in (v as any)) {
              map[k] = Number((v as any).count ?? 0);
            }
          }
          return map;
        }
      }
    } catch {
      // empty
    }
    return {};
  },
};
