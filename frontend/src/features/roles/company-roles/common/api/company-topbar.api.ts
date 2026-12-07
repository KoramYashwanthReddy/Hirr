import { companyRequest, resolveActiveCompanyId } from './company-api.client';

export interface GlobalSearchResultItem {
  id: string;
  group: 'Jobs' | 'Team' | 'Applications' | 'Support';
  title: string;
  subtitle?: string;
  badge?: string;
  path: string;
}

export interface TopBarNotificationItem {
  id: number;
  type?: string;
  title?: string;
  message?: string;
  status: 'UNREAD' | 'READ' | string;
  createdAt?: string;
}

function unwrapContent<T>(res: T[] | { content?: T[]; items?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  return [];
}

export const companyTopbarApi = {
  async searchWorkspace(query: string): Promise<GlobalSearchResultItem[]> {
    const q = query.trim();
    if (!q) return [];
    const cid = await resolveActiveCompanyId();
    const encQ = encodeURIComponent(q);
    const encCid = cid ? encodeURIComponent(cid) : '';

    const [jobsRes, teamRes, appsRes, ticketsRes] = await Promise.allSettled([
      cid ? companyRequest<{ content?: Array<Record<string, unknown>> }>(`/api/company/${encCid}/jobs?search=${encQ}&size=5`) : Promise.resolve({ content: [] }),
      cid ? companyRequest<Array<Record<string, unknown>>>(`/api/company/${encCid}/team?search=${encQ}`) : Promise.resolve([]),
      companyRequest<{ content?: Array<Record<string, unknown>> }>(`/api/applications/search?keyword=${encQ}&size=5`),
      companyRequest<{ content?: Array<Record<string, unknown>> }>(`/api/v1/support/customer/tickets/search?query=${encQ}${encCid ? `&companyId=${encCid}` : ''}&size=5`),
    ]);

    const results: GlobalSearchResultItem[] = [];

    if (jobsRes.status === 'fulfilled') {
      unwrapContent(jobsRes.value).slice(0, 5).forEach((j) => {
        results.push({
          id: `job-${j.id}`,
          group: 'Jobs',
          title: String(j.title || 'Job Posting'),
          subtitle: [j.department, j.location].filter(Boolean).map(String).join(' • '),
          badge: j.status ? String(j.status) : undefined,
          path: '/app/company-owner/recruitment/jobs/',
        });
      });
    }

    if (teamRes.status === 'fulfilled') {
      unwrapContent(teamRes.value).slice(0, 5).forEach((m) => {
        results.push({
          id: `team-${m.id}`,
          group: 'Team',
          title: String(m.name || m.email || 'Team Member'),
          subtitle: [m.email, m.department].filter(Boolean).map(String).join(' • '),
          badge: m.role ? String(m.role).replace(/_/g, ' ') : undefined,
          path: '/app/company-owner/organization/team-invitations/',
        });
      });
    }

    if (appsRes.status === 'fulfilled') {
      unwrapContent(appsRes.value).slice(0, 5).forEach((a) => {
        results.push({
          id: `app-${a.id}`,
          group: 'Applications',
          title: String(a.candidateName || a.applicantName || a.jobTitle || `Application #${a.id}`),
          subtitle: a.jobTitle ? String(a.jobTitle) : undefined,
          badge: a.status ? String(a.status) : undefined,
          path: '/app/company-owner/recruitment/applications/',
        });
      });
    }

    if (ticketsRes.status === 'fulfilled') {
      unwrapContent(ticketsRes.value).slice(0, 5).forEach((t) => {
        results.push({
          id: `sup-${t.publicReference || t.id}`,
          group: 'Support',
          title: String(t.subject || 'Support Ticket'),
          subtitle: t.publicReference ? String(t.publicReference) : undefined,
          badge: t.status ? String(t.status) : undefined,
          path: '/app/company-owner/tickets/',
        });
      });
    }

    return results;
  },

  async getSearchSuggestions(query: string): Promise<string[]> {
    try {
      const res = await companyRequest<{ suggestions?: Array<{ text?: string; label?: string }> }>(
        `/api/v1/search/suggestions/query?query=${encodeURIComponent(query)}&limit=5`
      );
      return (res?.suggestions || []).map((s) => s.text || s.label || '').filter(Boolean);
    } catch {
      return [];
    }
  },

  async getUnreadCount(): Promise<number> {
    try {
      const res = await companyRequest<{ unreadCount?: number; count?: number }>('/api/v1/notifications/unread-count');
      return Number(res?.unreadCount ?? res?.count ?? 0);
    } catch {
      return 0;
    }
  },

  async listNotifications(): Promise<TopBarNotificationItem[]> {
    const res = await companyRequest<{ content?: TopBarNotificationItem[] } | TopBarNotificationItem[]>(
      '/api/v1/notifications?page=0&size=15&sortDirection=desc'
    );
    return unwrapContent(res);
  },

  async markAsRead(id: number): Promise<void> {
    await companyRequest<unknown>(`/api/v1/notifications/${id}/read`, { method: 'PATCH' });
  },

  async markAllAsRead(): Promise<void> {
    await companyRequest<unknown>('/api/v1/notifications/read-all', { method: 'PATCH' });
  },

  async dismissNotification(id: number): Promise<void> {
    await companyRequest<unknown>(`/api/v1/notifications/${id}`, { method: 'DELETE' });
  },
};
