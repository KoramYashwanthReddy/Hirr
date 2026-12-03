export interface TenantRoleDefinition { canonicalId: string; code: string; scope: string; owner: string; eligibleMembershipStatuses: string[]; protectedRole: boolean; status: string; provenance: string; }
export interface TenantRolePolicy { contractVersion: string; authorityMode: string; scopes: string[]; boundaries: string[]; mutationEnabled: boolean; activationDecision: string; }
export interface TenantRoleReadiness { decision: string; companyRoleCount: number; verifiedControls: string[]; blockedControls: string[]; unverifiedControls: string[]; }
