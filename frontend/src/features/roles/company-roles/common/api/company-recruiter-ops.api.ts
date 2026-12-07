import { companyRequest } from './company-api.client';

function unwrap<T>(res: T[] | { content?: T[]; items?: T[]; workflows?: T[]; campaigns?: T[]; offers?: T[]; decisions?: T[] } | null | undefined): T[] {
  if (Array.isArray(res)) return res;
  if (res && Array.isArray(res.content)) return res.content;
  if (res && Array.isArray(res.items)) return res.items;
  if (res && Array.isArray(res.workflows)) return res.workflows;
  if (res && Array.isArray(res.campaigns)) return res.campaigns;
  if (res && Array.isArray(res.offers)) return res.offers;
  if (res && Array.isArray(res.decisions)) return res.decisions;
  return [];
}

export const companyRecruiterOpsApi = {
  getAnalytics: (period = '30d') => companyRequest<Record<string, unknown>>(`/api/recruiter/analytics?period=${encodeURIComponent(period)}`),
  getDecisions: async () => unwrap(await companyRequest<Record<string, unknown>[]>('/api/v1/recruitment/decisions')),
  createDecision: (payload: Record<string, unknown>) =>
    companyRequest<unknown>('/api/v1/recruitment/decisions', { method: 'POST', body: JSON.stringify(payload) }),
  getOffers: async () => unwrap(await companyRequest<Record<string, unknown>[]>('/api/v1/recruitment/offers')),
  createOffer: (payload: Record<string, unknown>) =>
    companyRequest<unknown>('/api/v1/recruitment/offers', { method: 'POST', body: JSON.stringify(payload) }),
  getCommunications: async () => unwrap(await companyRequest<Record<string, unknown>[]>('/api/v1/recruitment/communications')),
  sendCommunication: (payload: Record<string, unknown>) =>
    companyRequest<unknown>('/api/v1/recruitment/communications', { method: 'POST', body: JSON.stringify(payload) }),
  getCalibration: () => companyRequest<Record<string, unknown>>('/api/v1/recruiter/calibration'),
  getWorkflows: async () => unwrap(await companyRequest<Record<string, unknown>[]>('/api/v1/workflows')),
  toggleWorkflow: (id: number, action: 'activate' | 'pause' | 'resume') =>
    companyRequest<unknown>(`/api/v1/workflows/${id}/${action}`, { method: 'POST', body: '{}' }),
  getReferralCampaigns: async () => unwrap(await companyRequest<Record<string, unknown>[]>('/api/v1/referrals/campaigns')),
  getHiringActions: async () => unwrap(await companyRequest<Record<string, unknown>[]>('/api/v1/recommendations/hiring-actions?size=20')),
};
