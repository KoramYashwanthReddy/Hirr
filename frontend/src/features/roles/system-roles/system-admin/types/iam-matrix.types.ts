export type MatrixCellState =
  | 'DIRECT_ALLOW'
  | 'INHERITED_ALLOW'
  | 'EXPLICIT_DENY'
  | 'PROTECTED_BLOCKED'
  | 'CONDITIONAL'
  | 'UNASSIGNED'
  | 'UNRESOLVED';

export type MatrixChangeRequestKind =
  | 'BULK_MATRIX_MAPPING'
  | 'PERMISSION_METADATA'
  | 'HIERARCHY_CHANGE'
  | 'BUNDLE_CHANGE';

export type MatrixChangeRequestStatus =
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'PUBLISHED'
  | 'EXECUTION_BLOCKED'
  | 'REJECTED'
  | 'CANCELLED';

export interface CatalogSummary {
  totalPermissions: number;
  protectedPermissions: number;
  nonDelegablePermissions: number;
  conditionalPermissions: number;
  bundlesCount: number;
  byDomain: Record<string, number>;
  byLifecycle: Record<string, number>;
  authorityStatus: string;
}

export interface PermissionCatalogItem {
  canonicalId: string;
  permissionKey: string;
  namespace: string;
  resource: string;
  action: string;
  domain: string;
  sensitivity: string;
  lifecycleStatus: string;
  protectedPermission: boolean;
  nonDelegable: boolean;
  conditional: boolean;
  conditionalRule: string | null;
  description: string;
  provenance: string;
  assignedRoleCount: number;
  bundleCount: number;
  version: number;
}

export interface PermissionBundleSummary {
  id: number;
  bundleCode: string;
  bundleType: string;
  name: string;
  domain: string;
  status: string;
  description: string;
  permissionKeys: string[];
}

export interface MatrixAuditEventSummary {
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

export interface PermissionCatalogDetail {
  item: PermissionCatalogItem;
  dependencyKeys: string[];
  conflictKeys: string[];
  associatedRoles: string[];
  bundles: PermissionBundleSummary[];
  auditHistory: MatrixAuditEventSummary[];
}

export interface HierarchyNode {
  canonicalRoleId: string;
  label: string;
  depth: number;
  protectedRole: boolean;
  multipleInheritance: boolean;
  parentRoles: string[];
  childRoles: string[];
  directPermissionCount: number;
  inheritedPermissionCount: number;
}

export interface HierarchyEdge {
  inheritingRole: string;
  inheritedRole: string;
  relationshipType: string;
  scope: string;
}

export interface RoleHierarchyGraphData {
  rootRole: string | null;
  maxDepth: number;
  truncated: boolean;
  circularDependencyDetected: boolean;
  warnings: string[];
  nodes: HierarchyNode[];
  edges: HierarchyEdge[];
}

export interface RoleHierarchyComparison {
  leftRole: string;
  rightRole: string;
  leftAncestors: string[];
  rightAncestors: string[];
  sharedAncestors: string[];
  leftDirectPermissions: string[];
  rightDirectPermissions: string[];
  leftInheritedPermissions: string[];
  rightInheritedPermissions: string[];
}

export interface MatrixCell {
  roleId: string;
  permissionKey: string;
  state: MatrixCellState;
  configured: boolean;
  effective: boolean;
  protectedPermission: boolean;
  conditional: boolean;
  inheritedFromRole: string | null;
  conditionalExpression: string | null;
  note: string;
}

export interface MatrixPermissionRow {
  permissionKey: string;
  domain: string;
  namespace: string;
  resource: string;
  action: string;
  protectedPermission: boolean;
  nonDelegable: boolean;
  cellsByRole: Record<string, MatrixCell>;
}

export interface RolePermissionMatrixData {
  roles: string[];
  rows: MatrixPermissionRow[];
  page: number;
  size: number;
  totalPermissions: number;
  totalPages: number;
  configuredVsEffectiveNotice: string;
  mutationsBlockedByNoGo: boolean;
}

export interface RoleToRoleComparison {
  leftRole: string;
  rightRole: string;
  onlyLeft: string[];
  onlyRight: string[];
  shared: string[];
  explicitDenies: string[];
}

export interface MappingProposalItem {
  canonicalRoleId: string;
  permissionKey: string;
  mappingEffect: 'ALLOW' | 'EXPLICIT_DENY';
  conditionalExpression?: string;
}

export interface MappingImpactPreview {
  totalChanges: number;
  blockedProtectedCount: number;
  dependencyWarningsCount: number;
  conflictWarningsCount: number;
  executionBlockedByNoGo: boolean;
  warnings: string[];
  blockers: string[];
}

export interface MatrixChangeRequestItem {
  id: number;
  requestCode: string;
  requestKind: MatrixChangeRequestKind;
  tenantId: number | null;
  scopeType: string;
  targetIdentifier: string;
  impactSummary: string;
  justification: string;
  requestedState: string;
  approvedState: string;
  publishedState: string;
  effectiveState: string;
  status: MatrixChangeRequestStatus;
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
