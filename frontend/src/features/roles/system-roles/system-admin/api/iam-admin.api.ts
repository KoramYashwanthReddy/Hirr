import { fetchIamJson } from './permissions-governance.api';
import type {
  AssignedIdentitySummary,
  IamAdminDashboardData,
  PagedResult,
  RoleCapabilitySummary,
  RoleChangeRequestItem,
  RoleChangeRequestStatus,
  RoleImpactAssessment,
  RoleVersionComparison,
  SystemRoleDetailData,
  SystemRoleSummary,
  ActivityItem,
} from '../types/iam-admin.types';

const BASE = '/api/v1/iam/admin';

function postIam<T>(path: string, payload: unknown): Promise<T> {
  return fetchIamJson<T>(path, { method: 'POST', body: JSON.stringify(payload) });
}

function qs(params: Record<string, string | number | boolean | undefined>): string {
  const s = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== '') s.set(k, String(v)); });
  const encoded = s.toString();
  return encoded ? `?${encoded}` : '';
}

export const iamAdminApi = {
  getCapabilities: () => fetchIamJson<RoleCapabilitySummary>(`${BASE}/capabilities`),
  getDashboard: (tenantId?: number) => fetchIamJson<IamAdminDashboardData>(`${BASE}/dashboard${qs({ tenantId })}`),
  listRoles: (params: { tenantId?: number; search?: string; scopeType?: string; classification?: string; lifecycle?: string; protectedOnly?: boolean; sortBy?: string; sortDir?: string; page?: number; size?: number }) =>
    fetchIamJson<PagedResult<SystemRoleSummary>>(`${BASE}/roles${qs(params)}`),
  getRoleDetail: (roleId: number, tenantId?: number) => fetchIamJson<SystemRoleDetailData>(`${BASE}/roles/${roleId}${qs({ tenantId })}`),
  previewImpact: (roleId: number, operation: string, tenantId?: number) => fetchIamJson<RoleImpactAssessment>(`${BASE}/roles/${roleId}/impact${qs({ operation, tenantId })}`),
  compareVersions: (roleId: number, baseRevision: number, targetRevision: number, tenantId?: number) =>
    fetchIamJson<RoleVersionComparison>(`${BASE}/roles/${roleId}/versions/compare${qs({ baseRevision, targetRevision, tenantId })}`),
  listAssignedIdentities: (roleId: number, page = 0, size = 15, tenantId?: number) =>
    fetchIamJson<PagedResult<AssignedIdentitySummary>>(`${BASE}/roles/${roleId}/identities${qs({ page, size, tenantId })}`),
  listChangeRequests: (params: { tenantId?: number; status?: RoleChangeRequestStatus; targetRoleId?: number; page?: number; size?: number }) =>
    fetchIamJson<PagedResult<RoleChangeRequestItem>>(`${BASE}/role-requests${qs(params)}`),
  submitCreateRequest: (payload: { namespace: string; roleCode: string; tenantId?: number | null; classification: string; owner: string; provenance: string; description: string; protectedRole: boolean; justification: string; correlationId: string }) =>
    postIam<RoleChangeRequestItem>(`${BASE}/role-requests`, payload),
  submitCloneRequest: (roleId: number, payload: { namespace: string; roleCode: string; tenantId?: number | null; classification?: string; owner?: string; provenance: string; description?: string; protectedRole: boolean; justification: string; correlationId: string }) =>
    postIam<RoleChangeRequestItem>(`${BASE}/roles/${roleId}/clone-requests`, payload),
  submitMetadataRequest: (roleId: number, payload: { expectedRoleVersion: number; description: string; provenance: string; justification: string; correlationId: string }) =>
    postIam<RoleChangeRequestItem>(`${BASE}/roles/${roleId}/metadata-requests`, payload),
  submitLifecycleRequest: (roleId: number, payload: { expectedRoleVersion: number; targetLifecycle: string; justification: string; correlationId: string }) =>
    postIam<RoleChangeRequestItem>(`${BASE}/roles/${roleId}/lifecycle-requests`, payload),
  decideRequest: (requestId: number, payload: { expectedVersion: number; approve: boolean; reason: string; correlationId: string }) =>
    postIam<RoleChangeRequestItem>(`${BASE}/role-requests/${requestId}/decision`, payload),
  publishRequest: (requestId: number, payload: { expectedVersion: number; reason: string; correlationId: string }) =>
    postIam<RoleChangeRequestItem>(`${BASE}/role-requests/${requestId}/publish`, payload),
  listActivity: (params: { tenantId?: number; targetId?: string; page?: number; size?: number }) =>
    fetchIamJson<PagedResult<ActivityItem>>(`${BASE}/activity${qs(params)}`),
};
