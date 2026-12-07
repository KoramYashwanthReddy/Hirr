import { companyRequest, resolveActiveCompanyId } from './company-api.client';
import {
  CompanyTeamActivityLog,
  RolePermissionConfig,
  TeamMember,
  TeamMemberDetail,
  TeamSectionStats,
  UpdateMemberPayload,
  UpdateRolePermissionsPayload,
} from '../types/company-team.types';

function unwrapList<T>(res: T[] | { content?: T[]; items?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  return [];
}

async function requireCompanyId(): Promise<string> {
  const companyId = await resolveActiveCompanyId();
  if (!companyId) throw { status: 400, message: 'No active company selected.' };
  return encodeURIComponent(companyId);
}

export const companyTeamApi = {
  async list(filters?: { search?: string; role?: string; department?: string; status?: string }): Promise<TeamMember[]> {
    const cid = await requireCompanyId();
    const params = new URLSearchParams();
    if (filters?.search?.trim()) params.set('search', filters.search.trim());
    if (filters?.role) params.set('role', filters.role);
    if (filters?.department && filters.department !== 'ALL') params.set('department', filters.department);
    if (filters?.status) params.set('status', filters.status);
    const qs = params.toString();
    const res = await companyRequest<TeamMember[] | { content?: TeamMember[] }>(
      `/api/company/${cid}/team${qs ? `?${qs}` : ''}`
    );
    return unwrapList(res);
  },

  async getStats(): Promise<TeamSectionStats> {
    const cid = await requireCompanyId();
    return companyRequest<TeamSectionStats>(`/api/company/${cid}/team/stats`);
  },

  async getDetail(memberId: number): Promise<TeamMemberDetail> {
    const cid = await requireCompanyId();
    return companyRequest<TeamMemberDetail>(`/api/company/${cid}/team/${memberId}`);
  },

  async updateMember(memberId: number, payload: UpdateMemberPayload): Promise<TeamMember> {
    const cid = await requireCompanyId();
    return companyRequest<TeamMember>(`/api/company/${cid}/team/${memberId}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },

  async removeMember(memberId: number): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest<unknown>(`/api/company/${cid}/team/${memberId}`, { method: 'DELETE' });
  },

  async getDeleted(): Promise<TeamMember[]> {
    const cid = await requireCompanyId();
    return unwrapList(await companyRequest<TeamMember[]>(`/api/company/${cid}/team/deleted`));
  },

  async restoreMember(memberId: number): Promise<TeamMember> {
    const cid = await requireCompanyId();
    return companyRequest<TeamMember>(`/api/company/${cid}/team/${memberId}/restore`, { method: 'POST' });
  },

  async permanentlyDelete(memberId: number): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest<unknown>(`/api/company/${cid}/team/${memberId}/permanent`, { method: 'DELETE' });
  },

  async sendMessage(memberId: number, subject: string, message: string): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest<unknown>(`/api/company/${cid}/team/${memberId}/message`, {
      method: 'POST',
      body: JSON.stringify({ subject, message }),
    });
  },

  async sendSecurityReset(memberId: number): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest<unknown>(`/api/company/${cid}/team/${memberId}/security-reset`, { method: 'POST' });
  },

  async getRoles(): Promise<RolePermissionConfig[]> {
    const cid = await requireCompanyId();
    return unwrapList(await companyRequest<RolePermissionConfig[]>(`/api/company/${cid}/roles`));
  },

  async updateRole(role: string, payload: UpdateRolePermissionsPayload): Promise<RolePermissionConfig> {
    const cid = await requireCompanyId();
    return companyRequest<RolePermissionConfig>(`/api/company/${cid}/roles/${encodeURIComponent(role)}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },

  async getActivity(page = 0, size = 30): Promise<CompanyTeamActivityLog[]> {
    const cid = await requireCompanyId();
    return unwrapList(await companyRequest<CompanyTeamActivityLog[]>(
      `/api/company/${cid}/activity?page=${page}&size=${size}`
    ));
  },
};
