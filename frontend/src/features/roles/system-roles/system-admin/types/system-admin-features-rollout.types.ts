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
  rolloutUnit: 'USER' | 'COMPANY';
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
  draftRollouts?: number;
}

export interface CreateRolloutPayload {
  featureFlagId: number;
  environmentId: number;
  name: string;
  description?: string;
  rolloutPercentage: number;
  rolloutUnit: 'USER' | 'COMPANY';
}

export interface UpdateRolloutPayload {
  name: string;
  description?: string;
  rolloutPercentage: number;
  rolloutUnit: RolloutItem['rolloutUnit'];
}

export interface RolloutPreviewResult {
  subjectId: string;
  rolloutUnit: RolloutItem['rolloutUnit'];
  bucket: number;
  rolloutPercentage: number;
  eligible: boolean;
  reason: string;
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
  overrideType: 'ENABLE' | 'DISABLE' | 'ROLLOUT_PERCENTAGE';
  rolloutPercentage?: number;
  status: 'DRAFT' | 'SCHEDULED' | 'ACTIVE' | 'EXPIRED' | 'REVOKED';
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
  scheduledOverrides?: number;
  expiredOverrides: number;
  revokedOverrides: number;
}

export interface CreateCompanyOverridePayload {
  companyId: number;
  featureFlagId: number;
  environmentId?: number;
  overrideType: 'ENABLE' | 'DISABLE' | 'ROLLOUT_PERCENTAGE';
  rolloutPercentage?: number;
  reason: string;
  startsAt?: string;
  expiresAt?: string;
  initialStatus?: 'DRAFT' | 'SCHEDULED' | 'ACTIVE';
}

export interface CompanyOverrideHistoryItem {
  id: number;
  action: string;
  actorEmail?: string;
  details?: string;
  timestamp: string;
}

export interface CompanyEffectiveFeatureResult {
  companyId: number;
  featureKey: string;
  effectiveEnabled: boolean;
  source: string;
  overrideId?: number;
  rolloutPercentage?: number;
  reason?: string;
}
