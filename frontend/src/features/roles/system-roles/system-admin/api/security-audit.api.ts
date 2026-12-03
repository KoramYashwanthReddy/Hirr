import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  AuditSummary,
  AuditEventItem,
} from '../types/system-admin-security.types';

export const securityAuditApi = {
  getSummary: async (): Promise<AuditSummary> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/audit/summary', headers);
    if (!res || !res.ok) throw new Error('Failed to load audit summary');
    const json = await res.json();
    return json?.data || json;
  },

  listAuditEvents: async (page = 0, size = 20): Promise<AuditEventItem[]> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/audit/events?page=${page}&size=${size}`, headers);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return json?.data || json || [];
  },

  verifyChainIntegrity: async () => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/audit/integrity/verify', headers, {
      method: 'POST',
      body: JSON.stringify({}),
    });
    if (!res || !res.ok) throw new Error('Integrity verification failed');
    const json = await res.json();
    return json?.data || json;
  },

  listEvidenceVault: async () => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/audit/evidence', headers);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return json?.data || json || [];
  },

  listLegalHolds: async () => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/audit/legal-holds', headers);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return json?.data || json || [];
  },
};
