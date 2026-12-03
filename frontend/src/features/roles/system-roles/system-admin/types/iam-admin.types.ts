export type DataAvailability = 'AVAILABLE' | 'UNAVAILABLE' | 'UNVERIFIED';

export type RoleChangeRequestType =
  | 'CREATE_ROLE'
  | 'CLONE_ROLE'
  | 'UPDATE_METADATA'
  | 'TRANSITION_LIFECYCLE';

export type RoleChangeRequestStatus =
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'PUBLISHED'
  | 'EXECUTION_BLOCKED'
  | 'REJECTED'
  | 'CANCELLED';

export interface StatusCount {
  status: string;
  count: number;
}

export interface ActivityItem {
  eventCode: string;
  source: string;
  actorIdMasked: string;
  actorRole: string;
  actionType: string;
  targetType: string;
  targetId: string;
  outcome: string;
  reason: string;
  occurredAt: string;
}

export interface ExecutiveOverview {
  totalIdentities: number;
  accountStatusDistribution: StatusCount[];
  systemRoleEnumCount: number;
  companyRoleEnumCount: number;
  persistedCanonicalRoleCount: number;
  protectedRoleCount: number;
  canonicalRoleLifecycleDistribution: StatusCount[];
  permissionInventoryCount: number;
  activeAssignments: number;
  expiredAssignments: number;
  revokedAssignments: number;
  activePrivilegedSessions: number;
  pendingElevationRequests: number;
  eligiblePrivilegedPrincipals: number;
  pendingGovernanceApprovals: number;
  openRiskFindings: number;
  criticalRiskFindings: number;
  complianceControlsVerified: number;
  complianceControlsUnverified: number;
  assignmentAvailability: DataAvailability;
  privilegedAccessAvailability: DataAvailability;
  riskAndComplianceAvailability: DataAvailability;
  recentAdministrativeActivity: ActivityItem[];
}

export interface GovernanceOverview {
  activeCertificationCampaigns: number;
  pendingCertificationItems: number;
  completedCertificationCampaigns: number;
  openRemediationCases: number;
  escalatedRemediationCases: number;
  activeGovernanceExceptions: number;
  expiringGovernanceExceptions: number;
  openSodConflicts: number;
  activeSodRules: number;
  activeTemporalGrants: number;
  expiringTemporalGrants24h: number;
  pendingTemporalRequests: number;
  openJmlCases: number;
  unverifiedLegacyMappings: number;
  unverifiedComplianceControls: number;
  securityVerificationBlockers: string[];
  certificationAvailability: DataAvailability;
  remediationAvailability: DataAvailability;
  sodAvailability: DataAvailability;
  temporalAvailability: DataAvailability;
}

export interface RecoveryGateStatus {
  gateId: string;
  title: string;
  status: string;
  detail: string;
}

export interface OperationalOverview {
  authorizationServiceHealth: string;
  canonicalRegistryReadiness: string;
  policyEnforcementStatus: string;
  revocationInvalidationHealth: string;
  integrationReadiness: string;
  productionActivationDecision: string;
  delegationEnabled: boolean;
  redisEnabled: boolean;
  pendingOutboxEvents: number;
  failedOutboxEvents: number;
  activeGovernanceEnrollments: number;
  iamRecoveryGates: RecoveryGateStatus[];
  blockers: string[];
}

export interface IamAdminDashboardData {
  generatedAt: string;
  tenantId: number | null;
  scopeMode: string;
  readOnlyActor: boolean;
  mutationsBlockedByNoGo: boolean;
  executive: ExecutiveOverview;
  governance: GovernanceOverview;
  operational: OperationalOverview;
}

export interface SystemRoleSummary {
  id: number | null;
  canonicalId: string;
  namespace: string;
  roleCode: string;
  tenantId: number | null;
  scopeType: string;
  classification: string;
  owner: string;
  provenance: string;
  description: string;
  protectedRole: boolean;
  reservedSystemRole: boolean;
  lifecycle: string;
  requestedState: string;
  approvedState: string;
  publishedState: string;
  effectiveState: string;
  version: number;
  activeAssignmentsCount: number;
  legacyMappingCount: number;
  sourceKind: string;
  createdAt: string | null;
}

export interface RolePermissionEntry {
  permissionKey: string;
  source: string;
  status: string;
  inherited: boolean;
  inheritedFromRole: string | null;
}

export interface LegacyMappingSummary {
  id: number;
  source: string;
  legacyCode: string;
  verificationState: string;
  lifecycle: string;
}

export interface RoleDependencyAnalysis {
  parentRoles: string[];
  childRoles: string[];
  sodConflictingRules: string[];
  legacyMappings: LegacyMappingSummary[];
  directPermissionCount: number;
  inheritedPermissionCount: number;
  permissionResolutionStatus: string;
}

export interface RoleAssignmentStats {
  activeCount: number;
  pendingCount: number;
  expiredCount: number;
  revokedCount: number;
  enumUserCount: number;
}

export interface AssignedIdentitySummary {
  principalId: number;
  maskedEmail: string;
  displayLabel: string;
  primaryRole: string;
  accountEnabled: boolean;
  assignmentStatus: string;
  scopeType: string;
  effectiveAt: string | null;
}

export interface RoleVersionEntry {
  revision: number;
  snapshotJson: string;
  actorIdMasked: string;
  reason: string;
  createdAt: string | null;
}

export interface FieldDiff {
  field: string;
  beforeValue: string;
  afterValue: string;
}

export interface RoleVersionComparison {
  roleId: number;
  canonicalId: string;
  baseRevision: number;
  targetRevision: number;
  baseSnapshotJson: string;
  targetSnapshotJson: string;
  differences: FieldDiff[];
}

export interface RoleImpactAssessment {
  roleId: number | null;
  canonicalId: string;
  proposedOperation: string;
  protectedRole: boolean;
  reservedSystemRole: boolean;
  mutationBlocked: boolean;
  blockerReason: string;
  affectedActiveAssignments: number;
  affectedEnumUsers: number;
  dependentChildRoles: number;
  relatedSodRules: number;
  warnings: string[];
}

export interface RoleChangeRequestItem {
  id: number;
  requestCode: string;
  requestType: RoleChangeRequestType;
  targetRoleId: number | null;
  sourceRoleId: number | null;
  tenantId: number | null;
  scopeType: string;
  namespace: string;
  roleCode: string;
  classification: string;
  owner: string;
  provenance: string;
  description: string;
  protectedRole: boolean;
  targetLifecycle: string | null;
  justification: string;
  impactSummary: string;
  requestedState: string;
  approvedState: string;
  publishedState: string;
  effectiveState: string;
  status: RoleChangeRequestStatus;
  requesterId: number;
  approverId: number | null;
  executorId: number | null;
  decisionReason: string | null;
  executionBlockerReason: string | null;
  correlationId: string;
  expectedRoleVersion: number | null;
  requestedAt: string;
  approvedAt: string | null;
  publishedAt: string | null;
  version: number;
}

export interface SystemRoleDetailData {
  summary: SystemRoleSummary;
  assignmentStats: RoleAssignmentStats;
  dependencies: RoleDependencyAnalysis;
  permissions: RolePermissionEntry[];
  impactPreview: RoleImpactAssessment;
  versions: RoleVersionEntry[];
  governanceRequests: RoleChangeRequestItem[];
  auditTimeline: ActivityItem[];
}

export interface RoleCapabilitySummary {
  role: string;
  canViewDashboard: boolean;
  canViewRoleDirectory: boolean;
  canRequestRoleChanges: boolean;
  canApproveRoleChanges: boolean;
  canPublishRoleChanges: boolean;
  readOnly: boolean;
  mutationsBlockedByNoGo: boolean;
  blockers: string[];
  stateSeparation: Record<string, string>;
}

export interface PagedResult<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}
