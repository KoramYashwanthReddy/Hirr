import { companyRequest } from './company-api.client';

export interface RequisitionItem {
  id: number;
  title?: string;
  department?: string;
  location?: string;
  headcount?: number;
  status?: string;
  priority?: string;
  createdAt?: string;
}

export interface HmDecisionPayload {
  decision: string;
  rationale?: string;
}

function unwrap<T>(res: T[] | { content?: T[]; items?: T[]; requisitions?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  if (res && Array.isArray(res.requisitions)) return res.requisitions;
  return [];
}

export const companyHiringManagerApi = {
  getDashboard: () => companyRequest<Record<string, unknown>>('/api/hiring-manager/dashboard'),
  getPositions: async () => unwrap(await companyRequest<Record<string, unknown>[]>('/api/hiring-manager/positions?page=0&size=50')),
  getApplications: async () => unwrap(await companyRequest<Record<string, unknown>[]>('/api/hiring-manager/applications?page=0&size=50')),
  getRequisitions: async () => unwrap(await companyRequest<RequisitionItem[]>('/api/hiring-manager/requisitions')),
  createRequisition: (payload: Record<string, unknown>) =>
    companyRequest<RequisitionItem>('/api/hiring-manager/requisitions', { method: 'POST', body: JSON.stringify(payload) }),
  submitRequisition: (id: number) =>
    companyRequest<unknown>(`/api/hiring-manager/requisitions/${id}/submit`, { method: 'POST', body: '{}' }),
  approveRequisition: (id: number) =>
    companyRequest<unknown>(`/api/hiring-manager/requisitions/${id}/approve`, { method: 'POST', body: '{}' }),
  rejectRequisition: (id: number, reason: string) =>
    companyRequest<unknown>(`/api/hiring-manager/requisitions/${id}/reject`, { method: 'POST', body: JSON.stringify({ reason }) }),
  convertRequisitionToJob: (id: number, publishImmediately = false) =>
    companyRequest<unknown>(`/api/hiring-manager/requisitions/${id}/convert-job?publishImmediately=${publishImmediately}`, { method: 'POST', body: '{}' }),
  submitDecision: (applicationId: number, payload: HmDecisionPayload) =>
    companyRequest<unknown>(`/api/hiring-manager/applications/${applicationId}/decision`, { method: 'POST', body: JSON.stringify(payload) }),
  getProfile: () => companyRequest<Record<string, unknown>>('/api/hiring-manager/profile'),
};
