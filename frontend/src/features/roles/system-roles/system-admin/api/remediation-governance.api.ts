import { fetchIamJson } from './permissions-governance.api';
import type {
  CreateRemediationCasePayload,
  ExceptionStatus,
  GovernanceExceptionItem,
  PagedRemediationResult,
  RemediationCaseItem,
  RemediationCaseStatus,
  RemediationDashboardData,
  RemediationHistoryItem,
  RequestExceptionPayload,
  RiskAcceptanceItem,
} from '../types/remediation-governance.types';

const BASE = '/api/v1/iam/remediation';

function qs(params: Record<string, string | number | undefined>): string {
  const s = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== '') s.set(k, String(v));
  });
  const encoded = s.toString();
  return encoded ? `?${encoded}` : '';
}

export const remediationGovernanceApi = {
  getDashboard(tenantId?: number): Promise<RemediationDashboardData> {
    return fetchIamJson<RemediationDashboardData>(`${BASE}/dashboard${qs({ tenantId })}`);
  },
  listCases(params: { tenantId?: number; status?: RemediationCaseStatus; page?: number; size?: number }): Promise<PagedRemediationResult<RemediationCaseItem>> {
    return fetchIamJson<PagedRemediationResult<RemediationCaseItem>>(`${BASE}/cases${qs(params)}`);
  },
  createCase(payload: CreateRemediationCasePayload): Promise<RemediationCaseItem> {
    return fetchIamJson<RemediationCaseItem>(`${BASE}/cases`, { method: 'POST', body: JSON.stringify(payload) });
  },
  actOnCase(
    caseId: number,
    action: 'submit-plan' | 'approve-plan' | 'execute' | 'verify' | 'reopen',
    notes: string,
    expectedVersion: number,
  ): Promise<RemediationCaseItem> {
    return fetchIamJson<RemediationCaseItem>(`${BASE}/cases/${caseId}/${action}`, {
      method: 'POST',
      body: JSON.stringify({ notes, expectedVersion }),
    });
  },
  getCaseHistory(caseId: number): Promise<RemediationHistoryItem[]> {
    return fetchIamJson<RemediationHistoryItem[]>(`${BASE}/cases/${caseId}/history`);
  },
  listExceptions(params: { tenantId?: number; status?: ExceptionStatus; page?: number; size?: number }): Promise<PagedRemediationResult<GovernanceExceptionItem>> {
    return fetchIamJson<PagedRemediationResult<GovernanceExceptionItem>>(`${BASE}/exceptions${qs(params)}`);
  },
  requestException(payload: RequestExceptionPayload): Promise<GovernanceExceptionItem> {
    return fetchIamJson<GovernanceExceptionItem>(`${BASE}/exceptions`, { method: 'POST', body: JSON.stringify(payload) });
  },
  decideException(id: number, approved: boolean, notes: string, expectedVersion: number): Promise<GovernanceExceptionItem> {
    return fetchIamJson<GovernanceExceptionItem>(`${BASE}/exceptions/${id}/decide`, {
      method: 'POST',
      body: JSON.stringify({ approved, notes, expectedVersion }),
    });
  },
  revokeException(id: number, notes: string, expectedVersion: number): Promise<GovernanceExceptionItem> {
    return fetchIamJson<GovernanceExceptionItem>(`${BASE}/exceptions/${id}/revoke`, {
      method: 'POST',
      body: JSON.stringify({ notes, expectedVersion }),
    });
  },
  listRiskAcceptances(tenantId?: number): Promise<PagedRemediationResult<RiskAcceptanceItem>> {
    return fetchIamJson<PagedRemediationResult<RiskAcceptanceItem>>(`${BASE}/risk-acceptances${qs({ tenantId, page: 0, size: 50 })}`);
  },
  decideRiskAcceptance(id: number, approved: boolean, notes: string, expectedVersion: number): Promise<RiskAcceptanceItem> {
    return fetchIamJson<RiskAcceptanceItem>(`${BASE}/risk-acceptances/${id}/decide`, {
      method: 'POST',
      body: JSON.stringify({ approved, notes, expectedVersion }),
    });
  },
};
