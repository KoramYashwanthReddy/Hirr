export interface PlanSeatAllocation {
  roleType: string;
  roleDisplayName: string;
  roleIcon: string;
  seatsAllocated: number;
  seatsUsed: number;
  description: string;
}

export interface PlanFeatureEntitlement {
  featureKey: string;
  featureName: string;
  category: string;
  enabled: boolean;
  limit?: number | null;
  limitLabel?: string;
}

export interface CompanyLicense {
  licenseNumber: string;
  companyId: string | number;
  companyName: string;
  legalName: string;
  domain?: string;
  licenseType: string;
  tier: string;
  issuedAt: string;
  expiresAt: string;
  status: 'ACTIVE_LICENSED' | 'SUSPENDED' | 'EXPIRED' | string;
  complianceCert: string;
  authorizedBy: string;
  verificationHash: string;
  privileges: string[];
  // Plan & seat allocation (populated after verification approval)
  planId?: number | string;
  planName?: string;
  planCode?: string;
  planTier?: 'STARTER' | 'GROWTH' | 'PROFESSIONAL' | 'ENTERPRISE' | 'CUSTOM' | string;
  billingCycle?: 'MONTHLY' | 'ANNUAL' | string;
  billingAmount?: number;
  currency?: string;
  subscriptionId?: string | number;
  totalSeats?: number;
  seatAllocations?: PlanSeatAllocation[];
  featureEntitlements?: PlanFeatureEntitlement[];
  activeJobsLimit?: number;
  resumeViewsLimit?: number;
  unlimitedJobs?: boolean;
  unlimitedSeats?: boolean;
}
