export interface CustomRoleSource { component: string; capability: string; scope: string; lifecycle: string; status: string; provenance: string; }
export interface CustomRolePolicy { contractVersion: string; authorityMode: string; supportedScopes: string[]; lifecycleStates: string[]; mutationEnabled: boolean; activationDecision: string; }
export interface CustomRoleReadiness { decision: string; sourceCount: number; verifiedControls: string[]; blockedControls: string[]; unverifiedControls: string[]; }
