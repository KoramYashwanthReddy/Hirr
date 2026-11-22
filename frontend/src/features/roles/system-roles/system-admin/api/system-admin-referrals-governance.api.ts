import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  ReferralPolicyItem,
  ReferralInvestigationItem,
  ReferralKillSwitchState,
  DualControlApprovalItem,
} from '../types/system-admin-referrals.types';

export const systemAdminReferralsGovernanceApi = {
  async getPolicies(): Promise<ReferralPolicyItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/policies', headers);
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

  async publishPolicy(policyKey: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/superadmin/referrals/policies/${policyKey}/publish`, headers, {
        method: 'POST',
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },

  async getInvestigations(): Promise<ReferralInvestigationItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/investigations/cases', headers);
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

  async runRiskSweep(): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/investigations/cases/detect-risks', headers, {
        method: 'POST',
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },

  async recordCaseDecision(caseReference: string, decision: string, justification?: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/superadmin/referrals/investigations/cases/${caseReference}/decisions`, headers, {
        method: 'POST',
        body: JSON.stringify({ decision, justification: justification || 'Reviewed by Admin' }),
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },

  async getKillSwitch(): Promise<ReferralKillSwitchState> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/kill-switch/status', headers);
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // default
    }
    return { globalKillSwitchActive: false, payoutFreezeActive: false, campaignCreationBlocked: false };
  },

  async activateKillSwitch(payload: { scope: string; reason: string }): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/referrals/kill-switch/activate', headers, {
        method: 'POST',
        body: JSON.stringify(payload),
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },

  async deactivateKillSwitch(controlId: string | number): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/superadmin/referrals/kill-switch/controls/${controlId}/deactivate`, headers, {
        method: 'POST',
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },

  async getDualControl(): Promise<DualControlApprovalItem[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/governance/dual-control/requests', headers);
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

  async actOnDualControl(id: string, approve: boolean, notes?: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const action = approve ? 'approve' : 'reject';
      const res = await adminFetch(`/api/v1/superadmin/governance/dual-control/requests/${id}/${action}`, headers, {
        method: 'POST',
        body: JSON.stringify({ decisionNotes: notes || '' }),
      });
      return res?.ok || false;
    } catch {
      return false;
    }
  },
};
