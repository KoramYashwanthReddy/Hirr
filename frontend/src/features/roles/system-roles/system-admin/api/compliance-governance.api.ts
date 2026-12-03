import { fetchIamJson } from './permissions-governance.api';
import type {
  ComplianceControlItem,
  ComplianceDashboardData,
  ComplianceEvidenceItem,
  ComplianceHistoryItem,
  CompliancePolicyItem,
  CreateComplianceControlPayload,
  CreateCompliancePolicyPayload,
  EffectivenessStatus,
  EvidenceStatus,
  FrameworkCode,
  ImplementationState,
  PagedComplianceResult,
  SourceModule,
} from '../types/compliance-governance.types';

const BASE = '/api/v1/iam/compliance';

function qs(params: Record<string, string | number | undefined>): string {
  const s = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== '') s.set(k, String(v));
  });
  const encoded = s.toString();
  return encoded ? `?${encoded}` : '';
}

export const complianceGovernanceApi = {
  getDashboard(tenantId?: number): Promise<ComplianceDashboardData> {
    return fetchIamJson<ComplianceDashboardData>(`${BASE}/dashboard${qs({ tenantId })}`);
  },
  listPolicies(tenantId?: number): Promise<CompliancePolicyItem[]> {
    return fetchIamJson<CompliancePolicyItem[]>(`${BASE}/policies${qs({ tenantId })}`);
  },
  createPolicy(payload: CreateCompliancePolicyPayload): Promise<CompliancePolicyItem> {
    return fetchIamJson<CompliancePolicyItem>(`${BASE}/policies`, { method: 'POST', body: JSON.stringify(payload) });
  },
  approvePolicy(id: number, expectedVersion: number): Promise<CompliancePolicyItem> {
    return fetchIamJson<CompliancePolicyItem>(`${BASE}/policies/${id}/approve?expectedVersion=${expectedVersion}`, { method: 'POST' });
  },
  listControls(params: {
    tenantId?: number;
    frameworkCode?: FrameworkCode;
    state?: ImplementationState;
    page?: number;
    size?: number;
  }): Promise<PagedComplianceResult<ComplianceControlItem>> {
    return fetchIamJson<PagedComplianceResult<ComplianceControlItem>>(`${BASE}/controls${qs(params)}`);
  },
  createControl(payload: CreateComplianceControlPayload): Promise<ComplianceControlItem> {
    return fetchIamJson<ComplianceControlItem>(`${BASE}/controls`, { method: 'POST', body: JSON.stringify(payload) });
  },
  listEvidence(params: {
    tenantId?: number;
    controlId?: number;
    status?: EvidenceStatus;
    page?: number;
    size?: number;
  }): Promise<PagedComplianceResult<ComplianceEvidenceItem>> {
    return fetchIamJson<PagedComplianceResult<ComplianceEvidenceItem>>(`${BASE}/evidence${qs(params)}`);
  },
  collectEvidence(controlId: number, sourceModule: SourceModule): Promise<ComplianceEvidenceItem> {
    return fetchIamJson<ComplianceEvidenceItem>(`${BASE}/evidence/collect`, {
      method: 'POST',
      body: JSON.stringify({ controlId, sourceModule, freshnessDays: 30 }),
    });
  },
  validateEvidence(id: number, approved: boolean, notes: string, expectedVersion: number): Promise<ComplianceEvidenceItem> {
    return fetchIamJson<ComplianceEvidenceItem>(`${BASE}/evidence/${id}/validate`, {
      method: 'POST',
      body: JSON.stringify({ approved, notes, expectedVersion }),
    });
  },
  toggleLegalHold(id: number, enabled: boolean, reason: string, expectedVersion: number): Promise<ComplianceEvidenceItem> {
    return fetchIamJson<ComplianceEvidenceItem>(`${BASE}/evidence/${id}/legal-hold`, {
      method: 'POST',
      body: JSON.stringify({ enabled, reason, expectedVersion }),
    });
  },
  assessControl(controlId: number, effectivenessResult: EffectivenessStatus, gapSummary?: string): Promise<unknown> {
    return fetchIamJson(`${BASE}/assessments`, {
      method: 'POST',
      body: JSON.stringify({ controlId, effectivenessResult, gapSummary }),
    });
  },
  exportPackage(controlId: number): Promise<{ packageDigest: string; evidenceCount: number }> {
    return fetchIamJson(`${BASE}/controls/${controlId}/export`);
  },
  getHistory(controlId: number): Promise<ComplianceHistoryItem[]> {
    return fetchIamJson<ComplianceHistoryItem[]>(`${BASE}/controls/${controlId}/history`);
  },
};
