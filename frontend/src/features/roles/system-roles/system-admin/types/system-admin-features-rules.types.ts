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
  effect: 'INCLUDE' | 'EXCLUDE' | 'ALLOW' | 'DENY';
  status: 'ACTIVE' | 'INACTIVE' | 'ARCHIVED';
  priority: number;
  conditionsJson?: string;
  createdBy?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface CreateTargetingRulePayload {
  name: string;
  description?: string;
  subjectType: 'ALL_ELIGIBLE_USERS' | 'COMPANY' | 'USER' | 'ROLE';
  subjectReference?: string;
  effect: 'INCLUDE' | 'EXCLUDE';
  priority: number;
  status?: TargetingRuleItem['status'];
  conditionsJson?: string;
}

export interface TargetingEvaluationResult {
  eligible: boolean;
  outcome: string;
  reason: string;
  matchedRuleId?: number;
  matchedRuleName?: string;
}

export interface FeatureScheduleItem {
  id: number;
  name: string;
  description?: string;
  operationType:
    | 'FEATURE_ACTIVATE'
    | 'FEATURE_DEACTIVATE'
    | 'ROLLOUT_PERCENTAGE_UPDATE'
    | 'ENVIRONMENT_CONFIG_UPDATE'
    | 'ROLLOUT_STATUS_CHANGE';
  featureFlagId: number;
  featureFlagKey: string;
  featureFlagName: string;
  environmentId?: number;
  environmentKey?: string;
  rolloutId?: number;
  scheduledTime: string;
  scheduledTimeFormatted?: string;
  timezone?: string;
  payload?: string;
  status: 'DRAFT' | 'SCHEDULED' | 'EXECUTING' | 'COMPLETED' | 'FAILED' | 'CANCELLED' | 'PENDING';
  attemptCount: number;
  maxRetries: number;
  lastErrorCode?: string;
  failureReason?: string;
  createdAt?: string;
}

export interface FeatureScheduleStats {
  totalSchedules: number;
  upcomingSchedules?: number;
  scheduledCount?: number;
  completedSchedules: number;
  failedSchedules: number;
}

export interface CreateFeatureSchedulePayload {
  name: string;
  description?: string;
  operationType: FeatureScheduleItem['operationType'];
  featureFlagId: number;
  environmentId?: number;
  rolloutId?: number;
  scheduledTime?: string;
  localDateTime?: string;
  timezone?: string;
  payload?: string;
  maxRetries?: number;
  initialStatus?: 'DRAFT' | 'SCHEDULED';
}

export interface FeatureScheduleHistoryItem {
  id: number;
  action: string;
  status?: string;
  actorEmail?: string;
  details?: string;
  errorCode?: string;
  timestamp: string;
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

export interface FeatureDependencyStats {
  totalDependencies: number;
  activeDependencies: number;
  inactiveDependencies: number;
  dependentFeaturesCount?: number;
}

export interface DependencyValidationResult {
  valid: boolean;
  hasCycle?: boolean;
  message: string;
  cyclePath?: string[];
}

export interface DependencyEvaluationPreview {
  featureFlagId: number;
  featureKey: string;
  allPrerequisitesMet: boolean;
  prerequisites: Array<{
    flagId: number;
    flagKey: string;
    flagName?: string;
    enabled: boolean;
    status: string;
  }>;
}

export interface FeatureDependencyHistoryItem {
  id: number;
  action: string;
  actorEmail?: string;
  details?: string;
  timestamp: string;
}
