export interface IdentityLifecyclePolicy { contractVersion: string; statuses: string[]; revocationSignals: string[]; protectedSurfaces: string[]; productionActivationEnabled: boolean; activationDecision: string; }
export interface IdentityLifecycleImplementation { component: string; responsibility: string; status: string; evidence: string; }
export interface IdentityLifecycleReadiness { decision: string; verifiedControls: string[]; blockedControls: string[]; unverifiedControls: string[]; }
