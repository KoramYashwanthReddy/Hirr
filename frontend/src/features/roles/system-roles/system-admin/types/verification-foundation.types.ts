export interface VerificationCheck { checkId: string; category: string; status: string; evidence: string; remediationModule: string; }
export interface VerificationSummary { environmentId: string; profile: string; overallStatus: string; checks: VerificationCheck[]; commands: Record<string, string>; assessedAt: string; persistedRuns: number; }
export interface VerificationRun { runId: string; environmentId: string; status: string; triggeredBy: string; summary: string; startedAt: string; completedAt: string; checks: VerificationCheck[]; }
