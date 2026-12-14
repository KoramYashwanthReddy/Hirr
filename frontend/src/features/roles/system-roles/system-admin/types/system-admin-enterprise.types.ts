export interface EnterpriseContractItem {
  id: number | string;
  contractNumber: string;
  organizationId: number | string;
  organizationName: string;
  status: string;
  currency: string;
  annualContractValue: number;
  billingCycle: string;
  effectiveFrom: string;
  effectiveTo: string;
  createdAt?: string;
}

export interface CreateContractPayload {
  organizationId: number;
  contractName: string;
  currency: string;
  annualContractValue: number;
  billingCycle: 'MONTHLY' | 'QUARTERLY' | 'ANNUAL';
  effectiveFrom: string;
  effectiveTo: string;
  notes?: string;
}

export interface SubscriptionExceptionItem {
  id: number | string;
  organizationId: number | string;
  organizationName: string;
  exceptionType: string;
  featureOrMetric: string;
  overrideValue: string;
  status: string;
  requestedBy?: string;
  reason: string;
  expiresAt?: string;
}

export interface CreateExceptionPayload {
  organizationId: number;
  exceptionType: 'QUOTA_OVERRIDE' | 'GRACE_EXTENSION' | 'FEATURE_UNLOCK' | 'PRICE_WAIVER';
  featureOrMetric: string;
  overrideValue: string;
  reason: string;
  expiresAt?: string;
}
