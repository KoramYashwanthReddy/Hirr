export interface AuthorizationOutcomeLatency {
  outcome: string;
  count: number;
  meanMs: number;
  p50Ms: number;
  p95Ms: number;
  p99Ms: number;
}

export interface AuthorizationPerformanceSnapshot {
  capturedAt: string;
  scope: string;
  decisions: number;
  errors: number;
  activeEvaluations: number;
  meanMs: number;
  outcomes: AuthorizationOutcomeLatency[];
}
