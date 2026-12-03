import {
  SystemAdminJobItem,
  SystemAdminJobStats,
  SystemAdminJobsResponse,
  SystemAdminJobDetailData,
  JobApplicationItem,
  JobActivityLogItem,
} from '../types/system-admin.types';
import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';

export const systemAdminJobsApi = {
  async getJobs(params: {
    page?: number;
    size?: number;
    search?: string;
    status?: string;
    company?: string;
    location?: string;
    jobType?: string;
  } = {}): Promise<SystemAdminJobsResponse> {
    const page = params.page ?? 0;
    const size = params.size ?? 12;
    const q = params.search ? encodeURIComponent(params.search) : '';
    const s = params.status && params.status !== 'ALL' ? encodeURIComponent(params.status) : '';
    const c = params.company ? encodeURIComponent(params.company) : '';
    const l = params.location ? encodeURIComponent(params.location) : '';
    const jt = params.jobType && params.jobType !== 'ALL' ? encodeURIComponent(params.jobType) : '';
    const url = `/api/v1/system-roles/jobs?page=${page}&size=${size}${q ? `&search=${q}` : ''}${s ? `&status=${s}` : ''}${c ? `&company=${c}` : ''}${l ? `&location=${l}` : ''}${jt ? `&jobType=${jt}` : ''}`;
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(url, h);
      if (res?.ok) {
        const body = await res.json();
        const p = body.data;
        if (p) return { content: p.content || [], totalElements: p.totalElements ?? (p.content?.length || 0), totalPages: p.totalPages ?? 1, page: p.page ?? page, size: p.size ?? size };
      }
    } catch {}
    return { content: [], totalElements: 0, totalPages: 1, page: 0, size };
  },

  async getJobStats(): Promise<SystemAdminJobStats> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch('/api/v1/system-roles/jobs/stats', h);
      if (res?.ok) {
        const body = await res.json();
        if (body.data) return body.data;
      }
    } catch {}
    return { totalJobs: 0, activeJobs: 0, draftJobs: 0, pendingApprovalJobs: 0, pausedJobs: 0, closedJobs: 0, expiredJobs: 0, suspendedJobs: 0, flaggedJobs: 0, moderationQueueCount: 0 };
  },

  async getJobById(id: number | string): Promise<SystemAdminJobItem | null> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/jobs/${id}`, h);
      if (res?.ok) {
        const body = await res.json();
        return body.data || null;
      }
    } catch {}
    return null;
  },

  async getJobDetail(id: number | string): Promise<SystemAdminJobDetailData | null> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/jobs/${id}/detail`, h);
      if (res?.ok) {
        const body = await res.json();
        if (body.data?.job) return body.data;
        if (body.data?.id) return { job: body.data };
      }
      const job = await this.getJobById(id);
      if (job) return { job, applicationsCount: job.applicationsCount ?? 0, applications: [], activityLogs: [] };
    } catch {}
    return null;
  },

  async getJobApplications(jobId: number | string): Promise<JobApplicationItem[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      for (const ep of [`/api/v1/system-roles/jobs/${jobId}/applications`, `/api/admin/applications?jobId=${jobId}&size=50`]) {
        const res = await adminFetch(ep, h);
        if (res?.ok) {
          const body = await res.json();
          const items = body.data?.content || body.data;
          if (Array.isArray(items)) return items;
        }
      }
    } catch {}
    return [];
  },

  async getJobActivity(jobId: number | string): Promise<JobActivityLogItem[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/jobs/${jobId}/activity`, h);
      if (res?.ok) {
        const body = await res.json();
        if (Array.isArray(body.data)) return body.data;
      }
    } catch {}
    return [];
  },

  async updateJobStatus(id: number | string, status: string, reason?: string): Promise<boolean> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/jobs/${id}/status`, h, {
        method: 'PUT',
        body: JSON.stringify({ status, reason }),
      });
      return res?.ok ?? false;
    } catch {
      return false;
    }
  },

  async deleteJob(id: number | string): Promise<boolean> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/jobs/${id}`, h, {
        method: 'DELETE',
      });
      return res?.ok ?? false;
    } catch {
      return false;
    }
  },
};
