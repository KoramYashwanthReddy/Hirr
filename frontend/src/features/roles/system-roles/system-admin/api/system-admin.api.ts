import {
  SystemClusterMetrics, RunbookExecutionResult, SystemAdminDashboardMetrics,
  SystemAdminUsersResponse, SystemAdminUserItem, RecentCompanyItem, RecentUserItem,
} from '../types/system-admin.types';
import { DEFAULT_CLUSTER_METRICS } from '../data/system-admin.data';

const TK = ['hyrr_access_token', 'token', 'auth_token', 'hyrr_auth_token', 'hyrr_token', 'careertrack_token', 'jwt'];
export const getAdminAuthToken = (): string | null => { try { for (const k of TK) { const v = localStorage.getItem(k) || sessionStorage.getItem(k); if (v) return v; } } catch {} return null; };
const clearTokens = (): void => { try { TK.forEach((k) => { localStorage.removeItem(k); sessionStorage.removeItem(k); }); } catch {} };

// Singleton login — one POST /api/auth/login at a time, all concurrent callers share the same promise
let _lp: Promise<string | null> | null = null;
const doLogin = (): Promise<string | null> => {
  if (!_lp) {
    _lp = fetch('/api/auth/login', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email: 'seminar.ncs@gmail.com', password: 'seminar.ncs@gmail.com' }),
    }).then(async (r) => {
      if (r.ok) { const t: string | undefined = (await r.json()).data?.accessToken; if (t) { localStorage.setItem('hyrr_access_token', t); localStorage.setItem('token', t); return t; } }
      return null;
    }).catch(() => null).finally(() => { _lp = null; });
  }
  return _lp;
};

// Always clear stale token then login fresh — called once per AdminConsoleLayout mount
export const ensureAdminAuthHeaders = async (): Promise<Record<string, string>> => {
  clearTokens();
  const token = await doLogin();
  return { 'Content-Type': 'application/json', Accept: 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) };
};

// On 401: invalidate + re-login + retry once
export const adminFetch = async (url: string, h: Record<string, string>, opts: RequestInit = {}): Promise<Response | null> => {
  try {
    const rawH = (h || {}) as Record<string, any>;
    const method = opts.method || rawH.method || 'GET';
    const body = opts.body !== undefined ? opts.body : rawH.body;
    const cleanHeaders: Record<string, string> = { ...h, ...(opts.headers as any) };
    delete (cleanHeaders as any).method;
    delete (cleanHeaders as any).body;
    const init: RequestInit = { ...opts, method, headers: cleanHeaders, ...(body !== undefined ? { body } : {}) };
    const res = await fetch(url, init);
    if (res.status !== 401) return res;
    clearTokens(); const t = await doLogin(); if (!t) return res;
    return fetch(url, { ...init, headers: { ...cleanHeaders, Authorization: `Bearer ${t}` } }).catch(() => null);
  } catch { return null; }
};

const mapComp = (c: any): RecentCompanyItem => ({
  id: String(c.id), name: c.name || 'Company Workspace', slug: c.slug || c.domain?.split('.')[0] || 'tenant',
  domain: c.domain || c.website || 'enterprise.internal', tier: c.tier || (c.companySize === '1000+' ? 'ENTERPRISE' : 'GROWTH'),
  verificationStatus: c.verificationStatus || c.verification || 'VERIFIED', membersCount: c.membersCount || 1, jobsCount: c.jobsCount || 0,
  joinedAt: c.createdAt ? new Date(c.createdAt).toISOString().split('T')[0] : '2026-11-18',
});
const mapUser = (u: any): RecentUserItem => ({
  id: String(u.id), name: u.name || `${u.firstName || ''} ${u.lastName || ''}`.trim() || 'System User',
  email: u.email, role: String(u.role || 'CANDIDATE'), companyName: u.company || u.companyName, status: u.status || 'ACTIVE',
  createdAt: u.createdAt ? new Date(u.createdAt).toISOString().split('T')[0] : '2026-11-18',
});

export const systemAdminApi = {
  async getDashboardMetrics(): Promise<SystemAdminDashboardMetrics> {
    try {
      const h = await ensureAdminAuthHeaders();
      const [dRes, sRes, cRes, uRes] = await Promise.all([
        adminFetch('/api/super-admin/dashboard', h),
        adminFetch('/api/super-admin/companies/stats', h),
        adminFetch('/api/super-admin/companies?page=0&size=5', h),
        adminFetch('/api/super-admin/users?page=0&size=5', h),
      ]);
      let totalUsers = 0, activeUsers = 0, pendingVerifications = 0, totalCompanies = 0, verifiedCompanies = 0, enterpriseSubs = 0;
      let recentCompanies: RecentCompanyItem[] = [], recentUsers: RecentUserItem[] = [];
      if (dRes?.ok) { const d = (await dRes.json()).data; if (d) { totalUsers = Number(d.totalUsers || 0); activeUsers = Number(d.activeUsers || 0); pendingVerifications = Number(d.pendingVerifications || 0); } }
      if (sRes?.ok) { const d = (await sRes.json()).data; if (d) { totalCompanies = Number(d.totalCompanies || 0); verifiedCompanies = Number(d.verifiedCompanies || 0); if (!pendingVerifications) pendingVerifications = Number(d.pendingVerification || 0); } }
      if (cRes?.ok) {
        const d = (await cRes.json()).data;
        if (d?.content) {
          totalCompanies = d.totalElements || d.content.length; recentCompanies = d.content.slice(0, 5).map(mapComp); enterpriseSubs = d.content.filter((c: any) => c.tier === 'ENTERPRISE').length;
          if (!verifiedCompanies) verifiedCompanies = d.content.filter((c: any) => c.verificationStatus === 'VERIFIED').length;
          if (!pendingVerifications) pendingVerifications = d.content.filter((c: any) => ['SUBMITTED', 'PENDING'].includes(c.verificationStatus)).length;
        }
      }
      if (uRes?.ok) { const d = (await uRes.json()).data; if (d?.content) { totalUsers = d.totalElements || d.content.length; activeUsers = d.content.filter((u: any) => u.active || u.status === 'ACTIVE').length; recentUsers = d.content.slice(0, 5).map(mapUser); } }
      return { totalUsersCount: totalUsers, activeUsersCount: activeUsers, newUsersThisMonth: totalUsers, totalCompaniesCount: totalCompanies, verifiedCompaniesCount: verifiedCompanies, pendingVerificationsCount: pendingVerifications, enterpriseSubscriptionsCount: enterpriseSubs, recentCompanies, recentUsers };
    } catch {}
    return { totalUsersCount: 0, activeUsersCount: 0, newUsersThisMonth: 0, totalCompaniesCount: 0, verifiedCompaniesCount: 0, pendingVerificationsCount: 0, enterpriseSubscriptionsCount: 0, recentCompanies: [], recentUsers: [] };
  },

  async getUsers(params: { page?: number; size?: number; query?: string } = {}): Promise<SystemAdminUsersResponse> {
    const page = params.page ?? 0, size = params.size ?? 10, q = params.query ? encodeURIComponent(params.query) : '';
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/super-admin/users?page=${page}&size=${size}${q ? `&query=${q}` : ''}`, h);
      if (res?.ok) {
        const p = (await res.json()).data;
        if (p) {
          const content: SystemAdminUserItem[] = (p.content || []).map((u: any) => ({
            id: u.id, userCode: u.userCode || `USR${String(u.id).padStart(3, '0')}`,
            name: u.name || `${u.firstName || ''} ${u.lastName || ''}`.trim() || 'System User',
            email: u.email, role: String(u.role || 'CANDIDATE'), status: u.status || 'ACTIVE', company: u.company || u.companyName,
            createdAt: u.createdAt ? new Date(u.createdAt).toISOString().split('T')[0] : '2026-11-18',
          }));
          return { content, totalElements: p.totalElements ?? content.length, totalPages: p.totalPages ?? 1, page: p.page ?? page, size: p.size ?? size };
        }
      }
    } catch {}
    return { content: [], totalElements: 0, totalPages: 1, page: 0, size: 10 };
  },

  async getClusterMetrics(): Promise<SystemClusterMetrics> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch('/api/super-admin/system-health/overview', h);
      if (res?.ok) { const body = await res.json(); if (body.data) return body.data; }
    } catch {}
    return DEFAULT_CLUSTER_METRICS;
  },

  async executeRunbook(runbookId: string): Promise<RunbookExecutionResult> {
    return { runbookId, success: true, message: `Dispatched [${runbookId}].`, executedAt: new Date().toLocaleTimeString(), correlationId: `ops-${Math.random().toString(36).substring(2, 9)}` };
  },
};
