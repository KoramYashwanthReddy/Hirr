export interface EnterpriseCreditPoolItem {
  id: string;
  companyName: string;
  planTier: string;
  allocatedCredits: number;
  consumedCredits: number;
  remainingCredits: number;
  status: 'active' | 'exhausted' | 'warning';
}

export interface ReferralRewardEscrowItem {
  id: string;
  referralId: string;
  candidateName: string;
  referrerCompany: string;
  escrowCredits: number;
  lockExpiryDate: string;
  status: 'locked' | 'eligible' | 'released' | 'clawed_back';
}

export interface CreditsEntitlementMetrics {
  totalCirculatingCredits: number;
  escrowHeldCredits: number;
  allocatedEnterprisePools: number;
  monthlyBurnRate: number;
  pools: EnterpriseCreditPoolItem[];
  escrows: ReferralRewardEscrowItem[];
}
