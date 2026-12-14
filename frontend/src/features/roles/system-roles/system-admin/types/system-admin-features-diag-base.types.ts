export interface DiagnosticEvaluationRequest {
  featureKey: string;
  environmentKey?: string;
  userId?: number;
  companyId?: number;
  role?: string;
  requiredEntitlement?: string;
  attributes?: Record<string, unknown>;
}

export interface FeatureEvaluationResult {
  featureKey: string;
  enabled: boolean;
  reasonCode: string;
  reason: string;
  environmentKey?: string;
  evaluatedAt?: string;
  matchedRuleId?: number;
  matchedRuleName?: string;
  rolloutBucket?: number;
  rolloutPercentage?: number;
  rolloutName?: string;
  diagnosticDetails?: Record<string, unknown>;
}

export interface FeatureAuditItem {
  id: number;
  eventId: string;
  category: string;
  action: string;
  resourceType: string;
  resourceId?: string;
  featureKey?: string;
  environmentKey?: string;
  actorEmail?: string;
  actorRole?: string;
  ipAddress?: string;
  correlationId?: string;
  outcome: 'SUCCESS' | 'FAILURE' | 'DENIED' | 'ERROR';
  reasonCode?: string;
  changeSummary?: string;
  timestamp: string;
  hasStateDiff: boolean;
  recordHash?: string;
}

export interface FeatureAnalyticsSummary {
  totalEvaluations: number;
  enabledEvaluations: number;
  disabledEvaluations: number;
  errorEvaluations: number;
  dependencyFailureEvaluations: number;
  enabledPercentage: number;
  disabledPercentage: number;
  errorPercentage: number;
  averageLatencyMs: number;
  p95LatencyMs: number;
  environmentKey?: string;
}

export interface EvaluationTimeSeriesPoint {
  timestamp: string;
  totalEvaluations: number;
  enabledCount: number;
  disabledCount: number;
  errorCount: number;
  averageLatencyMs: number;
}
