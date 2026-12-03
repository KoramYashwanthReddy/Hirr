import {
  CompanyVerificationItem,
  VerificationEventItem,
  VerificationQueueResponse,
} from '../types/system-admin.types';
import {
  VerificationWorkflowCaseItem,
  VerificationWorkflowStageItem,
} from '../types/verification-stages.types';
import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';

export const systemAdminVerificationsApi = {
  async getVerificationQueue(params: {
    page?: number;
    size?: number;
    search?: string;
    status?: string;
    riskLevel?: string;
  } = {}): Promise<VerificationQueueResponse> {
    const page = params.page ?? 0;
    const size = params.size ?? 12;
    const q = params.search ? encodeURIComponent(params.search) : '';
    const s = params.status && params.status !== 'ALL' ? encodeURIComponent(params.status) : '';
    const r = params.riskLevel && params.riskLevel !== 'ALL' ? encodeURIComponent(params.riskLevel) : '';
    const url = `/api/v1/system-roles/verifications?page=${page}&size=${size}${q ? `&search=${q}` : ''}${s ? `&status=${s}` : ''}${r ? `&riskLevel=${r}` : ''}`;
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

  async getVerificationDetails(companyId: number | string): Promise<CompanyVerificationItem | null> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/verifications/${companyId}`, h);
      if (res?.ok) {
        const body = await res.json();
        return body.data || null;
      }
    } catch {}
    return null;
  },

  async handleReviewAction(
    companyId: number | string,
    data: { action: string; reason?: string; internalNotes?: string; requestedInformationItems?: string[] }
  ): Promise<CompanyVerificationItem | null> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/verifications/${companyId}/action`, h, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(data),
      });
      if (res?.ok) {
        const body = await res.json();
        return body.data || null;
      }
    } catch {}
    return null;
  },

  async getVerificationEvents(companyId: number | string): Promise<VerificationEventItem[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/verifications/${companyId}/events`, h);
      if (res?.ok) {
        const body = await res.json();
        return Array.isArray(body.data) ? body.data : [];
      }
    } catch {}
    return [];
  },

  async approveFullVerification(caseOrCompanyId: number | string, notes?: string): Promise<any> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/admin/verifications/${caseOrCompanyId}/approve`, h, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ notes: notes || 'Commercial enterprise license granted' }),
      });
      if (res?.ok) {
        return await res.json();
      }
    } catch {}
    return null;
  },

  async getVerificationWorkflow(companyId: number | string): Promise<VerificationWorkflowCaseItem | null> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/verifications/${companyId}/workflow`, h);
      if (res?.ok) {
        const body = await res.json();
        return body.data || null;
      }
    } catch {}
    return null;
  },

  async reviewWorkflowStage(
    stageKey: string,
    caseId: number | string,
    data: { decision: string; notes?: string; reason?: string; requestedFields?: string[] }
  ): Promise<VerificationWorkflowStageItem | null> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/verifications/cases/${caseId}/stages/${stageKey}/review`, h, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(data),
      });
      if (res?.ok) {
        const body = await res.json();
        return body.data || null;
      }
    } catch {}
    return null;
  },
};
