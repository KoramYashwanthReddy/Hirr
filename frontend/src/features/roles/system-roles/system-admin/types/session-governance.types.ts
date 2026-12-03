export interface SessionPolicy { contractVersion: string; sessionIdentifier: string; lifecycleStates: string[]; protections: string[]; persistenceAuthorities: string[]; productionActivationEnabled: boolean; activationDecision: string; }
export interface SessionImplementation { component: string; responsibility: string; status: string; evidence: string; }
export interface SessionReadiness { decision: string; verifiedControls: string[]; blockedControls: string[]; unverifiedControls: string[]; }
