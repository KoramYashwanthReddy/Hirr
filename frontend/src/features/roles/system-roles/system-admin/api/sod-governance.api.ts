import { fetchIamJson } from './permissions-governance.api';
import type {
  ConflictStatus,
  DualControlRequest,
  DualControlStatus,
  EnforcementMode,
  Phase09Readiness,
  SensitiveAction,
  SodConflict,
  SodDashboard,
  SodHistoryEntry,
  SodPage,
  SodRule,
  SodRuleType,
  SodScopeType,
} from '../types/sod-governance.types';

export interface CreateSodRulePayload {
  ruleCode: string;
  ruleType: SodRuleType;
  subjectA: string;
  subjectB: string;
  scopeType: SodScopeType;
  tenantId?: number;
  enforcementMode: EnforcementMode;
  policyVersion: string;
  approvalReference: string;
}

export interface CreateDualControlPayload {
  actionCode: string;
  scopeType: SodScopeType;
  tenantId?: number;
  targetPrincipalId?: number;
  parametersJson: string;
  policyVersion: string;
}

export const sodGovernanceApi = {
  dashboard: (tenantId?: number | null) =>
    fetchIamJson<SodDashboard>(`/api/v1/iam/sod/dashboard${tenantId ? `?tenantId=${tenantId}` : ''}`, {}, tenantId),
  phase09Readiness: () =>
    fetchIamJson<Phase09Readiness>('/api/v1/iam/sod/phase09-readiness', {}),
  listActions: () =>
    fetchIamJson<SensitiveAction[]>('/api/v1/iam/sod/actions', {}),
  listRules: (tenantId?: number | null) =>
    fetchIamJson<SodPage<SodRule>>(`/api/v1/iam/sod/rules?size=50${tenantId ? `&tenantId=${tenantId}` : ''}`, {}, tenantId),
  createRule: (payload: CreateSodRulePayload) =>
    fetchIamJson<SodRule>('/api/v1/iam/sod/rules', { method: 'POST', body: JSON.stringify(payload) }, payload.tenantId),
  listRequests: (tenantId?: number | null, status?: DualControlStatus | '') => {
    const params = new URLSearchParams({ size: '50' });
    if (tenantId) params.set('tenantId', String(tenantId));
    if (status) params.set('status', status);
    return fetchIamJson<SodPage<DualControlRequest>>(`/api/v1/iam/sod/requests?${params.toString()}`, {}, tenantId);
  },
  createRequest: (payload: CreateDualControlPayload) =>
    fetchIamJson<DualControlRequest>('/api/v1/iam/sod/requests', { method: 'POST', body: JSON.stringify(payload) }, payload.tenantId),
  approveRequest: (id: number, decision: 'APPROVE' | 'REJECT', justification: string, expectedIntentDigest: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<DualControlRequest>(
      `/api/v1/iam/sod/requests/${id}/approve`,
      { method: 'POST', body: JSON.stringify({ decision, justification, expectedIntentDigest, expectedVersion }) },
      tenantId,
    ),
  executeRequest: (id: number, expectedIntentDigest: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<DualControlRequest>(
      `/api/v1/iam/sod/requests/${id}/execute`,
      { method: 'POST', body: JSON.stringify({ expectedIntentDigest, expectedVersion }) },
      tenantId,
    ),
  requestHistory: (id: number, tenantId?: number | null) =>
    fetchIamJson<SodHistoryEntry[]>(`/api/v1/iam/sod/requests/${id}/history`, {}, tenantId),
  listConflicts: (tenantId?: number | null) =>
    fetchIamJson<SodPage<SodConflict>>(`/api/v1/iam/sod/conflicts?size=50${tenantId ? `&tenantId=${tenantId}` : ''}`, {}, tenantId),
  remediateConflict: (id: number, targetStatus: ConflictStatus, notes: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<SodConflict>(
      `/api/v1/iam/sod/conflicts/${id}/remediate`,
      { method: 'POST', body: JSON.stringify({ targetStatus, notes, expectedVersion }) },
      tenantId,
    ),
};
