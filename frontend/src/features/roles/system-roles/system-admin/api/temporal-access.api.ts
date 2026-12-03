import { fetchIamJson } from './permissions-governance.api';
import type {
  AccessTier,
  CreateTemporalAccessPayload,
  TemporalAccessDashboard,
  TemporalAccessHistoryEntry,
  TemporalAccessItem,
  TemporalDecisionResult,
  TemporalPageResponse,
  TemporalStatus,
} from '../types/temporal-access.types';

export interface TemporalListQuery {
  tenantId?: number | null;
  status?: TemporalStatus | '';
  tier?: AccessTier | '';
  principalId?: number | null;
  page?: number;
  size?: number;
}

function buildQuery(q: TemporalListQuery): string {
  const params = new URLSearchParams();
  if (q.tenantId) params.set('tenantId', String(q.tenantId));
  if (q.status) params.set('status', q.status);
  if (q.tier) params.set('tier', q.tier);
  if (q.principalId) params.set('principalId', String(q.principalId));
  params.set('page', String(q.page ?? 0));
  params.set('size', String(q.size ?? 25));
  return params.toString();
}

export const temporalAccessApi = {
  dashboard: (tenantId?: number | null, signal?: AbortSignal) =>
    fetchIamJson<TemporalAccessDashboard>(
      `/api/v1/iam/temporal-access/dashboard${tenantId ? `?tenantId=${tenantId}` : ''}`,
      { signal },
      tenantId,
    ),
  list: (query: TemporalListQuery, signal?: AbortSignal) =>
    fetchIamJson<TemporalPageResponse>(`/api/v1/iam/temporal-access?${buildQuery(query)}`, { signal }, query.tenantId),
  history: (id: number, tenantId?: number | null, signal?: AbortSignal) =>
    fetchIamJson<TemporalAccessHistoryEntry[]>(`/api/v1/iam/temporal-access/${id}/history`, { signal }, tenantId),
  evaluate: (id: number, tenantId?: number | null, signal?: AbortSignal) =>
    fetchIamJson<TemporalDecisionResult>(`/api/v1/iam/temporal-access/${id}/evaluate`, { signal }, tenantId),
  create: (payload: CreateTemporalAccessPayload) =>
    fetchIamJson<TemporalAccessItem>(
      '/api/v1/iam/temporal-access',
      { method: 'POST', body: JSON.stringify(payload) },
      payload.tenantId,
    ),
  approve: (id: number, approvalReference: string, expectedVersion: number, justification?: string, tenantId?: number | null) =>
    fetchIamJson<TemporalAccessItem>(
      `/api/v1/iam/temporal-access/${id}/approve`,
      { method: 'POST', body: JSON.stringify({ approvalReference, expectedVersion, justification }) },
      tenantId,
    ),
  reject: (id: number, reason: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<TemporalAccessItem>(
      `/api/v1/iam/temporal-access/${id}/reject`,
      { method: 'POST', body: JSON.stringify({ reason, expectedVersion }) },
      tenantId,
    ),
  renew: (id: number, effectiveFrom: string, expiresAt: string, justification: string, tenantId?: number | null) =>
    fetchIamJson<TemporalAccessItem>(
      `/api/v1/iam/temporal-access/${id}/renew`,
      { method: 'POST', body: JSON.stringify({ effectiveFrom, expiresAt, justification }) },
      tenantId,
    ),
  revoke: (id: number, reason: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<TemporalAccessItem>(
      `/api/v1/iam/temporal-access/${id}/revoke`,
      { method: 'POST', body: JSON.stringify({ reason, expectedVersion }) },
      tenantId,
    ),
  cancel: (id: number, reason: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<TemporalAccessItem>(
      `/api/v1/iam/temporal-access/${id}/cancel`,
      { method: 'POST', body: JSON.stringify({ reason, expectedVersion }) },
      tenantId,
    ),
};
