import { companyRequest, resolveActiveCompanyId } from '../../common/api/company-api.client';

export interface OwnerJobRow {
  id: number;
  title?: string;
  department?: string;
  location?: string;
  status?: string;
  applicantCount?: number;
  createdAt?: string;
}

export interface OwnerApplicationRow {
  id: number;
  candidateName?: string;
  candidateEmail?: string;
  jobTitle?: string;
  status?: string;
  appliedAt?: string;
}

export interface OwnerInterviewRow {
  id: number;
  candidateName?: string;
  jobTitle?: string;
  scheduledAt?: string;
  status?: string;
  meetingLink?: string;
}

export interface OwnerCandidateRow {
  id: number;
  name?: string;
  email?: string;
  headline?: string;
  skills?: string[];
}

function unwrapList<T>(res: T[] | { content?: T[]; items?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  return [];
}

export const ownerRecruitmentApi = {
  async getJobs(): Promise<OwnerJobRow[]> {
    const companyId = await resolveActiveCompanyId();
    const path = companyId ? `/api/company/${encodeURIComponent(companyId)}/jobs` : '/api/company/jobs';
    return unwrapList(await companyRequest<OwnerJobRow[] | { content?: OwnerJobRow[] }>(path));
  },
  async getApplications(): Promise<OwnerApplicationRow[]> {
    return unwrapList(await companyRequest<OwnerApplicationRow[] | { content?: OwnerApplicationRow[] }>('/api/recruiter/applications'));
  },
  async getInterviews(): Promise<OwnerInterviewRow[]> {
    return unwrapList(await companyRequest<OwnerInterviewRow[] | { content?: OwnerInterviewRow[] }>('/api/interviews'));
  },
  async getCandidates(): Promise<OwnerCandidateRow[]> {
    return unwrapList(await companyRequest<OwnerCandidateRow[] | { content?: OwnerCandidateRow[] }>('/api/v1/recommendations/candidates'));
  },
  async getTalentPool(): Promise<OwnerCandidateRow[]> {
    const companyId = await resolveActiveCompanyId();
    if (!companyId) return [];
    return unwrapList(
      await companyRequest<OwnerCandidateRow[] | { content?: OwnerCandidateRow[] }>(
        `/api/v1/recruiter/talent-pools?companyId=${encodeURIComponent(companyId)}`
      )
    );
  },
  async getCalendarEvents(): Promise<OwnerInterviewRow[]> {
    return unwrapList(await companyRequest<OwnerInterviewRow[] | { content?: OwnerInterviewRow[] }>('/api/v1/calendars/events'));
  },
};
