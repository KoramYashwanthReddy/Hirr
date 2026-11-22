import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  UserDetailData,
  UserJobPostingItem,
  UserJobApplicationItem,
  UserActivityLogItem,
} from '../types/system-admin.types';

export const systemAdminUsersApi = {
  async getUserDetail(id: number | string): Promise<UserDetailData | null> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/super-admin/users/${id}/detail`, h);
      if (res?.ok) {
        const body = await res.json();
        return body.data || null;
      }
    } catch {}
    return null;
  },

  async getUserApplications(id: number | string): Promise<UserJobApplicationItem[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/super-admin/users/${id}/applications`, h);
      if (res?.ok) {
        const body = await res.json();
        return (body.data || []).map((a: any) => ({
          id: a.id,
          jobId: a.jobId,
          jobTitle: a.jobTitle || 'Role Application',
          companyName: a.companyName || 'Enterprise Workspace',
          location: a.location || 'Remote',
          employmentType: a.employmentType || 'FULL_TIME',
          appliedDate: a.appliedDate ? String(a.appliedDate).split('T')[0] : '2026-11-18',
          status: a.status || 'APPLIED',
          salary: a.salary,
          coverLetterContent: a.coverLetterContent,
        }));
      }
    } catch {}
    return [];
  },

  async getUserJobs(id: number | string): Promise<UserJobPostingItem[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/super-admin/users/${id}/jobs`, h);
      if (res?.ok) {
        const body = await res.json();
        return (body.data || []).map((j: any) => ({
          id: j.id,
          title: j.title || 'Job Opening',
          company: j.company || 'Company Workspace',
          department: j.department || 'General',
          location: j.location || 'Remote',
          employmentType: j.employmentType || 'Full-time',
          status: j.status || 'PUBLISHED',
          applicationsCount: j.applicationsCount ?? 0,
          salaryRange: j.salaryRange || 'Disclosed upon request',
          postedBy: j.postedBy || 'Admin',
          createdAt: j.createdAt ? String(j.createdAt).split('T')[0] : '2026-11-18',
        }));
      }
    } catch {}
    return [];
  },

  async getUserActivity(id: number | string): Promise<UserActivityLogItem[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/super-admin/users/${id}/activity`, h);
      if (res?.ok) {
        const body = await res.json();
        return (body.data || []).map((log: any) => ({
          id: log.id,
          eventRef: log.eventRef || `AUD-${log.id}`,
          actorEmail: log.actorEmail || log.actor || 'system@hyrrapp.com',
          action: log.action || 'SYSTEM_EVENT',
          details: log.details || 'Audit event logged',
          ipAddress: log.ipAddress || '127.0.0.1',
          timestamp: log.timestamp ? String(log.timestamp).replace('T', ' ').slice(0, 19) : 'Just now',
          severity: log.severity || 'INFO',
        }));
      }
    } catch {}
    return [];
  },

  async updateUserStatus(id: number | string, active: boolean): Promise<boolean> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/super-admin/users/${id}/status`, {
        ...h,
        method: 'PATCH',
        body: JSON.stringify({ active }),
      } as any);
      return Boolean(res?.ok);
    } catch {}
    return false;
  },
};
