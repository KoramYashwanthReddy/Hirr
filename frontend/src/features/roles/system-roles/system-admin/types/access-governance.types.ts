export type ScopeType = 'PLATFORM' | 'COMPANY';
export type AssignmentStatus = 'PENDING' | 'ACTIVE' | 'SUSPENDED' | 'REVOKED' | 'EXPIRED' | 'INVALID' | 'ARCHIVED';
export type AssignmentSource =
  | 'SYSTEM_MANAGED'
  | 'ADMINISTRATIVE'
  | 'MEMBERSHIP'
  | 'INVITATION'
  | 'APPROVED_PROVISIONING'
  | 'LEGACY_COMPATIBILITY'
  | 'MACHINE_CONFIGURATION';
export type GrantEffect = 'ALLOW' | 'DENY';
export type EvaluationMode =
  | 'CONTRIBUTION_RESOLUTION'
  | 'PERMISSION_INSPECTION'
  | 'SHADOW_EVALUATION'
  | 'CONTROLLED_TEST';
export type RelationshipType = 'PERMISSION_INHERITANCE' | 'ROLE_COMPOSITION';

export interface RoleHierarchyRelationship {
  id: number;
  inheritingRole: string;
  inheritedRole: string;
  relationshipType: RelationshipType;
  scope: string | null;
  provenance: string;
}

export interface RoleHierarchyDefinition {
  id: number;
  tenantId: number | null;
  name: string;
  version: number;
  status: 'DRAFT' | 'PUBLISHED' | 'RETIRED';
  createdAt: string;
  publishedAt: string | null;
  relationships: RoleHierarchyRelationship[];
}

export interface RoleHierarchyResolution {
  requestedRole: string;
  reachableRoles: string[];
  paths: string[][];
  hierarchyVersion: number;
}

export interface RoleAssignment {
  id: number;
  principalId: number;
  canonicalRole: string;
  scopeType: ScopeType;
  tenantId: number | null;
  scopeId: string | null;
  source: AssignmentSource;
  status: AssignmentStatus;
  assignedBy: string;
  justification: string;
  effectiveAt: string;
  expiresAt: string | null;
  securityRevision: number;
  version: number;
}

export interface PermissionGrant {
  id: number;
  principalId: number;
  canonicalPermission: string;
  scopeType: ScopeType;
  tenantId: number | null;
  scopeId: string | null;
  source: AssignmentSource;
  effect: GrantEffect;
  status: AssignmentStatus;
  grantedBy: string;
  justification: string;
  effectiveAt: string;
  expiresAt: string | null;
  securityRevision: number;
  version: number;
}

export interface PrincipalAccessResponse {
  principalId: number;
  roleAssignments: RoleAssignment[];
  permissionGrants: PermissionGrant[];
}

export interface EffectiveContribution {
  contributionId: string;
  sourceType: string;
  sourceReference: string;
  permission: string;
  effect: 'ALLOW' | 'DENY';
  scopeType: ScopeType;
  tenantId: number | null;
  rolePath: string[];
  status: string;
  reason: string;
}

export interface EffectiveResolution {
  principalId: number;
  tenantId: number | null;
  scopeType: ScopeType;
  directRoles: string[];
  inheritedRoles: string[];
  allows: EffectiveContribution[];
  denies: EffectiveContribution[];
  validatedPermissions: string[];
  restrictions: string[];
  status: 'RESOLVED' | 'PARTIAL' | 'BLOCKED' | 'INDETERMINATE';
  versionVector: string;
  failures: string[];
}

export interface EffectiveDecision {
  decisionId: string;
  outcome: 'ALLOW' | 'DENY' | 'INDETERMINATE';
  candidateOutcome: 'ALLOW' | 'DENY' | 'INDETERMINATE';
  permission: string;
  reasonCode: string;
  authorityReference: string;
  scopeType: ScopeType;
  tenantId: number | null;
  obligations: string[];
  resolutionStatus: string;
  correlationId: string;
  evaluatedAt: string;
  discrepancyDetected: boolean;
}
