import { fetchIamJson } from './permissions-governance.api';
import type {
  IdentityCategory,
  JmlCase,
  JmlCaseStatus,
  JmlCaseType,
  JmlDashboard,
  JmlHistoryEntry,
  JmlPage,
  JmlScopeType,
} from '../types/jml-lifecycle.types';

export interface CreateJmlCasePayload {
  caseType: JmlCaseType;
  principalId: number;
  scopeType: JmlScopeType;
  tenantId?: number;
  identityCategory: IdentityCategory;
  department?: string;
  team?: string;
  workspace?: string;
  proposedRoles: string[];
  proposedPermissions: string[];
  effectiveAt: string;
  reassignmentTargetId?: number;
  justification: string;
}

export const jmlLifecycleApi = {
  dashboard: (tenantId?: number | null) =>
    fetchIamJson<JmlDashboard>(`/api/v1/iam/jml/dashboard${tenantId ? `?tenantId=${tenantId}` : ''}`, {}, tenantId),
  listCases: (tenantId?: number | null, caseType?: JmlCaseType | '', status?: JmlCaseStatus | '') => {
    const params = new URLSearchParams({ size: '50' });
    if (tenantId) params.set('tenantId', String(tenantId));
    if (caseType) params.set('caseType', caseType);
    if (status) params.set('status', status);
    return fetchIamJson<JmlPage<JmlCase>>(`/api/v1/iam/jml/cases?${params.toString()}`, {}, tenantId);
  },
  createCase: (payload: CreateJmlCasePayload) =>
    fetchIamJson<JmlCase>('/api/v1/iam/jml/cases', { method: 'POST', body: JSON.stringify(payload) }, payload.tenantId),
  approveCase: (id: number, approvalReference: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<JmlCase>(`/api/v1/iam/jml/cases/${id}/approve`, { method: 'POST', body: JSON.stringify({ approvalReference, expectedVersion }) }, tenantId),
  rejectCase: (id: number, reason: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<JmlCase>(`/api/v1/iam/jml/cases/${id}/reject`, { method: 'POST', body: JSON.stringify({ reason, expectedVersion }) }, tenantId),
  executeCase: (id: number, tenantId?: number | null) =>
    fetchIamJson<JmlCase>(`/api/v1/iam/jml/cases/${id}/execute`, { method: 'POST' }, tenantId),
  verifyCase: (id: number, notes: string, expectedVersion: number, tenantId?: number | null) =>
    fetchIamJson<JmlCase>(`/api/v1/iam/jml/cases/${id}/verify`, { method: 'POST', body: JSON.stringify({ notes, expectedVersion }) }, tenantId),
  caseHistory: (id: number, tenantId?: number | null) =>
    fetchIamJson<JmlHistoryEntry[]>(`/api/v1/iam/jml/cases/${id}/history`, {}, tenantId),
};
