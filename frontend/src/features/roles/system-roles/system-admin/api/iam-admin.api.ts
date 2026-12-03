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

function qs(params: Record<string, string | number | boolean | undefined>): string {
  const s = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== '') {
      s.set(k, String(v));
    }
  });
  const encoded = s.toString();
  return encoded ? `?${encoded}` : '';
}

export const iamAdminApi = {
  getCapabilities(): Promise<RoleCapabilitySummary> {
    return fetchIamJson<RoleCapabilitySummary>(`${BASE}/capabilities`);
  },
  getDashboard(tenantId?: number): Promise<IamAdminDashboardData> {
    return fetchIamJson<IamAdminDashboardData>(`${BASE}/dashboard${qs({ tenantId })}`);
  },
  listRoles(params: {
    tenantId?: number;
    search?: string;
    scopeType?: string;
    classification?: string;
    lifecycle?: string;
    protectedOnly?: boolean;
    sortBy?: string;
    sortDir?: string;
    page?: number;
    size?: number;
  }): Promise<PagedResult<SystemRoleSummary>> {
    return fetchIamJson<PagedResult<SystemRoleSummary>>(`${BASE}/roles${qs(params)}`);
  },
  getRoleDetail(roleId: number, tenantId?: number): Promise<SystemRoleDetailData> {
    return fetchIamJson<SystemRoleDetailData>(`${BASE}/roles/${roleId}${qs({ tenantId })}`);
  },
  previewImpact(roleId: number, operation: string, tenantId?: number): Promise<RoleImpactAssessment> {
    return fetchIamJson<RoleImpactAssessment>(`${BASE}/roles/${roleId}/impact${qs({ operation, tenantId })}`);
  },
  compareVersions(
    roleId: number,
    baseRevision: number,
    targetRevision: number,
    tenantId?: number,
  ): Promise<RoleVersionComparison> {
    return fetchIamJson<RoleVersionComparison>(
      `${BASE}/roles/${roleId}/versions/compare${qs({ baseRevision, targetRevision, tenantId })}`,
    );
  },
  listAssignedIdentities(
    roleId: number,
    page = 0,
    size = 15,
    tenantId?: number,
  ): Promise<PagedResult<AssignedIdentitySummary>> {
    return fetchIamJson<PagedResult<AssignedIdentitySummary>>(
      `${BASE}/roles/${roleId}/identities${qs({ page, size, tenantId })}`,
    );
  },
  listChangeRequests(params: {
    tenantId?: number;
    status?: RoleChangeRequestStatus;
    targetRoleId?: number;
    page?: number;
    size?: number;
  }): Promise<PagedResult<RoleChangeRequestItem>> {
    return fetchIamJson<PagedResult<RoleChangeRequestItem>>(`${BASE}/role-requests${qs(params)}`);
  },
  submitCreateRequest(payload: {
    namespace: string;
    roleCode: string;
    tenantId?: number | null;
    classification: string;
    owner: string;
    provenance: string;
    description: string;
    protectedRole: boolean;
    justification: string;
    correlationId: string;
  }): Promise<RoleChangeRequestItem> {
    return fetchIamJson<RoleChangeRequestItem>(`${BASE}/role-requests`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  submitCloneRequest(
    roleId: number,
    payload: {
      namespace: string;
      roleCode: string;
      tenantId?: number | null;
      classification?: string;
      owner?: string;
      provenance: string;
      description?: string;
      protectedRole: boolean;
      justification: string;
      correlationId: string;
    },
  ): Promise<RoleChangeRequestItem> {
    return fetchIamJson<RoleChangeRequestItem>(`${BASE}/roles/${roleId}/clone-requests`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  submitMetadataRequest(
    roleId: number,
    payload: {
      expectedRoleVersion: number;
      description: string;
      provenance: string;
      justification: string;
      correlationId: string;
    },
  ): Promise<RoleChangeRequestItem> {
    return fetchIamJson<RoleChangeRequestItem>(`${BASE}/roles/${roleId}/metadata-requests`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  submitLifecycleRequest(
    roleId: number,
    payload: {
      expectedRoleVersion: number;
      targetLifecycle: string;
      justification: string;
      correlationId: string;
    },
  ): Promise<RoleChangeRequestItem> {
    return fetchIamJson<RoleChangeRequestItem>(`${BASE}/roles/${roleId}/lifecycle-requests`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  decideRequest(
    requestId: number,
    payload: { expectedVersion: number; approve: boolean; reason: string; correlationId: string },
  ): Promise<RoleChangeRequestItem> {
    return fetchIamJson<RoleChangeRequestItem>(`${BASE}/role-requests/${requestId}/decision`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  publishRequest(
    requestId: number,
    payload: { expectedVersion: number; reason: string; correlationId: string },
  ): Promise<RoleChangeRequestItem> {
    return fetchIamJson<RoleChangeRequestItem>(`${BASE}/role-requests/${requestId}/publish`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  listActivity(params: { tenantId?: number; targetId?: string; page?: number; size?: number }): Promise<PagedResult<ActivityItem>> {
    return fetchIamJson<PagedResult<ActivityItem>>(`${BASE}/activity${qs(params)}`);
  },
};
