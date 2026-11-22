import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  ReferralFinancialLedgerSummary,
  ReferralDisputeItem,
  ReferralAuditEventItem,
  FinancialReconciliationSummary,
  FinancialReconciliationRun,
} from '../types/system-admin-referrals.types';

export const systemAdminReferralsOperationsApi = {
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

  async getReconciliationSummary(): Promise<FinancialReconciliationSummary> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/financial/reconciliation/summary', headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // empty
    }
    return {
      reconciliationId: 'REC-NONE',
      status: 'BALANCED',
      totalCheckedRecords: 0,
      matchedAmount: 0,
      varianceAmount: 0,
      executedAt: new Date().toISOString(),
    };
  },

  async executeReconciliation(): Promise<FinancialReconciliationRun | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/financial/reconciliation/execute', headers, {
        method: 'POST',
      });
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // error
    }
    return null;
  },

  async getDisputes(): Promise<ReferralDisputeItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/disputes/queue', headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data?.content || body.data || body;
        if (Array.isArray(list)) return list;
      }
    } catch {
      // empty
    }
    return [];
  },

  async resolveDispute(disputeReference: string, outcome: string, notes?: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const endpoint = outcome === 'REJECTED' ? 'reject' : 'resolve';
      const res = await adminFetch(`/api/v1/superadmin/referrals/disputes/${disputeReference}/${endpoint}`, headers, {
        method: 'POST',
        body: JSON.stringify({ resolutionNotes: notes || 'Resolved by Super Admin' }),
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },

  async getAuditEvents(): Promise<ReferralAuditEventItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/audit/events', headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data?.content || body.data || body;
        if (Array.isArray(list)) return list;
      }
    } catch {
      // empty
    }
    return [];
  },

  async generateAuditReport(reportType: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/audit/reports/generate', headers, {
        method: 'POST',
        body: JSON.stringify({ reportType }),
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },
};
