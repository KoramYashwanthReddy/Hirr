export type ReferralFinanceView =
  | 'referral-funding'
  | 'campaign-budget'
  | 'bounty-policies'
  | 'reward-distribution'
  | 'budget-reconciliation'
  | 'campaign-recovery'
  | 'contracts'
  | 'exceptions';

export interface FundingAccount {
  id: number;
  companyId: number;
  accountNumber: string;
  currency: string;
  status: string;
  totalFundedBalance: number;
  reservedBalance: number;
  restrictedBalance: number;
  availableBalance: number;
  lifetimeFunded: number;
  lifetimeDisbursed: number;
  updatedAt?: string;
}

export interface FundingTransaction {
  id: number;
  transactionReference: string;
  transactionType: string;
  status: string;
  amount: number;
  currency: string;
  fundingMethod?: string;
  paymentGatewayProvider?: string;
  gatewayPaymentId?: string;
  notes?: string;
  failureReason?: string;
  createdAt?: string;
}

export interface ReferralCampaignSummary {
  id: number;
  campaignCode?: string;
  name: string;
  status: string;
  currency?: string;
}

export interface CampaignBudget {
  id: number;
  budgetCode?: string;
  companyId: number;
  campaignId: number;
  currency: string;
  allocatedBudget: number;
  reservedAmount: number;
  consumedAmount: number;
  availableBudget: number;
  status: string;
  isExhausted?: boolean;
}

export interface CampaignBudgetAllocation {
  id: number;
  allocationReference?: string;
  amount: number;
  currency: string;
  allocationType?: string;
  notes?: string;
  createdAt?: string;
}

export interface ReferralFinancialLimits {
  id?: number;
  companyId: number;
  campaignId?: number;
  currency: string;
  maxMonthlySpend?: number;
  currentMonthlySpend?: number;
  maxIndividualReservation?: number;
  maxOutstandingReservationsAmount?: number;
  isFinancialLocked: boolean;
  financialLockReason?: string;
}

export interface BountyPolicy {
  id: number;
  policyCode: string;
  name: string;
  description?: string;
  bountyType: string;
  status: string;
  currentVersionNumber?: number;
  currency?: string;
  fixedBountyAmount?: number;
  maxBountyCap?: number;
  accumulationRule?: string;
  createdAt?: string;
}

export interface EscrowAllocation {
  id: number;
  allocationReference: string;
  campaignId?: number;
  rewardType: string;
  grossAmount: number;
  platformFeeAmount: number;
  withholdingTaxAmount: number;
  netPayableAmount: number;
  currency: string;
  status: string;
  allocatedAt?: string;
}

export interface PendingPayable {
  id: number;
  payableReference: string;
  campaignId?: number;
  grossAmount: number;
  taxWithheldAmount: number;
  netPayableAmount: number;
  currency: string;
  status: string;
  retentionDays?: number;
  maturationDueDate?: string;
}

export interface RewardDistribution {
  distributionReference: string;
  campaignId: number;
  currency: string;
  grossBountyAmount: number;
  platformCommissionAmount: number;
  serviceFeeAmount: number;
  netReferrerRewardAmount: number;
  companyTotalCost: number;
  distributionStatus: string;
  calculatedAt?: string;
}
