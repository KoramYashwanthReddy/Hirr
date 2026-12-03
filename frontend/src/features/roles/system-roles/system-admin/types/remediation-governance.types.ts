export type GovernanceScopeType = 'PLATFORM' | 'COMPANY';
export type RemediationSourceType = 'ACCESS_RISK_M48' | 'CERTIFICATION_M47' | 'JML_M46' | 'SOD_M45' | 'COMPLIANCE_M49' | 'MANUAL';
export type TargetType = 'ROLE_ASSIGNMENT' | 'PERMISSION_GRANT' | 'TEMPORAL_ACCESS' | 'PRIVILEGED_SESSION' | 'POLICY_CONTROL';
export type SeverityLevel = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type RemediationCaseStatus =
  | 'OPEN'
  | 'PLAN_SUBMITTED'
  | 'PLAN_APPROVED'
  | 'EXECUTING'
  | 'EXECUTED'
  | 'EXECUTION_BLOCKED'
  | 'VERIFIED_CLOSED'
  | 'ESCALATED'
  | 'REOPENED';
export type ExceptionStatus = 'REQUESTED' | 'APPROVED' | 'ACTIVE' | 'EXPIRED' | 'REVOKED' | 'REJECTED';
export type RiskAcceptanceStatus = 'PENDING_APPROVAL' | 'ACCEPTED' | 'EXPIRED' | 'REVOKED' | 'REJECTED';

export interface RemediationCaseItem {
  id: number;
  caseCode: string;
  sourceType: RemediationSourceType;
  sourceRecordId: number | null;
  principalId: number;
  tenantId: number | null;
  scopeType: GovernanceScopeType;
  targetType: TargetType;
  targetRecordId: number | null;
  canonicalIdentifier: string;
  severity: SeverityLevel;
  ownerId: number | null;
  planSummary: string | null;
  planApprovedBy: number | null;
  executedBy: number | null;
  verifiedBy: number | null;
  dueAt: string;
  escalatedAt: string | null;
  status: RemediationCaseStatus;
  residualRiskNotes: string | null;
  reopenCount: number;
  version: number;
  createdAt: string;
}

export interface CreateRemediationCasePayload {
  sourceType: RemediationSourceType;
  principalId: number;
  scopeType: GovernanceScopeType;
  tenantId?: number;
  targetType: TargetType;
  canonicalIdentifier: string;
  severity: SeverityLevel;
  dueAt: string;
}

export interface GovernanceExceptionItem {
  id: number;
  exceptionCode: string;
  policyReference: string;
  principalId: number;
  tenantId: number | null;
  scopeType: GovernanceScopeType;
  targetType: TargetType;
  canonicalIdentifier: string;
  resourceScope: string;
  requesterId: number;
  businessJustification: string;
  compensatingControl: string;
  evidenceReference: string;
  riskLevel: SeverityLevel;
  status: ExceptionStatus;
  approvedBy: number | null;
  effectiveFrom: string;
  expiresAt: string;
  renewalCount: number;
  version: number;
}

export interface RequestExceptionPayload {
  policyReference: string;
  principalId: number;
  scopeType: GovernanceScopeType;
  tenantId?: number;
  targetType: TargetType;
  canonicalIdentifier: string;
  resourceScope: string;
  businessJustification: string;
  compensatingControl: string;
  evidenceReference: string;
  riskLevel: SeverityLevel;
  effectiveFrom: string;
  expiresAt: string;
}

export interface RiskAcceptanceItem {
  id: number;
  acceptanceCode: string;
  principalId: number;
  tenantId: number | null;
  residualRiskLevel: SeverityLevel;
  businessJustification: string;
  compensatingControl: string;
  status: RiskAcceptanceStatus;
  reviewDueAt: string;
  expiresAt: string;
  version: number;
}

export interface RemediationHistoryItem {
  id: number;
  eventType: string;
  previousStatus: string | null;
  newStatus: string;
  actorUsername: string;
  details: string;
  createdAt: string;
}

export interface RemediationDashboardData {
  openCasesCount: number;
  planApprovedCasesCount: number;
  executedCasesCount: number;
  verifiedClosedCasesCount: number;
  escalatedCasesCount: number;
  requestedExceptionsCount: number;
  activeExceptionsCount: number;
  expiredOrRevokedExceptionsCount: number;
  acceptedRisksCount: number;
  delegationEnabled: boolean;
  redisEnabled: boolean;
  unresolvedRecoveryBlockers: string[];
}

export interface PagedRemediationResult<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
