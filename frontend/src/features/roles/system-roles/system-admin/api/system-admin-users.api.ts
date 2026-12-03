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

      // Primary: Unified System Roles rich user detail endpoint
      let res = await adminFetch(`/api/v1/system-roles/users/${id}/detail`, h);
      if (res?.ok) {
        const body = await res.json();
        if (body.data) return body.data;
      }

      // Secondary fallback: System Admin user detail endpoint
      res = await adminFetch(`/api/system-admin/users/${id}/detail`, h);
      if (res?.ok) {
        const body = await res.json();
        if (body.data) return body.data;
      }
      res = await adminFetch(`/api/v1/system-roles/users/${id}`, h);
      if (res?.ok) {
        const body = await res.json();
        const u = body.data;
        if (u) {
          return {
            ...u,
            id: u.id,
            userCode: u.userCode || `USR${String(u.id).padStart(3, '0')}`,
            name: u.name || `${u.firstName || ''} ${u.lastName || ''}`.trim() || 'Platform User',
            role: u.role || 'USER',
            active: u.active ?? (u.status === 'ACTIVE'),
            company: u.company || u.companyName,
            companyName: u.companyName || u.company,
            timeZone: u.timeZone || u.timezone,
          };
        }
      }
    } catch { }
    return null;
  },

  async getUserApplications(id: number | string): Promise<UserJobApplicationItem[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/users/${id}/applications`, h);
      if (res?.ok) {
        const body = await res.json();
        return (body.data || []).map((a: any) => ({
          id: a.id,
          jobId: a.jobId,
          jobTitle: a.jobTitle || 'Role Application',
          companyName: a.companyName || 'Enterprise Workspace',
          location: a.location,
          employmentType: a.employmentType,
          appliedDate: a.appliedDate
            ? String(a.appliedDate).split('T')[0]
            : a.createdAt
              ? String(a.createdAt).split('T')[0]
              : undefined,
          status: a.status || 'APPLIED',
          stage: a.stage,
          salary: a.salary,
          coverLetterContent: a.coverLetterContent,
          notes: a.notes,
          aiFitScore: a.aiFitScore,
          aiFitLabel: a.aiFitLabel,
          previousCompany: a.previousCompany,
          experienceYears: a.experienceYears,
          noticePeriod: a.noticePeriod,
        }));
      }
    } catch { }
    return [];
  },

  async getUserJobs(id: number | string): Promise<UserJobPostingItem[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/users/${id}/jobs`, h);
      if (res?.ok) {
        const body = await res.json();
        return (body.data || []).map((j: any) => ({
          id: j.id,
          title: j.title || 'Job Opening',
          company: j.company || j.companyName,
          department: j.department,
          location: j.location,
          employmentType: j.employmentType,
          status: j.status || 'PUBLISHED',
          applicationsCount: j.applicationsCount ?? 0,
          salaryRange: j.salaryRange,
          postedBy: j.postedBy,
          createdAt: j.createdAt ? String(j.createdAt).split('T')[0] : undefined,
        }));
      }
    } catch { }
    return [];
  },

  async getUserActivity(id: number | string): Promise<UserActivityLogItem[]> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/users/${id}/activity`, h);
      if (res?.ok) {
        const body = await res.json();
        return (body.data || []).map((log: any) => ({
          id: log.id,
          eventRef: log.eventRef || `AUD-${log.id}`,
          actorEmail: log.actorEmail || log.actor || 'System Event',
          action: log.action || 'SYSTEM_EVENT',
          details: log.details || 'Audit event logged',
          ipAddress: log.ipAddress || 'Internal Service',
          timestamp: log.timestamp ? String(log.timestamp).replace('T', ' ').slice(0, 19) : '',
          severity: log.severity || 'INFO',
        }));
      }
    } catch { }
    return [];
  },

  async updateUserStatus(id: number | string, active: boolean): Promise<boolean> {
    try {
      const h = await ensureAdminAuthHeaders();
      const res = await adminFetch(`/api/v1/system-roles/users/${id}/status`, {
        ...h,
        method: 'PATCH',
        body: JSON.stringify({ active }),
      } as any);
      return Boolean(res?.ok);
    } catch { }
    return false;
  },
};
