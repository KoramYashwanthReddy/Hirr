export type OrgUnitType = 'DEPARTMENT' | 'TEAM' | 'BRANCH' | 'WORKSPACE';

export type CompanyRequestKind =
  | 'CUSTOM_ROLE_CREATE'
  | 'CUSTOM_ROLE_CLONE'
  | 'CUSTOM_ROLE_UPDATE'
  | 'CUSTOM_ROLE_RETIRE'
  | 'MEMBERSHIP_SUSPEND'
  | 'MEMBERSHIP_REVOKE'
  | 'OWNERSHIP_TRANSFER'
  | 'ORG_RESTRUCTURE';

export type CompanyRequestStatus =
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'EXECUTED'
  | 'EXECUTION_BLOCKED'
  | 'REJECTED'
  | 'CANCELLED';

export interface AuthorizedCompanySummary {
  tenantId: number;
  companyName: string;
  memberRole: string;
  memberStatus: string;
}

export interface CompanyAuditItem {
  eventCode: string;
  actorIdMasked: string;
  actorRole: string;
  actionType: string;
  targetType: string;
  targetId: string;
  outcome: string;
  reason: string;
  occurredAt: string;
}

export interface CompanyAccessDashboard {
  tenantId: number;
  companyName: string;
  readOnlyActor: boolean;
  customRolesBlockedByNoGo: boolean;
  totalMembers: number;
  activeMembers: number;
  suspendedMembers: number;
  pendingInvitations: number;
  customRolesCount: number;
  orgUnitsCount: number;
  pendingGovernanceRequests: number;
  openRisksCount: number;
  roleDistribution: Record<string, number>;
  permissionCeilingNotes: string[];
  recentActivity: CompanyAuditItem[];
}

export interface CompanyMemberItem {
  memberId: number;
  principalId: number;
  displayName: string;
  maskedEmail: string;
  companyRole: string;
  status: string;
  department: string | null;
  joinedAt: string | null;
}

export interface CompanyCustomRoleItem {
  id: number | null;
  tenantId: number;
  roleCode: string;
  name: string;
  classification: string;
  description: string;
  permissionKeys: string[];
  sourceRoleCode: string | null;
  status: string;
  originKind: string;
  protectedRole: boolean;
  version: number;
}

export interface OrgUnitItem {
  id: number;
  tenantId: number;
  parentUnitId: number | null;
  unitType: OrgUnitType;
  unitCode: string;
  name: string;
  description: string;
  status: string;
  memberCount: number;
  version: number;
}

export interface OrgUnitMemberItem {
  id: number;
  orgUnitId: number;
  principalId: number;
  displayName: string;
  maskedEmail: string;
  orgRole: string;
  status: string;
}

export interface OrgComparison {
  leftUnitId: number;
  rightUnitId: number;
  sharedPrincipalIds: number[];
  onlyLeftPrincipalIds: number[];
  onlyRightPrincipalIds: number[];
}

export interface CompanyGovernanceRequestItem {
  id: number;
  requestCode: string;
  tenantId: number;
  requestKind: CompanyRequestKind;
  targetIdentifier: string;
  impactSummary: string;
  justification: string;
  requestedState: string;
  approvedState: string;
  executionState: string;
  effectiveState: string;
  status: CompanyRequestStatus;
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
