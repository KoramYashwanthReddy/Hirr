import { fetchIamJson } from './permissions-governance.api';
import { ensureAdminAuthHeaders } from './system-admin.api';
import type { PagedResult } from '../types/iam-admin.types';
import type {
  CatalogSummary,
  MappingImpactPreview,
  MappingProposalItem,
  MatrixChangeRequestItem,
  MatrixChangeRequestStatus,
  PermissionBundleSummary,
  PermissionCatalogDetail,
  PermissionCatalogItem,
  RoleHierarchyComparison,
  RoleHierarchyGraphData,
  RolePermissionMatrixData,
  RoleToRoleComparison,
} from '../types/iam-matrix.types';

const BASE = '/api/v1/iam/matrix';

function qs(params: Record<string, string | number | boolean | undefined>): string {
  const s = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== '') s.set(k, String(v));
  });
  const encoded = s.toString();
  return encoded ? `?${encoded}` : '';
}

export const iamMatrixApi = {
  getCatalogSummary(tenantId?: number): Promise<CatalogSummary> {
    return fetchIamJson<CatalogSummary>(`${BASE}/catalog/summary${qs({ tenantId })}`);
  },
  listPermissions(params: {
    tenantId?: number;
    search?: string;
    domain?: string;
    namespace?: string;
    resource?: string;
    action?: string;
    sensitivity?: string;
    lifecycleStatus?: string;
    protectedOnly?: boolean;
    nonDelegableOnly?: boolean;
    page?: number;
    size?: number;
  }): Promise<PagedResult<PermissionCatalogItem>> {
    return fetchIamJson<PagedResult<PermissionCatalogItem>>(`${BASE}/catalog/permissions${qs(params)}`);
  },
  getPermissionDetail(permissionKey: string, tenantId?: number): Promise<PermissionCatalogDetail> {
    return fetchIamJson<PermissionCatalogDetail>(
      `${BASE}/catalog/permissions/${encodeURIComponent(permissionKey)}${qs({ tenantId })}`,
    );
  },
  listBundles(tenantId?: number): Promise<PermissionBundleSummary[]> {
    return fetchIamJson<PermissionBundleSummary[]>(`${BASE}/catalog/bundles${qs({ tenantId })}`);
  },
  submitPermissionMetadataRequest(payload: {
    tenantId?: number | null;
    permissionKey: string;
    lifecycleStatus: string;
    nonDelegable: boolean;
    conditionalRule?: string;
    dependencyKeys: string[];
    conflictKeys: string[];
    description: string;
    justification: string;
    correlationId: string;
  }): Promise<MatrixChangeRequestItem> {
    return fetchIamJson<MatrixChangeRequestItem>(`${BASE}/catalog/metadata-requests`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  getHierarchyGraph(params: { tenantId?: number; rootRole?: string; maxDepth?: number }): Promise<RoleHierarchyGraphData> {
    return fetchIamJson<RoleHierarchyGraphData>(`${BASE}/hierarchy/graph${qs(params)}`);
  },
  compareHierarchies(leftRole: string, rightRole: string, tenantId?: number): Promise<RoleHierarchyComparison> {
    return fetchIamJson<RoleHierarchyComparison>(`${BASE}/hierarchy/compare${qs({ leftRole, rightRole, tenantId })}`);
  },
  submitHierarchyRequest(payload: {
    tenantId?: number | null;
    inheritingRole: string;
    inheritedRole: string;
    relationshipType: string;
    scope?: string;
    justification: string;
    correlationId: string;
  }): Promise<MatrixChangeRequestItem> {
    return fetchIamJson<MatrixChangeRequestItem>(`${BASE}/hierarchy/requests`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  getMatrix(params: {
    tenantId?: number;
    domain?: string;
    search?: string;
    page?: number;
    size?: number;
  }): Promise<RolePermissionMatrixData> {
    return fetchIamJson<RolePermissionMatrixData>(`${BASE}/grid${qs(params)}`);
  },
  compareRoles(leftRole: string, rightRole: string, tenantId?: number): Promise<RoleToRoleComparison> {
    return fetchIamJson<RoleToRoleComparison>(`${BASE}/compare-roles${qs({ leftRole, rightRole, tenantId })}`);
  },
  previewImpact(payload: {
    tenantId?: number | null;
    items: MappingProposalItem[];
    justification: string;
    correlationId: string;
  }): Promise<MappingImpactPreview> {
    return fetchIamJson<MappingImpactPreview>(`${BASE}/impact-preview`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  listRequests(params: {
    tenantId?: number;
    status?: MatrixChangeRequestStatus;
    page?: number;
    size?: number;
  }): Promise<PagedResult<MatrixChangeRequestItem>> {
    return fetchIamJson<PagedResult<MatrixChangeRequestItem>>(`${BASE}/requests${qs(params)}`);
  },
  submitBulkRequest(payload: {
    tenantId?: number | null;
    items: MappingProposalItem[];
    justification: string;
    correlationId: string;
  }): Promise<MatrixChangeRequestItem> {
    return fetchIamJson<MatrixChangeRequestItem>(`${BASE}/requests/bulk`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  decideRequest(
    requestId: number,
    payload: { expectedVersion: number; approve: boolean; reason: string; correlationId: string },
  ): Promise<MatrixChangeRequestItem> {
    return fetchIamJson<MatrixChangeRequestItem>(`${BASE}/requests/${requestId}/decision`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  publishRequest(
    requestId: number,
    payload: { expectedVersion: number; reason: string; correlationId: string },
  ): Promise<MatrixChangeRequestItem> {
    return fetchIamJson<MatrixChangeRequestItem>(`${BASE}/requests/${requestId}/publish`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  async exportCsv(domain?: string, tenantId?: number): Promise<string> {
    const headers = await ensureAdminAuthHeaders();
    const res = await fetch(`${BASE}/export${qs({ domain, tenantId })}`, { headers });
    if (!res.ok) throw new Error('Matrix export failed');
    return res.text();
  },
};
