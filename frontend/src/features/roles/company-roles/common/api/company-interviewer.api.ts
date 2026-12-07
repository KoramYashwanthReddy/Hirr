import { companyRequest, resolveActiveCompanyId } from './company-api.client';

function unwrap<T>(res: T[] | { content?: T[]; items?: T[]; interviews?: T[]; evaluations?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  if (res && Array.isArray(res.interviews)) return res.interviews;
  if (res && Array.isArray(res.evaluations)) return res.evaluations;
  return [];
}

export const companyInterviewerApi = {
  async getDashboard() {
    const cid = await resolveActiveCompanyId();
    const qs = cid ? `?companyId=${encodeURIComponent(cid)}` : '';
    return companyRequest<Record<string, unknown>>(`/api/interviewer/dashboard${qs}`);
  },
  getInterviews: async () => unwrap(await companyRequest<Record<string, unknown>[]>('/api/interviewer/interviews')),
  getInterviewDetail: (id: string | number) => companyRequest<Record<string, unknown>>(`/api/interviewer/interviews/${id}`),
  getPrepDossier: (id: string | number) => companyRequest<Record<string, unknown>>(`/api/interviewer/interviews/${id}/prep-dossier`),
  getEvaluations: async (tab = 'pending') => unwrap(await companyRequest<Record<string, unknown>[]>(`/api/interviewer/evaluations?tab=${encodeURIComponent(tab)}`)),
  saveDraftEvaluation: (interviewId: string | number, payload: Record<string, unknown>) =>
    companyRequest<unknown>(`/api/interviewer/evaluations/${interviewId}/draft`, { method: 'PUT', body: JSON.stringify(payload) }),
  submitEvaluation: (interviewId: string | number, payload: Record<string, unknown>) =>
    companyRequest<unknown>(`/api/interviewer/interviews/${interviewId}/evaluation`, { method: 'POST', body: JSON.stringify(payload) }),
  saveNotes: (interviewId: string | number, notes: string) =>
    companyRequest<unknown>(`/api/interviewer/interviews/${interviewId}/notes`, { method: 'PUT', body: JSON.stringify({ notes }) }),
  getCandidates: async () => unwrap(await companyRequest<Record<string, unknown>[]>('/api/interviewer/candidates')),
  getCandidateDetail: (id: string | number) => companyRequest<Record<string, unknown>>(`/api/interviewer/candidates/${id}`),
  getNotifications: async () => unwrap(await companyRequest<Record<string, unknown>[]>('/api/interviewer/notifications')),
  markAllNotificationsRead: () => companyRequest<unknown>('/api/interviewer/notifications/read-all', { method: 'POST', body: '{}' }),
  getProfile: () => companyRequest<Record<string, unknown>>('/api/interviewer/profile'),
  getSettings: () => companyRequest<Record<string, unknown>>('/api/interviewer/settings'),
  updateSettings: (payload: Record<string, unknown>) =>
    companyRequest<Record<string, unknown>>('/api/interviewer/settings', { method: 'PUT', body: JSON.stringify(payload) }),
};
