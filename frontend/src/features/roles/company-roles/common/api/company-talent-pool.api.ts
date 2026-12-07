import { companyRequest, resolveActiveCompanyId } from './company-api.client';
import {
  AiTalentPoolCandidate,
  AiTalentPoolSummary,
  CandidateRediscoveryResult,
  CohortExecutionResult,
  CohortSearchCriteria,
  RecruiterCandidateNote,
  SavedCohort,
  TalentPool,
  TalentPoolDetail,
  TalentPoolMember,
} from '../types/company-talent-pool.types';

async function requireCompanyId(): Promise<string> {
  const companyId = await resolveActiveCompanyId();
  if (!companyId) throw new Error('Active company context is required.');
  return encodeURIComponent(companyId);
}

export const companyTalentPoolApi = {
  async listPools(): Promise<TalentPool[]> {
    const cid = await requireCompanyId();
    return companyRequest<TalentPool[]>(`/api/v1/recruiter/talent-pools?companyId=${cid}`);
  },
  async getPoolDetail(poolId: number): Promise<TalentPoolDetail> {
    const cid = await requireCompanyId();
    return companyRequest<TalentPoolDetail>(`/api/v1/recruiter/talent-pools/${poolId}?companyId=${cid}`);
  },
  async createPool(payload: { name: string; description?: string; category?: string; sharingScope?: string }): Promise<TalentPool> {
    const cid = await requireCompanyId();
    return companyRequest<TalentPool>(`/api/v1/recruiter/talent-pools?companyId=${cid}`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  async updatePool(poolId: number, payload: { name?: string; description?: string; category?: string; sharingScope?: string; status?: string }): Promise<TalentPool> {
    const cid = await requireCompanyId();
    return companyRequest<TalentPool>(`/api/v1/recruiter/talent-pools/${poolId}?companyId=${cid}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
  },
  async archivePool(poolId: number): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest(`/api/v1/recruiter/talent-pools/${poolId}?companyId=${cid}`, { method: 'DELETE' });
  },
  async addMember(poolId: number, payload: { candidateUserId: number; inclusionReason?: string; tags?: string[]; source?: string }): Promise<TalentPoolMember> {
    const cid = await requireCompanyId();
    return companyRequest<TalentPoolMember>(`/api/v1/recruiter/talent-pools/${poolId}/members?companyId=${cid}`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  async removeMember(poolId: number, candidateUserId: number): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest(`/api/v1/recruiter/talent-pools/${poolId}/members/${candidateUserId}?companyId=${cid}`, { method: 'DELETE' });
  },
  async addTag(poolId: number, memberId: number, tag: string): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest(`/api/v1/recruiter/talent-pools/${poolId}/members/${memberId}/tags?companyId=${cid}&tag=${encodeURIComponent(tag)}`, { method: 'POST' });
  },
  async removeTag(poolId: number, memberId: number, tag: string): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest(`/api/v1/recruiter/talent-pools/${poolId}/members/${memberId}/tags?companyId=${cid}&tag=${encodeURIComponent(tag)}`, { method: 'DELETE' });
  },
  async getNotes(candidateUserId: number): Promise<RecruiterCandidateNote[]> {
    const cid = await requireCompanyId();
    return companyRequest<RecruiterCandidateNote[]>(`/api/v1/recruiter/talent-pools/candidates/${candidateUserId}/notes?companyId=${cid}`);
  },
  async addNote(candidateUserId: number, payload: { noteContent: string; visibility?: string; poolId?: number }): Promise<RecruiterCandidateNote> {
    const cid = await requireCompanyId();
    return companyRequest<RecruiterCandidateNote>(`/api/v1/recruiter/talent-pools/candidates/${candidateUserId}/notes?companyId=${cid}`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  async deleteNote(noteId: number): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest(`/api/v1/recruiter/talent-pools/notes/${noteId}?companyId=${cid}`, { method: 'DELETE' });
  },
  async listCohorts(): Promise<SavedCohort[]> {
    const cid = await requireCompanyId();
    return companyRequest<SavedCohort[]>(`/api/v1/recruiter/cohorts?companyId=${cid}`);
  },
  async createCohort(payload: { cohortName: string; description?: string; cohortType?: string; criteria?: CohortSearchCriteria; poolId?: number; sharingScope?: string }): Promise<SavedCohort> {
    const cid = await requireCompanyId();
    return companyRequest<SavedCohort>(`/api/v1/recruiter/cohorts?companyId=${cid}`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  async executeCohort(cohortId: number): Promise<CohortExecutionResult> {
    const cid = await requireCompanyId();
    return companyRequest<CohortExecutionResult>(`/api/v1/recruiter/cohorts/${cohortId}/execute?companyId=${cid}`, { method: 'POST' });
  },
  async archiveCohort(cohortId: number): Promise<void> {
    const cid = await requireCompanyId();
    await companyRequest(`/api/v1/recruiter/cohorts/${cohortId}?companyId=${cid}`, { method: 'DELETE' });
  },
  async rediscoverCandidates(query: { keywords?: string; skills?: string[]; location?: string; workMode?: string; minYearsExperience?: number; excludePoolId?: number }): Promise<CandidateRediscoveryResult[]> {
    const cid = await requireCompanyId();
    return companyRequest<CandidateRediscoveryResult[]>(`/api/v1/recruiter/rediscovery/search?companyId=${cid}`, {
      method: 'POST',
      body: JSON.stringify(query),
    });
  },
  async getAiPools(): Promise<AiTalentPoolSummary[]> {
    return companyRequest<AiTalentPoolSummary[]>('/api/v1/recommendations/talent-pools');
  },
  async discoverAiCandidates(params: { poolId?: string; query?: string; seniority?: string; location?: string; minScore?: number; page?: number; size?: number }): Promise<{ content: AiTalentPoolCandidate[]; totalElements: number }> {
    const qs = new URLSearchParams();
    Object.entries(params).forEach(([k, v]) => {
      if (v !== undefined && v !== '') qs.set(k, String(v));
    });
    const res = await companyRequest<{ content?: AiTalentPoolCandidate[]; items?: AiTalentPoolCandidate[]; totalElements?: number }>(
      `/api/v1/recommendations/talent-pools/candidates?${qs.toString()}`,
    );
    return { content: res.content || res.items || [], totalElements: res.totalElements ?? 0 };
  },
};
