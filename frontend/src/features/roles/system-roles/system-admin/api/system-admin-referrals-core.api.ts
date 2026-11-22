import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  ReferralCommandCenterOverview,
  ReferralCampaignSummary,
  ReferralFinancialLedgerSummary,
} from '../types/system-admin-referrals.types';

export const systemAdminReferralsCoreApi = {
  async getOverview(preset: string = '30d'): Promise<ReferralCommandCenterOverview> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/superadmin/referrals/command-center/overview?preset=${preset}`, headers);
      if (res?.ok) {
        const body = await res.json();
        const d = body.data || body || {};
        const ref = d.referralMetrics || {};
        const fin = d.financialMetrics || {};
        const ops = d.operationalExceptions || {};
        return {
          totalReferrals: Number(d.totalReferrals ?? ref.totalReferrals ?? 0),
          periodReferrals: Number(d.periodReferrals ?? ref.periodReferrals ?? 0),
          inFlightReferrals: Number(d.inFlightReferrals ?? ref.activeInPipeline ?? 0),
          successfulHires: Number(d.successfulHires ?? ref.hiredCount ?? 0),
          conversionRate: Number(d.conversionRate ?? ref.conversionRatePercent ?? 0),
          totalPaidOut: Number(d.totalPaidOut ?? fin.totalCreditsIssued ?? 0),
          pendingPayoutLiability: Number(d.pendingPayoutLiability ?? fin.creditsReserved ?? 0),
          activeDisputes: Number(d.activeDisputes ?? ops.attributionConflicts ?? 0),
          activeFraudAlerts: Number(d.activeFraudAlerts ?? ops.activeQuarantines ?? 0),
          platformHealth: d.platformHealth ?? ops.systemHealth ?? 'HEALTHY',
          killSwitchActive: Boolean(d.killSwitchActive ?? false),
        };
      }
    } catch {
      // return default structure
    }
    return {
      totalReferrals: 0,
      periodReferrals: 0,
      inFlightReferrals: 0,
      successfulHires: 0,
      conversionRate: 0,
      totalPaidOut: 0,
      pendingPayoutLiability: 0,
      activeDisputes: 0,
      activeFraudAlerts: 0,
      platformHealth: 'HEALTHY',
      killSwitchActive: false,
    };
  },

  async getCampaigns(): Promise<ReferralCampaignSummary[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/command-center/campaigns-summary', headers);
      if (res?.ok) {
        const body = await res.json();
        const d = body.data || body || {};
        const rawList = Array.isArray(d) ? d : Array.isArray(d.topCampaigns) ? d.topCampaigns : [];
        return rawList.map((c: any) => ({
          id: c.id ?? c.campaignId ?? 0,
          name: c.name ?? c.campaignCode ?? 'Campaign',
          companyName: c.companyName ?? (c.companyId ? `Company #${c.companyId}` : 'Platform Wide'),
          totalBounty: Number(c.totalBounty ?? c.creditReward ?? 0),
          currency: c.currency ?? 'HC',
          activeReferrals: Number(c.activeReferrals ?? c.referralCount ?? 0),
          hires: Number(c.hires ?? 0),
          status: c.status ?? 'ACTIVE',
        }));
      }
    } catch {
      // empty
    }
    return [];
  },

  async getFinancialLedger(): Promise<ReferralFinancialLedgerSummary> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/financial/overview', headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // empty
    }
    return {
      escrowBalance: 0,
      totalAccruedLiability: 0,
      disbursedThisMonth: 0,
      pendingDisbursements: 0,
      disputedHoldAmount: 0,
      currency: 'INR',
      recentDisbursements: [],
    };
  },
};
