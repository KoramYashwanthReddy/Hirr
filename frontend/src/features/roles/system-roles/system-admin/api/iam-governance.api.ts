import { fetchIamJson } from './permissions-governance.api';
import type { PagedResult } from '../types/iam-admin.types';
import type {
  BulkApprovalResult,
  GovernanceHubDashboard,
  PersonalAccessRequestItem,
  PolicyChangeRequestItem,
  PolicyRequestKind,
  PolicySimulationResult,
  PolicyVersionComparison,
  PolicyVersionSummary,
  UnifiedApprovalItem,
} from '../types/iam-governance.types';

const BASE = '/api/v1/iam/governance';

export const iamGovernanceApi = {
  getDashboard(tenantId?: number): Promise<GovernanceHubDashboard> {
    const q = tenantId ? `?tenantId=${tenantId}` : '';
    return fetchIamJson<GovernanceHubDashboard>(`${BASE}/dashboard${q}`);
  },
  listUnifiedInbox(tenantId?: number): Promise<UnifiedApprovalItem[]> {
    const q = tenantId ? `?tenantId=${tenantId}` : '';
    return fetchIamJson<UnifiedApprovalItem[]>(`${BASE}/inbox${q}`);
  },
  bulkDecide(payload: {
    items: Array<{ sourceModule: string; requestId: number; expectedVersion: number }>;
    approve: boolean;
    reason: string;
    correlationId: string;
  }): Promise<BulkApprovalResult> {
    return fetchIamJson<BulkApprovalResult>(`${BASE}/inbox/bulk-decision`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  listPolicies(tenantId?: number): Promise<PolicyVersionSummary[]> {
    const q = tenantId ? `?tenantId=${tenantId}` : '';
    return fetchIamJson<PolicyVersionSummary[]>(`${BASE}/policies${q}`);
  },
  comparePolicyVersions(policyKey: string, baseVersion: string, targetVersion: string): Promise<PolicyVersionComparison> {
    const q = new URLSearchParams({ policyKey, baseVersion, targetVersion }).toString();
    return fetchIamJson<PolicyVersionComparison>(`${BASE}/policies/compare?${q}`);
  },
  simulatePolicy(payload: {
    tenantId?: number | null;
    policyKey: string;
    candidateVersion: string;
    subjectRole: string;
    targetPermission: string;
  }): Promise<PolicySimulationResult> {
    return fetchIamJson<PolicySimulationResult>(`${BASE}/policies/simulate`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  listPolicyRequests(tenantId?: number): Promise<PagedResult<PolicyChangeRequestItem>> {
    const q = tenantId ? `?tenantId=${tenantId}&page=0&size=20` : '?page=0&size=20';
    return fetchIamJson<PagedResult<PolicyChangeRequestItem>>(`${BASE}/policies/requests${q}`);
  },
  submitPolicyRequest(payload: {
    tenantId?: number | null;
    requestKind: PolicyRequestKind;
    policyKey: string;
    targetVersion: string;
    conditionsJson?: string;
    justification: string;
    correlationId: string;
  }): Promise<PolicyChangeRequestItem> {
    return fetchIamJson<PolicyChangeRequestItem>(`${BASE}/policies/requests`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  decidePolicyRequest(
    requestId: number,
    payload: { expectedVersion: number; approve: boolean; reason: string; correlationId: string },
  ): Promise<PolicyChangeRequestItem> {
    return fetchIamJson<PolicyChangeRequestItem>(`${BASE}/policies/requests/${requestId}/decision`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  publishPolicyRequest(
    requestId: number,
    payload: { expectedVersion: number; reason: string; correlationId: string },
  ): Promise<PolicyChangeRequestItem> {
    return fetchIamJson<PolicyChangeRequestItem>(`${BASE}/policies/requests/${requestId}/publish`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  listMyAccessRequests(): Promise<PagedResult<PersonalAccessRequestItem>> {
    return fetchIamJson<PagedResult<PersonalAccessRequestItem>>('/api/v1/iam/access-requests?page=0&size=20');
  },
};
