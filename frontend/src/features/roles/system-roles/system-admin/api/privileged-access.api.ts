import { passwordProof } from '../../../../auth/api/passkeys';
import { fetchIamJson } from './permissions-governance.api';
import type {
  AccessMode,
  CreateEligibilityPayload,
  CreatePamSessionPayload,
  PamDashboard,
  PamDecision,
  PamEligibility,
  PamHistoryEntry,
  PamPage,
  PamSession,
  PamSessionStatus,
  ReviewStatus,
} from '../types/privileged-access.types';

export const privilegedAccessApi = {
  dashboard: (tenantId?: number | null, signal?: AbortSignal) =>
    fetchIamJson<PamDashboard>(
      `/api/v1/iam/pam/dashboard${tenantId ? `?tenantId=${tenantId}` : ''}`,
      { signal },
      tenantId,
    ),
  listEligibilities: (tenantId?: number | null, signal?: AbortSignal) =>
    fetchIamJson<PamPage<PamEligibility>>(
      `/api/v1/iam/pam/eligibilities?size=50${tenantId ? `&tenantId=${tenantId}` : ''}`,
      { signal },
      tenantId,
    ),
  createEligibility: (payload: CreateEligibilityPayload) =>
    fetchIamJson<PamEligibility>(
      '/api/v1/iam/pam/eligibilities',
      { method: 'POST', body: JSON.stringify(payload) },
      payload.tenantId,
    ),
  revokeEligibility: (id: number, reason: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<PamEligibility>(
      `/api/v1/iam/pam/eligibilities/${id}/revoke`,
      { method: 'POST', body: JSON.stringify({ reason, expectedVersion }) },
      tenantId,
    ),
  listSessions: (tenantId?: number | null, status?: PamSessionStatus | '', mode?: AccessMode | '', signal?: AbortSignal) => {
    const params = new URLSearchParams({ size: '50' });
    if (tenantId) params.set('tenantId', String(tenantId));
    if (status) params.set('status', status);
    if (mode) params.set('mode', mode);
    return fetchIamJson<PamPage<PamSession>>(`/api/v1/iam/pam/sessions?${params.toString()}`, { signal }, tenantId);
  },
  requestElevation: (payload: CreatePamSessionPayload, tenantId?: number | null) =>
    fetchIamJson<PamSession>('/api/v1/iam/pam/sessions', { method: 'POST', body: JSON.stringify(payload) }, tenantId),
  approveSession: (id: number, decision: 'APPROVE' | 'REJECT', justification: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<PamSession>(
      `/api/v1/iam/pam/sessions/${id}/approve`,
      { method: 'POST', body: JSON.stringify({ decision, justification, expectedVersion }) },
      tenantId,
    ),
  activateSession: (id: number, stepUpToken: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<PamSession>(
      `/api/v1/iam/pam/sessions/${id}/activate`,
      { method: 'POST', body: JSON.stringify({ stepUpToken, expectedVersion }) },
      tenantId,
    ),
  revokeSession: (id: number, reason: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<PamSession>(
      `/api/v1/iam/pam/sessions/${id}/revoke`,
      { method: 'POST', body: JSON.stringify({ reason, expectedVersion }) },
      tenantId,
    ),
  reviewEmergency: (id: number, reviewStatus: ReviewStatus, findings: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<PamSession>(
      `/api/v1/iam/pam/sessions/${id}/review`,
      { method: 'POST', body: JSON.stringify({ reviewStatus, findings, expectedVersion }) },
      tenantId,
    ),
  evaluateSession: (id: number, tenantId?: number | null) =>
    fetchIamJson<PamDecision>(`/api/v1/iam/pam/sessions/${id}/evaluate`, {}, tenantId),
  sessionHistory: (id: number, tenantId?: number | null) =>
    fetchIamJson<PamHistoryEntry[]>(`/api/v1/iam/pam/sessions/${id}/history`, {}, tenantId),
  verifyStepUp: async (operationScope: string, credential: string, tenantId?: number | null) =>
    fetchIamJson<{ authToken: string; operationScope: string; expiresAt: string }>(
      '/api/v1/support/iam-security/step-up/verify',
      { method: 'POST', body: JSON.stringify({ operationScope, credential, proof: await passwordProof('iam:' + operationScope) }) }, tenantId,
    ),
};
