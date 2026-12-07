import { companyRequest, resolveActiveCompanyId } from './company-api.client';
import {
  CompanyJobDashboardDto,
  CompanyJobDto,
  CompanyJobPage,
  CompanyJobQuery,
  CompanyJobStatsDto,
  JobActivityDto,
  JobFormConfigDto,
  JobLifecycleAction,
} from '../types/company-jobs.types';

async function requireCompanyId(): Promise<string> {
  const companyId = await resolveActiveCompanyId();
  if (!companyId) throw { status: 400, message: 'No active company selected.' };
  return encodeURIComponent(companyId);
}

function toQueryString(query: CompanyJobQuery): string {
  const params = new URLSearchParams();
  if (query.search?.trim()) params.set('search', query.search.trim());
  if (query.status) params.set('status', query.status);
  if (query.department) params.set('department', query.department);
  if (query.location?.trim()) params.set('location', query.location.trim());
  if (query.sort) params.set('sort', query.sort);
  params.set('page', String(query.page ?? 0));
  params.set('size', String(query.size ?? 10));
  return params.toString();
}

export const companyJobsApi = {
  async list(query: CompanyJobQuery): Promise<CompanyJobPage> {
    const cid = await requireCompanyId();
    const res = await companyRequest<CompanyJobPage | CompanyJobDto[]>(`/api/company/${cid}/jobs?${toQueryString(query)}`);
    if (Array.isArray(res)) return { content: res, page: 0, size: res.length || 10, totalElements: res.length, totalPages: 1 };
    return { content: res?.content ?? [], page: res?.page ?? 0, size: res?.size ?? 10, totalElements: res?.totalElements ?? 0, totalPages: res?.totalPages ?? 1 };
  },
  async getStats(): Promise<CompanyJobStatsDto> {
    const cid = await requireCompanyId();
    return companyRequest<CompanyJobStatsDto>(`/api/company/${cid}/jobs/stats`);
  },
  async getDashboardSummary(): Promise<CompanyJobDashboardDto> {
    const cid = await requireCompanyId();
    return companyRequest<CompanyJobDashboardDto>(`/api/company/${cid}/jobs/dashboard-summary`);
  },
  async getFormConfig(): Promise<JobFormConfigDto> {
    return companyRequest<JobFormConfigDto>('/api/v1/jobs/manage/form-config');
  },
  async getById(jobId: number): Promise<CompanyJobDto> {
    const cid = await requireCompanyId();
    return companyRequest<CompanyJobDto>(`/api/company/${cid}/jobs/${jobId}`);
  },
  async getActivity(jobId: number): Promise<JobActivityDto[]> {
    const cid = await requireCompanyId();
    const res = await companyRequest<JobActivityDto[]>(`/api/company/${cid}/jobs/${jobId}/activity`);
    return Array.isArray(res) ? res : [];
  },
  async getJobForm(jobId: number): Promise<Record<string, unknown> | null> {
    const cid = await requireCompanyId();
    return companyRequest<Record<string, unknown> | null>(`/api/company/${cid}/jobs/${jobId}/form`);
  },
  async getJobApplications(jobId: number): Promise<Array<Record<string, unknown>>> {
    const cid = await requireCompanyId();
    const res = await companyRequest<Array<Record<string, unknown>> | { content?: Array<Record<string, unknown>> }>(
      `/api/recruiter/applications?companyId=${cid}&jobId=${jobId}`
    );
    return Array.isArray(res) ? res : (res?.content ?? []);
  },
  async create(payload: Partial<CompanyJobDto>): Promise<CompanyJobDto> {
    const cid = await requireCompanyId();
    return companyRequest<CompanyJobDto>(`/api/company/${cid}/jobs`, { method: 'POST', body: JSON.stringify(payload) });
  },
  async update(jobId: number, payload: Partial<CompanyJobDto>): Promise<CompanyJobDto> {
    const cid = await requireCompanyId();
    return companyRequest<CompanyJobDto>(`/api/company/${cid}/jobs/${jobId}`, { method: 'PUT', body: JSON.stringify(payload) });
  },
  async remove(jobId: number): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest<unknown>(`/api/company/${cid}/jobs/${jobId}`, { method: 'DELETE' });
  },
  async runLifecycle(jobId: number, action: JobLifecycleAction, body?: { notes?: string; reason?: string; version?: number }): Promise<CompanyJobDto> {
    const cid = await requireCompanyId();
    return companyRequest<CompanyJobDto>(`/api/company/${cid}/jobs/${jobId}/${action}`, {
      method: 'POST',
      body: body ? JSON.stringify(body) : undefined,
    });
  },
  async assignRecruiter(jobId: number, userId: number): Promise<CompanyJobDto> {
    const cid = await requireCompanyId();
    return companyRequest<CompanyJobDto>(`/api/company/${cid}/jobs/${jobId}/assign-recruiter`, { method: 'POST', body: JSON.stringify({ userId }) });
  },
  async assignHiringManager(jobId: number, userId: number): Promise<CompanyJobDto> {
    const cid = await requireCompanyId();
    return companyRequest<CompanyJobDto>(`/api/company/${cid}/jobs/${jobId}/assign-hiring-manager`, { method: 'POST', body: JSON.stringify({ userId }) });
  },
  async share(jobId: number, channel = 'DIRECT_LINK'): Promise<Record<string, unknown>> {
    const cid = await requireCompanyId();
    return companyRequest<Record<string, unknown>>(`/api/company/${cid}/jobs/${jobId}/share`, { method: 'POST', body: JSON.stringify({ channel }) });
  },
};
