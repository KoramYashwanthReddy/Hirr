import { companyRequest, resolveActiveCompanyId } from '../../common/api/company-api.client';

export interface TeamMemberRow {
  id: number;
  userId?: number;
  name?: string;
  email?: string;
  role?: string;
  status?: string;
}

export interface DepartmentRow {
  id: number;
  name: string;
  headName?: string;
  memberCount?: number;
}

export interface SupportTicketRow {
  id: number | string;
  reference?: string;
  subject?: string;
  status?: string;
  priority?: string;
  createdAt?: string;
}

export interface IntegrationRow {
  id: number | string;
  provider?: string;
  name?: string;
  status?: string;
}

function unwrapList<T>(res: T[] | { content?: T[]; items?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  return [];
}

export const ownerOrganizationApi = {
  async getTeamMembers(): Promise<TeamMemberRow[]> {
    const companyId = await resolveActiveCompanyId();
    if (!companyId) return [];
    return unwrapList(await companyRequest<TeamMemberRow[] | { content?: TeamMemberRow[] }>(
      `/api/company/${encodeURIComponent(companyId)}/team`
    ));
  },
  async inviteMember(email: string, role: string): Promise<void> {
    const companyId = await resolveActiveCompanyId();
    if (!companyId) throw { status: 400, message: 'No active company selected.' };
    await companyRequest<unknown>(`/api/company/${encodeURIComponent(companyId)}/team/invite`, {
      method: 'POST',
      body: JSON.stringify({ email, role }),
    });
  },
  async getDepartments(): Promise<DepartmentRow[]> {
    return unwrapList(await companyRequest<DepartmentRow[] | { content?: DepartmentRow[] }>(
      '/api/company/departments'
    ));
  },
  async createDepartment(name: string): Promise<void> {
    await companyRequest<unknown>('/api/company/departments', {
      method: 'POST',
      body: JSON.stringify({ name }),
    });
  },
  async getTickets(): Promise<SupportTicketRow[]> {
    return unwrapList(await companyRequest<SupportTicketRow[] | { content?: SupportTicketRow[] }>(
      '/api/v1/support/customer/tickets'
    ));
  },
  async getIntegrations(): Promise<IntegrationRow[]> {
    return unwrapList(await companyRequest<IntegrationRow[] | { content?: IntegrationRow[] }>(
      '/api/v1/integrations/instances'
    ));
  },
};
