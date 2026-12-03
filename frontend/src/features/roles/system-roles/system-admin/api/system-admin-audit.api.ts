import {
  AuditLogItem,
  AuditLogStats,
  AuditVerificationResult,
  AuditLogsResponse,
} from '../types/system-admin.types';
import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';

export const systemAdminAuditApi = {
  async getAuditLogs(params: {
    page?: number;
    size?: number;
    query?: string;
    action?: string;
    type?: string;
    actor?: string;
  } = {}): Promise<AuditLogsResponse> {
    const page = params.page ?? 0;
    const size = params.size ?? 20;
    const q = params.query ? encodeURIComponent(params.query) : '';
    const act = params.action && params.action !== 'ALL' ? encodeURIComponent(params.action) : '';
    const typ = params.type && params.type !== 'ALL' ? encodeURIComponent(params.type) : '';
    const actor = params.actor ? encodeURIComponent(params.actor) : '';

    const url = `/api/v1/system-roles/audit-logs?page=${page}&size=${size}${q ? `&query=${q}` : ''}${act ? `&action=${act}` : ''}${typ ? `&type=${typ}` : ''}${actor ? `&actor=${actor}` : ''}`;

    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(url, h);
      if (res?.ok) {
        const body = await res.json();
        const p = body.data;
        if (p) {
          return {
            content: p.content || [],
            totalElements: p.totalElements ?? (p.content?.length || 0),
            totalPages: p.totalPages ?? 1,
            page: p.page ?? page,
            size: p.size ?? size,
          };
        }
      }
    } catch {}
    return { content: [], totalElements: 0, totalPages: 1, page: 0, size };
  },

  async getAuditLogStats(): Promise<AuditLogStats> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch('/api/v1/system-roles/audit-logs/stats', h);
      if (res?.ok) {
        const body = await res.json();
        if (body.data) return body.data;
      }
    } catch {}
    return { totalLogs: 0, securityEvents: 0, adminActions: 0, criticalEvents: 0 };
  },

  async verifyAuditIntegrity(): Promise<AuditVerificationResult | null> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch('/api/v1/audit/integrity/verify', h, {
        method: 'POST',
        body: JSON.stringify({ partitionKey: 'GLOBAL' }),
      });
      if (res?.ok) {
        const body = await res.json();
        return body.data || null;
      }
    } catch {}
    return null;
  },

  async deleteAuditLog(id: number): Promise<boolean> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/audit-logs/${id}`, h, {
        method: 'DELETE',
      });
      return res?.ok ?? false;
    } catch {
      return false;
    }
  },
};
