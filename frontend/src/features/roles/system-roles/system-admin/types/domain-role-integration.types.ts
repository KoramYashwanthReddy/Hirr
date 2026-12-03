export interface DomainRoleDefinition { canonicalId: string; code: string; domain: string; owner: string; scope: string; boundaries: string[]; status: string; provenance: string; }
export interface DomainRolePolicy { contractVersion: string; authorityMode: string; domains: string[]; requiredBoundaries: string[]; mutationEnabled: boolean; activationDecision: string; }
export interface DomainRoleReadiness { decision: string; roleCount: number; verifiedControls: string[]; blockedControls: string[]; unverifiedControls: string[]; }
