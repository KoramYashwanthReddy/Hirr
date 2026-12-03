export type PolicyRequestKind = 'POLICY_CREATE' | 'POLICY_UPDATE' | 'POLICY_PUBLISH' | 'POLICY_ROLLBACK';

export type PolicyRequestStatus =
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'PUBLISHED'
  | 'EXECUTION_BLOCKED'
  | 'REJECTED'
  | 'CANCELLED';

export interface GovernanceHubDashboard {
  tenantId: number | null;
  readOnlyActor: boolean;
  activationBlockedByNoGo: boolean;
  policyVersionsCount: number;
  pendingPolicyRequests: number;
  myPendingAccessRequests: number;
  unifiedPendingApprovals: number;
  activePamSessions: number;
  activeTemporalGrants: number;
  activeCertificationCampaigns: number;
  openRemediationCases: number;
  activeGovernanceExceptions: number;
  phase11ImplementationReadiness: string;
  phase11ProductionReadiness: string;
  blockers: string[];
}

export interface PolicyVersionSummary {
  policyKey: string;
  version: string;
  status: string;
  enforcementMode: string;
  scope: string;
  summary: string;
  effectiveInRuntime: boolean;
  updatedAt: string | null;
}

export interface PolicySimulationResult {
  policyKey: string;
  candidateVersion: string;
  isolatedFromLiveRuntime: boolean;
  simulatedOutcome: string;
  conflictWarnings: string[];
  notes: string[];
}

export interface PolicyVersionComparison {
  policyKey: string;
  baseVersion: string;
  targetVersion: string;
  baseStatus: string;
  targetStatus: string;
  differences: string[];
}

export interface PolicyChangeRequestItem {
  id: number;
  requestCode: string;
  tenantId: number | null;
  scopeType: string;
  requestKind: PolicyRequestKind;
  policyKey: string;
  targetVersion: string;
  impactSummary: string;
  justification: string;
  requestedState: string;
  approvedState: string;
  publishedState: string;
  effectiveState: string;
  status: PolicyRequestStatus;
  requesterId: number;
  approverId: number | null;
  executorId: number | null;
  decisionReason: string | null;
  executionBlockerReason: string | null;
  correlationId: string;
  requestedAt: string;
  approvedAt: string | null;
  publishedAt: string | null;
  version: number;
}

export interface UnifiedApprovalItem {
  sourceModule: string;
  requestId: number;
  requestCode: string;
  kind: string;
  targetSummary: string;
  tenantId: number | null;
  requesterId: number;
  status: string;
  version: number;
  requestedAt: string;
}

export interface BulkApprovalResult {
  totalRequested: number;
  succeeded: number;
  failed: number;
  results: string[];
}

export interface PersonalAccessRequestItem {
  id: number;
  requestCode: string;
  scopeType: string;
  status: string;
  justification: string;
  version: number;
}
