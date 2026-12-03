export type SodRuleType = 'STATIC_ROLE' | 'STATIC_PERMISSION' | 'DYNAMIC_SESSION' | 'HISTORICAL_TRANSACTION';
export type SodScopeType = 'PLATFORM' | 'COMPANY' | 'RESOURCE';
export type EnforcementMode = 'BLOCK' | 'INVESTIGATE';
export type SodRuleStatus = 'DRAFT' | 'ACTIVE' | 'SUSPENDED' | 'REVOKED';
export type ActionClassification = 'STANDARD' | 'SENSITIVE' | 'PRIVILEGED';
export type DualControlStatus =
  | 'PENDING_APPROVAL'
  | 'APPROVED_READY'
  | 'EXECUTION_BLOCKED'
  | 'EXECUTED'
  | 'REJECTED'
  | 'CANCELLED'
  | 'EXPIRED';
export type ConflictStatus = 'OPEN' | 'UNDER_INVESTIGATION' | 'REMEDIATED' | 'WAIVED_BLOCKED';

export interface SodRule {
  id: number;
  ruleCode: string;
  ruleType: SodRuleType;
  subjectA: string;
  subjectB: string;
  scopeType: SodScopeType;
  tenantId: number | null;
  enforcementMode: EnforcementMode;
  policyVersion: string;
  approvalReference: string;
  status: SodRuleStatus;
  createdBy: number;
  approvedBy: number | null;
  version: number;
  createdAt: string;
}

export interface SensitiveAction {
  id: number;
  actionCode: string;
  actionName: string;
  classification: ActionClassification;
  requiredApprovers: number;
  requiresSecurityGovernance: boolean;
  policyVersion: string;
  status: string;
}

export interface DualControlApproval {
  id: number;
  approverId: number;
  canonicalPersonKey: string;
  approverRole: string;
  securityGovernance: boolean;
  decision: 'APPROVE' | 'REJECT';
  justification: string;
  decidedAt: string;
}

export interface DualControlRequest {
  id: number;
  actionCode: string;
  classification: ActionClassification;
  scopeType: SodScopeType;
  tenantId: number | null;
  resourceType: string | null;
  resourceId: string | null;
  makerId: number;
  targetPrincipalId: number | null;
  issuerId: number | null;
  parametersJson: string;
  intentDigest: string;
  policyVersion: string;
  requiredApprovals: number;
  receivedApprovals: number;
  requiresSecurityGovernance: boolean;
  securityGovernanceApproved: boolean;
  status: DualControlStatus;
  expiresAt: string;
  executedAt: string | null;
  executionResult: string | null;
  securityRevision: number;
  version: number;
  createdAt: string;
  approvals: DualControlApproval[];
}

export interface SodConflict {
  id: number;
  ruleId: number | null;
  conflictType: SodRuleType;
  principalId: number;
  tenantId: number | null;
  dualControlRequestId: number | null;
  subjectA: string;
  subjectB: string;
  status: ConflictStatus;
  detectedAt: string;
  investigatorId: number | null;
  remediationNotes: string | null;
  resolvedAt: string | null;
  version: number;
}

export interface SodHistoryEntry {
  id: number;
  requestId: number | null;
  conflictId: number | null;
  principalId: number | null;
  tenantId: number | null;
  eventType: string;
  previousStatus: string | null;
  newStatus: string;
  actorId: number | null;
  actorUsername: string;
  details: string;
  securityRevision: number;
  createdAt: string;
}

export interface SodDashboard {
  activeRulesCount: number;
  openConflictsCount: number;
  underInvestigationCount: number;
  pendingApprovalCount: number;
  approvedReadyCount: number;
  executionBlockedCount: number;
  executedCount: number;
  rejectedOrExpiredCount: number;
  delegationEnabled: boolean;
  delegationBlockers: string[];
}

export interface Phase09Readiness {
  phase: string;
  implementationReadiness: string;
  productionActivationReadiness: string;
  delegationEnabled: boolean;
  redisEnabled: boolean;
  modules: { module: string; implementationReadiness: string; activationReadiness: string; blockers: string[] }[];
  remainingRecoveryDependencies: string[];
}

export interface SodPage<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
