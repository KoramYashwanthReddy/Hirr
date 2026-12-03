export interface FeatureFlagItem {
  id: number;
  name: string;
  flagKey: string;
  description?: string;
  desc?: string;
  category: string;
  owner?: string;
  enabled: boolean;
  status: string;
  lifecycleStatus?: string;
  version?: number;
  environment?: string;
  env?: string;
  targetingScope?: string;
  scope?: string;
  rolloutPercentage?: number;
  rollout?: number;
  tags?: string;
  moduleName?: string;
  createdBy?: string;
  updatedBy?: string;
  createdAt?: string;
  updatedAt?: string;
  formattedUpdatedAt?: string;
}

export interface FeatureFlagStats {
  totalFlags: number;
  enabledFlags: number;
  disabledFlags: number;
  archivedFlags: number;
}

export interface CreateFeatureFlagPayload {
  name: string;
  flagKey: string;
  description?: string;
  category: string;
  owner?: string;
  enabled?: boolean;
  environment?: string;
  targetingScope?: string;
  rolloutPercentage?: number;
  tags?: string;
}

export interface RolloutItem {
  id: number;
  featureFlagId: number;
  featureFlagKey: string;
  featureFlagName: string;
  environmentId: number;
  environmentKey: string;
  environmentName: string;
  name: string;
  description?: string;
  rolloutPercentage: number;
  rolloutUnit: 'USER_ID' | 'COMPANY_ID' | 'SESSION_ID' | 'RANDOM';
  status: 'DRAFT' | 'ACTIVE' | 'PAUSED' | 'STOPPED' | 'ARCHIVED';
  createdBy?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface RolloutStats {
  totalRollouts: number;
  activeRollouts: number;
  pausedRollouts: number;
  stoppedRollouts: number;
}

export interface CreateRolloutPayload {
  featureFlagId: number;
  environmentId: number;
  name: string;
  description?: string;
  rolloutPercentage: number;
  rolloutUnit: 'USER_ID' | 'COMPANY_ID' | 'SESSION_ID' | 'RANDOM';
}

export interface TargetingRuleItem {
  id: number;
  featureFlagId: number;
  featureFlagKey?: string;
  featureFlagName?: string;
  environmentId: number;
  environmentKey?: string;
  environmentName?: string;
  name: string;
  description?: string;
  subjectType: string;
  subjectReference?: string;
  subjectDisplayName?: string;
  effect: 'ALLOW' | 'DENY';
  status: 'ACTIVE' | 'INACTIVE' | 'ARCHIVED';
  priority: number;
  conditionsJson?: string;
  createdBy?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface CompanyOverrideItem {
  id: number;
  companyId: number;
  companyName: string;
  companyDomain?: string;
  featureFlagId: number;
  featureFlagKey: string;
  featureFlagName: string;
  environmentId?: number;
  environmentKey?: string;
  overrideType: 'FORCE_ENABLE' | 'FORCE_DISABLE' | 'CUSTOM_PERCENTAGE';
  rolloutPercentage?: number;
  status: 'ACTIVE' | 'EXPIRED' | 'REVOKED';
  startsAt?: string;
  expiresAt?: string;
  reason?: string;
  createdBy?: string;
  createdAt?: string;
  active: boolean;
}

export interface CompanyOverrideStats {
  totalOverrides: number;
  activeOverrides: number;
  expiredOverrides: number;
  revokedOverrides: number;
}

export interface CreateCompanyOverridePayload {
  companyId: number;
  featureFlagId: number;
  environmentId?: number;
  overrideType: 'FORCE_ENABLE' | 'FORCE_DISABLE' | 'CUSTOM_PERCENTAGE';
  rolloutPercentage?: number;
  reason: string;
  expiresAt?: string;
}

export interface EnvironmentItem {
  id: number;
  name: string;
  key: string;
  description?: string;
  status: 'ACTIVE' | 'INACTIVE' | 'ARCHIVED';
  isDefault: boolean;
  totalFlagsCount: number;
  enabledFlagsCount: number;
  createdAt?: string;
  updatedAt?: string;
}

export interface EnvironmentStats {
  totalEnvironments: number;
  activeEnvironments: number;
  inactiveEnvironments: number;
}

export interface FeatureScheduleItem {
  id: number;
  name: string;
  description?: string;
  operationType: 'ACTIVATE' | 'DEACTIVATE' | 'CHANGE_ROLLOUT' | 'ARCHIVE';
  featureFlagId: number;
  featureFlagKey: string;
  featureFlagName: string;
  environmentKey?: string;
  scheduledTime: string;
  scheduledTimeFormatted?: string;
  status: 'PENDING' | 'EXECUTING' | 'COMPLETED' | 'FAILED' | 'CANCELLED';
  attemptCount: number;
  maxRetries: number;
  lastErrorCode?: string;
  failureReason?: string;
  createdAt?: string;
}

export interface FeatureDependencyItem {
  id: number;
  dependentFlagId: number;
  dependentFlagKey: string;
  dependentFlagName: string;
  requiredFlagId: number;
  requiredFlagKey: string;
  requiredFlagName: string;
  status: 'ACTIVE' | 'INACTIVE' | 'ARCHIVED';
  description?: string;
  createdAt?: string;
}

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
