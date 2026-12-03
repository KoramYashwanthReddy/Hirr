import { fetchIamJson } from './permissions-governance.api';
import type {
  CampaignStatus,
  CampaignType,
  CertCampaign,
  CertDashboard,
  CertHistoryEntry,
  CertItem,
  CertPage,
  CertScopeType,
  OverduePolicy,
  ReviewDecision,
} from '../types/certification.types';

export interface CreateCampaignPayload {
  campaignCode: string;
  title: string;
  campaignType: CampaignType;
  scopeType: CertScopeType;
  tenantId?: number;
  department?: string;
  workspace?: string;
  scheduledStartAt: string;
  dueAt: string;
  overduePolicy: OverduePolicy;
}

export const certificationApi = {
  dashboard: (tenantId?: number | null) =>
    fetchIamJson<CertDashboard>(`/api/v1/iam/certification/dashboard${tenantId ? `?tenantId=${tenantId}` : ''}`, {}, tenantId),
  listCampaigns: (tenantId?: number | null, status?: CampaignStatus | '') => {
    const params = new URLSearchParams({ size: '50' });
    if (tenantId) params.set('tenantId', String(tenantId));
    if (status) params.set('status', status);
    return fetchIamJson<CertPage<CertCampaign>>(`/api/v1/iam/certification/campaigns?${params.toString()}`, {}, tenantId);
  },
  createCampaign: (payload: CreateCampaignPayload) =>
    fetchIamJson<CertCampaign>('/api/v1/iam/certification/campaigns', { method: 'POST', body: JSON.stringify(payload) }, payload.tenantId),
  launchCampaign: (id: number, defaultReviewerId: number, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<CertCampaign>(
      `/api/v1/iam/certification/campaigns/${id}/launch`,
      { method: 'POST', body: JSON.stringify({ defaultReviewerId, expectedVersion }) },
      tenantId,
    ),
  completeCampaign: (id: number, tenantId?: number | null) =>
    fetchIamJson<CertCampaign>(`/api/v1/iam/certification/campaigns/${id}/complete`, { method: 'POST' }, tenantId),
  listItems: (campaignId: number, decision?: ReviewDecision | '', tenantId?: number | null) => {
    const params = new URLSearchParams({ size: '50' });
    if (decision) params.set('decision', decision);
    return fetchIamJson<CertPage<CertItem>>(`/api/v1/iam/certification/campaigns/${campaignId}/items?${params.toString()}`, {}, tenantId);
  },
  decideItem: (itemId: number, decision: ReviewDecision, justification: string, expectedVersion: number, escalateToReviewerId?: number, tenantId?: number | null) =>
    fetchIamJson<CertItem>(
      `/api/v1/iam/certification/items/${itemId}/decide`,
      { method: 'POST', body: JSON.stringify({ decision, justification, escalateToReviewerId, expectedVersion }) },
      tenantId,
    ),
  bulkDecide: (entries: { itemId: number; expectedVersion: number }[], decision: ReviewDecision, justification: string, tenantId?: number | null) =>
    fetchIamJson<CertItem[]>(
      '/api/v1/iam/certification/items/bulk-decide',
      { method: 'POST', body: JSON.stringify({ items: entries, decision, justification }) },
      tenantId,
    ),
  history: (campaignId: number, tenantId?: number | null) =>
    fetchIamJson<CertHistoryEntry[]>(`/api/v1/iam/certification/campaigns/${campaignId}/history`, {}, tenantId),
};
