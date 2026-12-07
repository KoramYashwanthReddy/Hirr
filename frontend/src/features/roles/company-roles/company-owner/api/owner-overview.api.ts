import { companyRequest, resolveActiveCompanyId } from '../../common/api/company-api.client';

export interface OverviewSummary {
  activeJobs?: number;
  totalApplications?: number;
  scheduledInterviews?: number;
  teamMembers?: number;
  openTickets?: number;
  [key: string]: unknown;
}

export interface AuditActivityRow {
  id?: number | string;
  action?: string;
  actorEmail?: string;
  targetType?: string;
  description?: string;
  createdAt?: string;
}

export interface SecuritySessionRow {
  id?: number | string;
  device?: string;
  ipAddress?: string;
  lastActiveAt?: string;
  current?: boolean;
}

export const ownerOverviewApi = {
  async getAnalyticsOverview(): Promise<OverviewSummary> {
    return companyRequest<OverviewSummary>('/api/analytics/overview');
  },
  async getApplicationFunnel(): Promise<Record<string, unknown>> {
    return companyRequest<Record<string, unknown>>('/api/analytics/funnel');
  },
  async getAuditLogs(): Promise<AuditActivityRow[]> {
    const companyId = await resolveActiveCompanyId();
    if (!companyId) return [];
    const res = await companyRequest<AuditActivityRow[] | { content?: AuditActivityRow[] }>(
      `/api/company/${encodeURIComponent(companyId)}/activity`
    );
    return Array.isArray(res) ? res : res?.content || [];
  },
  async getSecuritySessions(): Promise<SecuritySessionRow[]> {
    type RawSession = SecuritySessionRow & { ip?: string; lastActive?: string; lastActiveIso?: string };
    const res = await companyRequest<RawSession[] | { sessions?: RawSession[] }>('/api/auth/sessions');
    const list = Array.isArray(res) ? res : res?.sessions || [];
    return list.map((s) => ({
      ...s,
      ipAddress: s.ipAddress ?? s.ip,
      lastActiveAt: s.lastActiveAt ?? s.lastActive ?? s.lastActiveIso,
    }));
  },
  async revokeOtherSessions(): Promise<void> {
    await companyRequest<unknown>('/api/auth/sessions', { method: 'DELETE' });
  },
  async getCompanyProfile(): Promise<Record<string, unknown>> {
    const companyId = await resolveActiveCompanyId();
    if (!companyId) return {};
    return companyRequest<Record<string, unknown>>(`/api/company/${encodeURIComponent(companyId)}/profile`);
  },
  async getOwnerProfile(): Promise<Record<string, unknown>> {
    return companyRequest<Record<string, unknown>>('/api/company/owner-profile');
  },
  async getSettings(): Promise<Record<string, unknown>> {
    const companyId = await resolveActiveCompanyId();
    if (!companyId) return {};
    return companyRequest<Record<string, unknown>>(`/api/company/${encodeURIComponent(companyId)}/profile`);
  },
  async updateSettings(payload: Record<string, unknown>): Promise<Record<string, unknown>> {
    const companyId = await resolveActiveCompanyId();
    if (!companyId) throw { status: 400, message: 'No active company selected.' };
    return companyRequest<Record<string, unknown>>(`/api/company/${encodeURIComponent(companyId)}/profile`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },
};
