export interface RoleDefinition { canonicalId: string; code: string; namespace: string; category: string; scope: string; principalType: string; status: string; provenance: string; }
export interface RoleRegistryPolicy { contractVersion: string; authorityMode: string; namespaces: string[]; classifications: string[]; productionActivationEnabled: boolean; activationDecision: string; }
export interface RoleRegistryReadiness { decision: string; coreRoleCount: number; companyRoleCount: number; verifiedControls: string[]; blockedControls: string[]; unverifiedControls: string[]; }
