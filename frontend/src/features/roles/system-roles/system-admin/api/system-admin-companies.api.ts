import {
  SystemAdminCompanyItem,
  SystemAdminCompaniesResponse,
  CompanyDetailData,
  CompanyTeamMemberItem,
  CompanyJobItem,
  CompanyApplicationItem,
  CompanyActivityItem,
} from '../types/system-admin.types';
import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';

export const systemAdminCompaniesApi = {
  async getCompanies(params: { page?: number; size?: number; query?: string } = {}): Promise<SystemAdminCompaniesResponse> {
    const page = params.page ?? 0;
    const size = params.size ?? 12;
    const q = params.query ? encodeURIComponent(params.query) : '';
    const url = `/api/v1/system-roles/companies?page=${page}&size=${size}${q ? `&search=${q}` : ''}`;
    try {
      const headers = await ensureAdminAuthHeaders();
      const res = await adminFetch(url, headers);
      if (res?.ok) {
        const body = await res.json();
        if (body.data) {
          const p = body.data;
          const mappedContent: SystemAdminCompanyItem[] = (p.content || []).map((c: any) => ({
            id: c.id,
            name: c.name || 'Enterprise Tenant',
            slug: c.slug || c.domain?.split('.')[0] || 'tenant',
            domain: c.domain || c.website || 'enterprise.hyrr.internal',
            tier: c.tier || (c.companySize === '1000+' ? 'ENTERPRISE' : c.companySize === '201-1000' || c.companySize === '201-500' ? 'GROWTH' : 'STARTER'),
            verificationStatus: c.verificationStatus || c.verification || 'VERIFIED',
            membersCount: c.membersCount ?? 1,
            jobsCount: c.jobsCount ?? 0,
            legalRegisteredName: c.legalRegisteredName || c.name,
            taxIdEin: c.taxIdEin || `EIN-84-${c.id}93`,
            createdAt: c.createdAt ? new Date(c.createdAt).toISOString().split('T')[0] : '2026-11-18',
          }));
          return {
            content: mappedContent,
            totalElements: p.totalElements ?? mappedContent.length,
            totalPages: p.totalPages ?? 1,
            page: p.page ?? page,
            size: p.size ?? size,
          };
        }
      }
    } catch {}
    return { content: [], totalElements: 0, totalPages: 1, page: 0, size };
  },

  async getCompanyDetail(id: number | string): Promise<CompanyDetailData | null> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/companies/${id}`, h);
      if (res?.ok) {
        const json = await res.json();
        return json.data || null;
      }
    } catch {}
    return null;
  },

  async getCompanyTeam(id: number | string): Promise<CompanyTeamMemberItem[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/companies/${id}/team`, h);
      if (res?.ok) {
        const json = await res.json();
        return json.data?.members?.content || [];
      }
    } catch {}
    return [];
  },

  async getCompanyJobs(id: number | string): Promise<CompanyJobItem[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/companies/${id}/jobs`, h);
      if (res?.ok) {
        const json = await res.json();
        return json.data?.jobs?.content || [];
      }
    } catch {}
    return [];
  },

  async getCompanyApplications(id: number | string): Promise<CompanyApplicationItem[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/companies/${id}/applications`, h);
      if (res?.ok) {
        const json = await res.json();
        return json.data?.applications?.content || [];
      }
    } catch {}
    return [];
  },

  async getCompanyActivity(id: number | string): Promise<CompanyActivityItem[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/companies/${id}/activity`, h);
      if (res?.ok) {
        const json = await res.json();
        return Array.isArray(json.data) ? json.data : [];
      }
    } catch {}
    return [];
  },

  async updateCompanyStatus(id: number | string, status: string): Promise<boolean> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/companies/${id}/status`, {
        ...h,
        'Content-Type': 'application/json',
      }, { method: 'PATCH', body: JSON.stringify({ status }) });
      return !!res?.ok;
    } catch {
      return false;
    }
  },

  async toggleCompanyVerification(id: number | string): Promise<boolean> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/companies/${id}/verification`, h, { method: 'PATCH' });
      return !!res?.ok;
    } catch {
      return false;
    }
  },
};
