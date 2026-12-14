export type PlanAudienceType = 'INDIVIDUAL_USER' | 'COMPANY';
export type PlanBillingInterval = 'MONTHLY' | 'ANNUAL' | 'QUARTERLY';
export type PlanStatusType = 'ACTIVE' | 'DRAFT' | 'ARCHIVED';
export type EntitlementType = 'BOOLEAN' | 'NUMERIC_LIMIT' | 'STRUCTURED_CONFIG';

export interface PlanBuilderSummary {
  id: number;
  code: string;
  name: string;
  description: string;
  audience: PlanAudienceType;
  billingInterval: PlanBillingInterval;
  price: number;
  currency: string;
  status: PlanStatusType;
  trialPeriodDays?: number;
  currentVersionNumber?: number;
  version?: number;
  featureCount?: number;
  updatedAt?: string;
}

export interface PlanFeatureConfigItem {
  featureKey: string;
  displayName: string;
  description: string;
  category: string;
  entitlementType: EntitlementType;
  audience: string;
  classification?: string;
  isMandatory: boolean;
  enabled: boolean;
  numericLimit: number | null;
  isUnlimited: boolean;
  structuredConfigJson?: string | null;
  defaultConfigJson?: string | null;
  dependencies?: string[];
  incompatibilities?: string[];
  usageMetricKey?: string | null;
  usageMetricUnit?: string | null;
}

export interface PlanConfiguration {
  planId: number;
  planCode: string;
  planName: string;
  description: string;
  audience: PlanAudienceType;
  billingInterval: PlanBillingInterval;
  price: number;
  currency: string;
  status: PlanStatusType;
  version: number;
  activeVersionId?: number | null;
  currentVersionNumber?: number | null;
  hasPendingDraft?: boolean;
  draftVersionId?: number | null;
  features: PlanFeatureConfigItem[];
  updatedAt?: string;
  updatedBy?: string;
}

export interface ConfigurationDiffItem {
  featureKey: string;
  displayName: string;
  changeType: string;
  currentValue: string;
  proposedValue: string;
}

export interface PlanConfigurationReview {
  planId: number;
  planCode: string;
  planName: string;
  hasChanges: boolean;
  totalChanges: number;
  changes: ConfigurationDiffItem[];
  validationErrors: string[];
  validationWarnings: string[];
  subscribersImpactNotice?: string;
}

export interface PlanComparisonItem {
  featureKey: string;
  displayName: string;
  category: string;
  entitlementType: EntitlementType;
  planAEnabled?: boolean;
  planALimit?: number | null;
  planAUnlimited?: boolean;
  planBEnabled?: boolean;
  planBLimit?: number | null;
  planBUnlimited?: boolean;
  isIdentical: boolean;
}

export interface PlanComparisonResult {
  planA: PlanBuilderSummary;
  planB: PlanBuilderSummary;
  comparisonItems: PlanComparisonItem[];
}

export interface CreatePlanBuilderRequest {
  code: string;
  name: string;
  description?: string;
  audience: PlanAudienceType;
  billingInterval: PlanBillingInterval;
  price: number;
  currency: string;
  trialPeriodDays: number;
}

export interface PlanVersionRecord {
  id: number;
  versionNumber: number;
  status: string;
  changeNotes?: string;
  createdBy?: string;
  updatedAt?: string;
  publishedAt?: string;
  approvedBy?: string;
}

export interface PlanVersionDiffResult {
  summary?: string;
  impactedSubscribers?: number;
  warnings?: string[];
  diffs?: Array<{ featureKey: string; description: string }>;
}
