import { fetchIamJson } from '../../../system-roles/system-admin/api/permissions-governance.api';
import type { PagedResult } from '../../../system-roles/system-admin/types/iam-admin.types';
import type {
  AuthorizedCompanySummary,
  CompanyAccessDashboard,
  CompanyCustomRoleItem,
  CompanyGovernanceRequestItem,
  CompanyMemberItem,
  CompanyRequestKind,
  OrgComparison,
  OrgUnitItem,
  OrgUnitMemberItem,
  OrgUnitType,
} from '../types/iam-company.types';

const BASE = '/api/v1/iam/company';

export const iamCompanyApi = {
  listAuthorizedCompanies(): Promise<AuthorizedCompanySummary[]> {
    return fetchIamJson<AuthorizedCompanySummary[]>(`${BASE}/authorized-companies`);
  },
  getDashboard(tenantId: number): Promise<CompanyAccessDashboard> {
    return fetchIamJson<CompanyAccessDashboard>(`${BASE}/${tenantId}/dashboard`);
  },
  listMembers(tenantId: number, search?: string, page = 0): Promise<PagedResult<CompanyMemberItem>> {
    const q = new URLSearchParams({ page: String(page), size: '20' });
    if (search) q.set('search', search);
    return fetchIamJson<PagedResult<CompanyMemberItem>>(`${BASE}/${tenantId}/members?${q.toString()}`);
  },
  submitMembershipLifecycleRequest(
    tenantId: number,
    payload: { targetPrincipalId: number; requestKind: CompanyRequestKind; justification: string; correlationId: string },
  ): Promise<CompanyGovernanceRequestItem> {
    return fetchIamJson<CompanyGovernanceRequestItem>(`${BASE}/${tenantId}/members/lifecycle-requests`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  submitOwnershipTransferRequest(
    tenantId: number,
    payload: { proposedOwnerPrincipalId: number; justification: string; correlationId: string },
  ): Promise<CompanyGovernanceRequestItem> {
    return fetchIamJson<CompanyGovernanceRequestItem>(`${BASE}/${tenantId}/ownership-transfer-requests`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  listCustomRoles(tenantId: number): Promise<CompanyCustomRoleItem[]> {
    return fetchIamJson<CompanyCustomRoleItem[]>(`${BASE}/${tenantId}/custom-roles`);
  },
  submitCustomRoleRequest(
    tenantId: number,
    kind: CompanyRequestKind,
    payload: {
      roleCode: string;
      name: string;
      classification: string;
      description: string;
      permissionKeys: string[];
      sourceRoleCode?: string;
      justification: string;
      correlationId: string;
    },
  ): Promise<CompanyGovernanceRequestItem> {
    return fetchIamJson<CompanyGovernanceRequestItem>(`${BASE}/${tenantId}/custom-roles/requests?kind=${kind}`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  listOrgUnits(tenantId: number): Promise<OrgUnitItem[]> {
    return fetchIamJson<OrgUnitItem[]>(`${BASE}/${tenantId}/org-units`);
  },
  createOrgUnit(
    tenantId: number,
    payload: {
      parentUnitId?: number | null;
      unitType: OrgUnitType;
      unitCode: string;
      name: string;
      description?: string;
      correlationId: string;
    },
  ): Promise<OrgUnitItem> {
    return fetchIamJson<OrgUnitItem>(`${BASE}/${tenantId}/org-units`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  reparentOrgUnit(
    tenantId: number,
    unitId: number,
    parentUnitId: number | null,
    correlationId: string,
  ): Promise<OrgUnitItem> {
    const q = new URLSearchParams({ correlationId });
    if (parentUnitId !== null) q.set('parentUnitId', String(parentUnitId));
    return fetchIamJson<OrgUnitItem>(`${BASE}/${tenantId}/org-units/${unitId}/reparent?${q.toString()}`, {
      method: 'POST',
    });
  },
  listOrgUnitMembers(tenantId: number, unitId: number): Promise<OrgUnitMemberItem[]> {
    return fetchIamJson<OrgUnitMemberItem[]>(`${BASE}/${tenantId}/org-units/${unitId}/members`);
  },
  assignOrgMember(
    tenantId: number,
    unitId: number,
    payload: { principalId: number; orgRole: string; correlationId: string },
  ): Promise<OrgUnitMemberItem> {
    return fetchIamJson<OrgUnitMemberItem>(`${BASE}/${tenantId}/org-units/${unitId}/members`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  transferOrgMember(
    tenantId: number,
    payload: { sourceUnitId: number; targetUnitId: number; principalId: number; orgRole: string; correlationId: string },
  ): Promise<OrgUnitMemberItem> {
    return fetchIamJson<OrgUnitMemberItem>(`${BASE}/${tenantId}/org-units/transfer`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  compareOrgUnits(tenantId: number, leftUnitId: number, rightUnitId: number): Promise<OrgComparison> {
    return fetchIamJson<OrgComparison>(`${BASE}/${tenantId}/org-units/compare?leftUnitId=${leftUnitId}&rightUnitId=${rightUnitId}`);
  },
  listRequests(tenantId: number): Promise<PagedResult<CompanyGovernanceRequestItem>> {
    return fetchIamJson<PagedResult<CompanyGovernanceRequestItem>>(`${BASE}/${tenantId}/requests?page=0&size=20`);
  },
  decideRequest(
    tenantId: number,
    requestId: number,
    payload: { expectedVersion: number; approve: boolean; reason: string; correlationId: string },
  ): Promise<CompanyGovernanceRequestItem> {
    return fetchIamJson<CompanyGovernanceRequestItem>(`${BASE}/${tenantId}/requests/${requestId}/decision`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  executeRequest(
    tenantId: number,
    requestId: number,
    payload: { expectedVersion: number; reason: string; correlationId: string },
  ): Promise<CompanyGovernanceRequestItem> {
    return fetchIamJson<CompanyGovernanceRequestItem>(`${BASE}/${tenantId}/requests/${requestId}/execute`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
};
