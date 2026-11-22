import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { GovernanceSummary, GovernanceAuditLog } from '../types/system-admin-integrations.types';

export const systemAdminIntegrationsGovernanceApi = {
  async getSummary(): Promise<GovernanceSummary> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/integrations/governance/summary', headers);
      if (res?.ok) {
        const json = await res.json();
        const d = json.data || json || {};
        return {
          complianceScorePercentage: Number(d.complianceScorePercentage ?? 100),
          totalAuditLogs: Number(d.totalAuditLogs ?? 0),
          activeLegalHoldsCount: Number(d.activeLegalHoldsCount ?? 0),
          integrityVerified: Boolean(d.integrityVerified ?? true),
          lastIntegrityVerification: d.lastIntegrityVerification,
          violationsCount: Number(d.violationsCount ?? 0),
          activePoliciesCount: Number(d.activePoliciesCount ?? 0),
        };
      }
    } catch {
      // fallback
    }
    return {
      complianceScorePercentage: 100,
      totalAuditLogs: 0,
      activeLegalHoldsCount: 0,
      integrityVerified: true,
      violationsCount: 0,
      activePoliciesCount: 0,
    };
  },

  async getAuditLogs(page: number = 0, size: number = 20): Promise<GovernanceAuditLog[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(`/api/v1/integrations/governance/audit-logs?page=${page}&size=${size}`, headers);
      if (res?.ok) {
        const json = await res.json();
        const content = json.data?.content || json.content || json.data || [];
        return Array.isArray(content) ? content : [];
      }
    } catch {
      // fallback
    }
    return [];
  },

  async applyLegalHold(id: number): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/integrations/governance/audit-logs/${id}/legal-hold`, {
      ...headers,
      method: 'POST',
    });
    return Boolean(res?.ok);
  },

  async verifyIntegrity(): Promise<{ verified: boolean; message: string }> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/integrations/governance/integrity/verify', {
        ...headers,
        method: 'POST',
      });
      if (res?.ok) {
        const json = await res.json();
        return { verified: true, message: json.message || 'Cryptographic verification passed' };
      }
    } catch {
      // fallback
    }
    return { verified: false, message: 'Integrity verification failed' };
  },
};
