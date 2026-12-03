export interface MachineIdentityPolicy { contractVersion: string; identityClasses: string[]; authenticationMechanisms: string[]; mandatoryBoundaries: string[]; productionActivationEnabled: boolean; activationDecision: string; }
export interface MachineIdentityImplementation { component: string; mechanism: string; trustBoundary: string; status: string; evidence: string; }
export interface MachineIdentityReadiness { decision: string; verifiedControls: string[]; blockedControls: string[]; unverifiedControls: string[]; }
