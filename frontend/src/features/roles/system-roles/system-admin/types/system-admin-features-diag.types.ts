export interface FeatureAuditStats {
  totalEvents: number;
  successCount: number;
  failureCount: number;
  securityEventsCount: number;
  configurationChangesCount: number;
  verifiedRecordsCount: number;
  integrityStatus: string;
  lastVerifiedAt?: string;
}

export interface FeatureAuditVerifyIntegrity {
  status: string;
  valid: boolean;
  totalRecordsChecked: number;
  firstCorruptedSequenceNumber?: number;
  firstCorruptedEventId?: string;
  details?: string;
  verifiedAt?: string;
  errorMessages?: string[];
}

export interface FeatureAuditDetail {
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
  outcome: string;
  reasonCode?: string;
  changeSummary?: string;
  beforeState?: string;
  afterState?: string;
  diffSummary?: string;
  previousHash?: string;
  recordHash?: string;
  hashVerified: boolean;
  timestamp: string;
}

export interface FeatureAnalyticsHealth {
  status: string;
  bufferQueueSize: number;
  bufferQueueCapacity: number;
  droppedEventsCount: number;
  totalEvaluationsRecorded: number;
  totalErrorsRecorded: number;
  averageLatencyMs: number;
  metricsEnabled: boolean;
}

export interface TopFeatureMetric {
  featureKey: string;
  featureName: string;
  totalEvaluations: number;
  enabledEvaluations: number;
  disabledEvaluations: number;
  enabledPercentage: number;
  averageLatencyMs: number;
}

export interface EvaluationEventItem {
  id: number;
  eventId: string;
  featureKey: string;
  environmentKey?: string;
  outcome: string;
  reasonCode?: string;
  reason?: string;
  latencyMs: number;
  companyId?: number;
  rolloutId?: number;
  evaluatedAt: string;
}

export interface DependencyFailureAnalytics {
  totalBlockedEvaluations: number;
  reasonBreakdown?: Record<string, number>;
  frequentFailures?: Array<{
    featureKey: string;
    reasonCode: string;
    failureCount: number;
    sampleReason?: string;
  }>;
}

export interface EvaluationErrorAnalytics {
  totalErrors: number;
  errorRatePercentage: number;
  errorReasonDistribution?: Record<string, number>;
  recentErrors?: EvaluationEventItem[];
}
