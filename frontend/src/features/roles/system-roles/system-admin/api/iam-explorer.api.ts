import { fetchIamJson } from './permissions-governance.api';
import { ensureAdminAuthHeaders } from './system-admin.api';
import type { PagedResult } from '../types/iam-admin.types';
import type {
  AccessSimulationResult,
  AssignmentImpactPreview,
  AssignmentRequestItem,
  AssignmentRequestKind,
  AssignmentRequestStatus,
  EffectiveAccessAnalysis,
  IdentityAccessDetail,
  IdentityClassification,
  IdentityComparison,
  IdentitySummary,
} from '../types/iam-explorer.types';

const BASE = '/api/v1/iam/explorer';

function qs(params: Record<string, string | number | boolean | undefined>): string {
  const s = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== '') s.set(k, String(v));
  });
  const encoded = s.toString();
  return encoded ? `?${encoded}` : '';
}

export const iamExplorerApi = {
  listIdentities(params: {
    tenantId?: number;
    search?: string;
    classification?: IdentityClassification;
    activeOnly?: boolean;
    page?: number;
    size?: number;
  }): Promise<PagedResult<IdentitySummary>> {
    return fetchIamJson<PagedResult<IdentitySummary>>(`${BASE}/identities${qs(params)}`);
  },
  getIdentityDetail(principalId: number, tenantId?: number): Promise<IdentityAccessDetail> {
    return fetchIamJson<IdentityAccessDetail>(`${BASE}/identities/${principalId}${qs({ tenantId })}`);
  },
  compareIdentities(leftPrincipalId: number, rightPrincipalId: number, tenantId?: number): Promise<IdentityComparison> {
    return fetchIamJson<IdentityComparison>(
      `${BASE}/identities/compare${qs({ leftPrincipalId, rightPrincipalId, tenantId })}`,
    );
  },
  analyzeEffectiveAccess(principalId: number, tenantId?: number): Promise<EffectiveAccessAnalysis> {
    return fetchIamJson<EffectiveAccessAnalysis>(`${BASE}/identities/${principalId}/effective-access${qs({ tenantId })}`);
  },
  simulateAccess(payload: {
    principalId: number;
    tenantId?: number | null;
    proposedRoles: string[];
    proposedPermissions: string[];
  }): Promise<AccessSimulationResult> {
    return fetchIamJson<AccessSimulationResult>(`${BASE}/effective-access/simulate`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  async exportEffectiveAccessCsv(principalId: number, tenantId?: number): Promise<string> {
    const headers = await ensureAdminAuthHeaders();
    const res = await fetch(`${BASE}/identities/${principalId}/effective-access/export${qs({ tenantId })}`, { headers });
    if (!res.ok) throw new Error('Effective access export failed');
    return res.text();
  },
  previewAssignmentImpact(payload: {
    targetPrincipalId: number;
    tenantId?: number | null;
    scopeType: string;
    resourceScope?: string;
    requestKind: AssignmentRequestKind;
    targetRoleOrPermission: string;
    expiresAt?: string;
    justification: string;
    correlationId: string;
  }): Promise<AssignmentImpactPreview> {
    return fetchIamJson<AssignmentImpactPreview>(`${BASE}/assignments/impact-preview`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  listAssignmentRequests(params: {
    tenantId?: number;
    principalId?: number;
    status?: AssignmentRequestStatus;
    page?: number;
    size?: number;
  }): Promise<PagedResult<AssignmentRequestItem>> {
    return fetchIamJson<PagedResult<AssignmentRequestItem>>(`${BASE}/assignments/requests${qs(params)}`);
  },
  submitAssignmentRequest(payload: {
    targetPrincipalId: number;
    tenantId?: number | null;
    scopeType: string;
    resourceScope?: string;
    requestKind: AssignmentRequestKind;
    targetRoleOrPermission: string;
    expiresAt?: string;
    justification: string;
    correlationId: string;
  }): Promise<AssignmentRequestItem> {
    return fetchIamJson<AssignmentRequestItem>(`${BASE}/assignments/requests`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  decideAssignmentRequest(
    requestId: number,
    payload: { expectedVersion: number; approve: boolean; reason: string; correlationId: string },
  ): Promise<AssignmentRequestItem> {
    return fetchIamJson<AssignmentRequestItem>(`${BASE}/assignments/requests/${requestId}/decision`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  executeAssignmentRequest(
    requestId: number,
    payload: { expectedVersion: number; reason: string; correlationId: string },
  ): Promise<AssignmentRequestItem> {
    return fetchIamJson<AssignmentRequestItem>(`${BASE}/assignments/requests/${requestId}/execute`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
};
