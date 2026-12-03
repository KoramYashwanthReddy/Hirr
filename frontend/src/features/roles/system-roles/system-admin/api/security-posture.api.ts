import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  SecurityPostureSummary,
  SecurityFinding,
  SecurityAuditEvent,
} from '../types/system-admin-security.types';

export const securityPostureApi = {
  getPosture: async (): Promise<SecurityPostureSummary> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/support/security/posture', headers);
    if (!res || !res.ok) throw new Error('Failed to load posture');
    const json = await res.json();
    return json?.data || json;
  },

  listFindings: async (status?: string, severity?: string): Promise<SecurityFinding[]> => {
    const headers = await ensureAdminAuthHeaders();
    const params = new URLSearchParams();
    if (status) params.append('status', status);
    if (severity) params.append('severity', severity);
    const qs = params.toString() ? `?${params.toString()}` : '';
    const res = await adminFetch(`/api/v1/support/security/findings${qs}`, headers);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return json?.data || json || [];
  },

  verifyFinding: async (findingId: string, notes?: string): Promise<SecurityFinding> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/support/security/findings/${encodeURIComponent(findingId)}/verify`, headers, {
      method: 'POST',
      body: JSON.stringify({ verificationNotes: notes || 'Verified via Security Console' }),
    });
    if (!res || !res.ok) throw new Error('Verification failed');
    const json = await res.json();
    return json?.data || json;
  },

  listAuditEvents: async (page = 0, size = 20): Promise<SecurityAuditEvent[]> => {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/support/security/events?page=${page}&size=${size}`, headers);
    if (!res || !res.ok) return [];
    const json = await res.json();
    return json?.data || json || [];
  },
};
