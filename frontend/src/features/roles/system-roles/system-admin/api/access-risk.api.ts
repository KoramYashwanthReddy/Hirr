import { fetchIamJson } from './permissions-governance.api';
import type {
  CreateRiskPolicyPayload,
  FindingActionPayload,
  FindingStatus,
  PagedRiskResult,
  RiskCategory,
  RiskDashboardData,
  RiskFindingItem,
  RiskHistoryItem,
  RiskPolicyItem,
  RiskScanItem,
  RunRiskScanPayload,
} from '../types/access-risk.types';
import type { AuthorizationActivity } from '../types/authorization-activity.types';

const BASE = '/api/v1/iam/risk';

function buildQuery(params: Record<string, string | number | undefined>): string {
  const qs = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== '') {
      qs.set(k, String(v));
    }
  });
  const encoded = qs.toString();
  return encoded ? `?${encoded}` : '';
}

export const accessRiskApi = {
  getAuthorizationActivity(
    params: { companyId?: number; fromTime: string; toTime: string },
    signal?: AbortSignal,
  ): Promise<AuthorizationActivity> {
    return fetchIamJson<AuthorizationActivity>(
      `/api/v1/iam/analytics/authorization-activity${buildQuery(params)}`,
      { signal },
      params.companyId,
    );
  },
  getDashboard(tenantId?: number): Promise<RiskDashboardData> {
    return fetchIamJson<RiskDashboardData>(`${BASE}/dashboard${buildQuery({ tenantId })}`);
  },
  listPolicies(tenantId?: number): Promise<RiskPolicyItem[]> {
    return fetchIamJson<RiskPolicyItem[]>(`${BASE}/policies${buildQuery({ tenantId })}`);
  },
  createPolicy(payload: CreateRiskPolicyPayload): Promise<RiskPolicyItem> {
    return fetchIamJson<RiskPolicyItem>(`${BASE}/policies`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  listScans(tenantId?: number, page = 0, size = 10): Promise<PagedRiskResult<RiskScanItem>> {
    return fetchIamJson<PagedRiskResult<RiskScanItem>>(
      `${BASE}/scans${buildQuery({ tenantId, page, size })}`,
    );
  },
  runScan(payload: RunRiskScanPayload): Promise<RiskScanItem> {
    return fetchIamJson<RiskScanItem>(`${BASE}/scans`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  listFindings(params: {
    tenantId?: number;
    status?: FindingStatus;
    category?: RiskCategory;
    page?: number;
    size?: number;
  }): Promise<PagedRiskResult<RiskFindingItem>> {
    return fetchIamJson<PagedRiskResult<RiskFindingItem>>(
      `${BASE}/findings${buildQuery(params)}`,
    );
  },
  getFindingHistory(findingId: number): Promise<RiskHistoryItem[]> {
    return fetchIamJson<RiskHistoryItem[]>(`${BASE}/findings/${findingId}/history`);
  },
  actOnFinding(
    findingId: number,
    action:
      | 'assign'
      | 'verify'
      | 'request-remediation'
      | 'approve-remediation'
      | 'execute-remediation'
      | 'false-positive'
      | 'reopen',
    payload: FindingActionPayload,
  ): Promise<RiskFindingItem> {
    return fetchIamJson<RiskFindingItem>(`${BASE}/findings/${findingId}/${action}`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
};
