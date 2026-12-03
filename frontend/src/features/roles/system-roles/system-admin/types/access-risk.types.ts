export type RiskCategory =
  | 'EXCESSIVE_PRIVILEGE'
  | 'UNUSED_PERMISSION'
  | 'INACTIVE_ACCOUNT'
  | 'ORPHANED_ASSIGNMENT'
  | 'TERMINATED_MEMBERSHIP'
  | 'PRIVILEGE_ACCUMULATION'
  | 'UNNECESSARY_PRIVILEGED'
  | 'EXPIRED_STALE_AUTHORITY';

export type RiskSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type RiskScopeType = 'PLATFORM' | 'COMPANY';
export type PolicyStatus = 'DRAFT' | 'ACTIVE' | 'SUSPENDED';
export type ScanMode = 'SCHEDULED' | 'ON_DEMAND';
export type ScanStatus = 'RUNNING' | 'COMPLETED' | 'FAILED';
export type TelemetryStatus = 'SUFFICIENT' | 'INSUFFICIENT_TELEMETRY' | 'NOT_APPLICABLE';

export type FindingStatus =
  | 'SUSPECTED'
  | 'VERIFIED'
  | 'INVESTIGATING'
  | 'REMEDIATION_PENDING'
  | 'REMEDIATION_APPROVED'
  | 'REMEDIATION_BLOCKED'
  | 'REMEDIATED'
  | 'RESOLVED_FALSE_POSITIVE'
  | 'REOPENED';

export interface RiskPolicyItem {
  id: number;
  policyCode: string;
  riskCategory: RiskCategory;
  severity: RiskSeverity;
  scopeType: RiskScopeType;
  tenantId: number | null;
  inactivityDays: number | null;
  maxRolesThreshold: number | null;
  excludeServiceAccounts: boolean;
  requireIndependentApproval: boolean;
  autoRemediationEnabled: boolean;
  status: PolicyStatus;
  version: number;
  createdAt: string;
}

export interface CreateRiskPolicyPayload {
  policyCode: string;
  riskCategory: RiskCategory;
  severity: RiskSeverity;
  scopeType: RiskScopeType;
  tenantId?: number;
  inactivityDays?: number;
  maxRolesThreshold?: number;
  excludeServiceAccounts?: boolean;
  requireIndependentApproval?: boolean;
}

export interface RiskScanItem {
  id: number;
  scanCode: string;
  scopeType: RiskScopeType;
  tenantId: number | null;
  scanMode: ScanMode;
  status: ScanStatus;
  findingsDetected: number;
  findingsDeduplicated: number;
  startedAt: string;
  completedAt: string | null;
  errorMessage: string | null;
}

export interface RunRiskScanPayload {
  scopeType: RiskScopeType;
  tenantId?: number;
  idempotencyKey?: string;
}

export interface RiskFindingItem {
  id: number;
  scanId: number;
  policyId: number | null;
  findingFingerprint: string;
  riskCategory: RiskCategory;
  severity: RiskSeverity;
  principalId: number;
  tenantId: number | null;
  targetType: string;
  sourceRecordId: number | null;
  canonicalIdentifier: string;
  telemetryStatus: TelemetryStatus;
  evidenceJson: string;
  recommendedAction: string;
  status: FindingStatus;
  assignedToId: number | null;
  approvedBy: number | null;
  approvedAt: string | null;
  remediatedBy: number | null;
  remediatedAt: string | null;
  verifiedBy: number | null;
  verifiedAt: string | null;
  resolutionNotes: string | null;
  snapshotSecurityRevision: number;
  version: number;
  createdAt: string;
}

export interface FindingActionPayload {
  notes: string;
  assignToUserId?: number;
  expectedVersion: number;
}

export interface RiskHistoryItem {
  id: number;
  findingId: number | null;
  scanId: number | null;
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

export interface RiskDashboardData {
  activePoliciesCount: number;
  suspectedCount: number;
  verifiedCount: number;
  remediationApprovedCount: number;
  remediationBlockedCount: number;
  remediatedCount: number;
  criticalOrHighOpenCount: number;
  insufficientTelemetryCount: number;
  delegationEnabled: boolean;
  delegationBlockers: string[];
}

export interface PagedRiskResult<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
