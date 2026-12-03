export interface AdminRoleDefinition { canonicalId: string; code: string; className: string; owner: string; scope: string; protectedRole: boolean; selfModificationBlocked: boolean; status: string; provenance: string; }
export interface AdminRolePolicy { contractVersion: string; authorityMode: string; protectedBoundaries: string[]; actionClasses: string[]; mutationEnabled: boolean; activationDecision: string; }
export interface AdminRoleReadiness { decision: string; discoveredRoleCount: number; verifiedControls: string[]; blockedControls: string[]; unverifiedControls: string[]; }
