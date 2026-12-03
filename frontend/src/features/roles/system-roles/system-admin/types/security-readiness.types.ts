export interface SecurityFinding { findingCode: string; title: string; severity: string; status: string; evidenceStatus: string; ownerModule: string; evidence: string; }
export interface SecurityGate { gateId: string; decision: string; reason: string; findings: SecurityFinding[]; mandatoryControls: string[]; evaluatedAt: string; }
