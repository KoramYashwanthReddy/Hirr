export type IdentityClassification = 'HUMAN' | 'ADMINISTRATIVE' | 'SERVICE_ACCOUNT' | 'MACHINE';

export type EffectiveDecisionState = 'ALLOW' | 'DENY' | 'CONDITIONAL' | 'UNRESOLVED' | 'NOT_ASSIGNED';

export type AssignmentRequestKind =
  | 'ROLE_ASSIGNMENT'
  | 'PERMISSION_GRANT'
  | 'BULK_ASSIGNMENT'
  | 'RENEWAL'
  | 'REVOCATION';

export type AssignmentRequestStatus =
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'ACTIVE'
  | 'PROVISIONING_BLOCKED'
  | 'EXPIRED'
  | 'REVOKED'
  | 'REJECTED'
  | 'CANCELLED';

export interface IdentitySummary {
  principalId: number;
  displayName: string;
  maskedEmail: string;
  primaryRole: string;
  classification: IdentityClassification;
  active: boolean;
  deleted: boolean;
  department: string | null;
  title: string | null;
  activeRoleAssignments: number;
  companyMemberships: number;
  openRiskFindings: number;
}

export interface CompanyMembershipSummary {
  companyId: number | null;
  companyName: string;
  companyRole: string;
  status: string;
}

export interface RoleAssignmentDetail {
  id: number | null;
  canonicalRole: string;
  scopeType: string;
  tenantId: number | null;
  status: string;
  source: string;
  inherited: boolean;
  inheritedFrom: string | null;
  effectiveAt: string | null;
}

export interface TemporalOrPamSummary {
  kind: string;
  referenceCode: string;
  target: string;
  status: string;
  expiresAt: string | null;
}

export interface IdentityAuditItem {
  eventCode: string;
  actorIdMasked: string;
  actorRole: string;
  actionType: string;
  targetId: string;
  outcome: string;
  reason: string;
  occurredAt: string;
}

export interface AssignmentRequestItem {
  id: number;
  requestCode: string;
  requestKind: AssignmentRequestKind;
  targetPrincipalId: number;
  tenantId: number | null;
  scopeType: string;
  resourceScope: string | null;
  targetRoleOrPermission: string;
  impactSummary: string;
  sodWarnings: string[];
  grantBoundaryStatus: string;
  justification: string;
  expiresAt: string | null;
  requestedState: string;
  approvedState: string;
  provisioningState: string;
  effectiveState: string;
  status: AssignmentRequestStatus;
  requesterId: number;
  approverId: number | null;
  executorId: number | null;
  decisionReason: string | null;
  executionBlockerReason: string | null;
  correlationId: string;
  requestedAt: string;
  approvedAt: string | null;
  executedAt: string | null;
  version: number;
}

export interface IdentityAccessDetail {
  summary: IdentitySummary;
  workLocation: string | null;
  timezone: string | null;
  memberships: CompanyMembershipSummary[];
  roleAssignments: RoleAssignmentDetail[];
  temporalAndPrivilegedAccess: TemporalOrPamSummary[];
  openSodConflicts: number;
  openRiskFindings: number;
  pendingRequests: AssignmentRequestItem[];
  accessHistory: IdentityAuditItem[];
}

export interface IdentityComparison {
  leftPrincipalId: number;
  rightPrincipalId: number;
  sharedRoles: string[];
  onlyLeftRoles: string[];
  onlyRightRoles: string[];
  sharedPermissions: string[];
  onlyLeftPermissions: string[];
  onlyRightPermissions: string[];
}

export interface EffectivePermissionEntry {
  permissionKey: string;
  domain: string;
  namespace: string;
  decisionState: EffectiveDecisionState;
  direct: boolean;
  inherited: boolean;
  inheritancePath: string[];
  explicitDeny: boolean;
  conditional: boolean;
  protectedPermission: boolean;
  scopeType: string;
  tenantId: number | null;
  sourceReference: string | null;
  explanation: string;
  expiresAt: string | null;
}

export interface EffectiveAccessAnalysis {
  principalId: number;
  maskedEmail: string;
  tenantId: number | null;
  scopeType: string;
  resolutionStatus: string;
  policyVersion: string;
  authorizationRevision: string;
  evidenceCompleteness: string;
  authoritativeAllowBlockedByNoGo: boolean;
  groupedByDomain: Record<string, EffectivePermissionEntry[]>;
  entries: EffectivePermissionEntry[];
  evaluationNotes: string[];
}

export interface AccessSimulationResult {
  principalId: number;
  currentAllowKeys: string[];
  proposedAllowKeys: string[];
  newlyGrantedKeys: string[];
  blockedOrDeniedKeys: string[];
  warnings: string[];
}

export interface AssignmentImpactPreview {
  targetPrincipalId: number;
  targetRoleOrPermission: string;
  protectedTarget: boolean;
  selfAssignment: boolean;
  membershipValid: boolean;
  grantBoundaryStatus: string;
  sodWarnings: string[];
  blockers: string[];
}
