import { companyRequest, resolveActiveCompanyId } from './company-api.client';

function unwrap<T>(res: T[] | { content?: T[]; items?: T[]; jobs?: T[]; applications?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  if (res && Array.isArray(res.jobs)) return res.jobs;
  if (res && Array.isArray(res.applications)) return res.applications;
  return [];
}

async function cid(): Promise<string> {
  const id = await resolveActiveCompanyId();
  if (!id) throw { status: 400, message: 'No active company selected.' };
  return encodeURIComponent(id);
}

export const companySharedRecruitmentApi = {
  getJobs: async () => unwrap(await companyRequest<Record<string, unknown>[]>(`/api/company/${await cid()}/jobs`)),
  getJobStats: async () => companyRequest<Record<string, unknown>>(`/api/company/${await cid()}/jobs/stats`),
  getApplications: async () => unwrap(await companyRequest<Record<string, unknown>[]>('/api/recruiter/applications?page=0&size=50')),
  getInterviews: async () => unwrap(await companyRequest<Record<string, unknown>[]>(`/api/company/${await cid()}/interviews`)),
  getCandidates: async () => unwrap(await companyRequest<Record<string, unknown>[]>('/api/recruiter/candidates?page=0&size=50')),
  getAuditLogs: async () => unwrap(await companyRequest<Record<string, unknown>[]>(`/api/company/${await cid()}/activity`)),
  getAnalyticsOverview: async () => companyRequest<Record<string, unknown>>('/api/v1/analytics/company/dashboard?period=30d'),
  getCompanyProfile: async () => companyRequest<Record<string, unknown>>(`/api/company/${await cid()}/canonical-profile`),
};
