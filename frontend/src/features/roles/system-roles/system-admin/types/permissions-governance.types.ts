export type PermissionSensitivity = 'STANDARD' | 'SENSITIVE' | 'HIGH_RISK' | 'PROTECTED';
export type PermissionStatus = 'DISCOVERED_UNVERIFIED' | 'REGISTERED' | 'BLOCKED';
export type PermissionLifecycleState =
  | 'DRAFT' | 'IN_REVIEW' | 'APPROVED' | 'PUBLISHED' | 'ACTIVE'
  | 'SUSPENDED' | 'DEPRECATED' | 'RETIRED' | 'ARCHIVED';
export type ConfigurationStatus = 'DISCOVERED_UNVERIFIED' | 'BLOCKED' | 'PUBLISHED';

export interface PermissionDefinition {
  canonicalId: string;
  key: string;
  namespace: string;
  resource: string;
  action: string;
  owningDomain: string;
  source: string;
  sourceType: string;
  scopes: string[];
  principals: string[];
  sensitivity: PermissionSensitivity;
  grantable: boolean;
  assignable: boolean;
  status: PermissionStatus;
  provenance: string;
}

export interface PermissionRegistryPolicy {
  contractVersion: string;
  authorityMode: string;
  registrationEnabled: boolean;
  productionActivationEnabled: boolean;
  invariants: string[];
  blockers: string[];
}

export interface PermissionRegistryReadiness {
  decision: string;
  definitions: number;
  namespaces: number;
  resources: number;
  actions: number;
  verifiedControls: string[];
  blockers: string[];
}

export interface PermissionLifecycleEntry {
  canonicalId: string;
  key: string;
  state: PermissionLifecycleState;
  protection: PermissionSensitivity;
  publishedVersionImmutable: boolean;
  grantsAuthorization: boolean;
  provenance: string;
}

export interface PermissionLifecycleReadiness {
  decision: string;
  permissions: number;
  protectedPermissions: number;
  verifiedControls: string[];
  blockers: string[];
}

export interface PermissionConstraintInventory {
  dependencies: Record<string, string[]>;
  conflicts: Record<string, string[]>;
  explicitDenials: string[];
}

export interface PermissionConstraintReadiness {
  decision: string;
  dependencies: number;
  conflicts: number;
  explicitDenials: number;
  verifiedControls: string[];
  blockers: string[];
}

export interface PermissionCompatibilityEntry {
  sourceCatalog: string;
  sourceIdentifier: string;
  proposedCanonicalKey: string;
  provenance: string;
  classification: string;
  adapterActive: boolean;
}

export interface PermissionCompatibilityReadiness {
  decision: string;
  catalogs: number;
  entries: number;
  exactPendingReview: number;
  unmapped: number;
  ambiguous: number;
  verifiedControls: string[];
  blockers: string[];
}

export interface RolePermissionOverview {
  roles: number;
  permissions: number;
  compatibilityEntries: number;
  status: ConfigurationStatus;
  verifiedControls: string[];
  blockers: string[];
}

export interface RoleConfiguration {
  canonicalRoleId: string;
  roleCode: string;
  namespace: string;
  scope: string;
  status: ConfigurationStatus;
  permissionKeys: string[];
  provenance: string;
}

export interface BundleOrTemplate {
  identifier: string;
  kind: string;
  owner: string;
  version: string;
  status: ConfigurationStatus;
  permissionKeys: string[];
  reason: string;
}
