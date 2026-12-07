export interface ReconciliationSummary {
  companyId: number;
  latestRunAt?: string;
  latestRunStatus?: string;
  totalRuns: number;
  openDiscrepanciesCount: number;
  criticalDiscrepanciesCount: number;
  highDiscrepanciesCount: number;
  mediumDiscrepanciesCount: number;
  lowDiscrepanciesCount: number;
}

export interface ReconciliationRun {
  id: number;
  reconciliationReference: string;
  reconciliationScope?: string;
  status: string;
  recordsExamined?: number;
  discrepanciesDetected?: number;
  discrepanciesResolved?: number;
  startedAt?: string;
  completedAt?: string;
}

export interface BudgetDiscrepancy {
  id: number;
  discrepancyReference: string;
  category: string;
  severity: string;
  financialRecordType?: string;
  financialRecordId?: string;
  expectedAmount?: number;
  observedAmount?: number;
  differenceAmount?: number;
  currency?: string;
  investigationStatus: string;
  resolutionReason?: string;
  createdAt?: string;
}

export interface RecoverableBudget {
  companyId: number;
  campaignId: number;
  currency: string;
  allocatedBudget: number;
  reservedAmount: number;
  consumedAmount: number;
  availableBudget: number;
  recoveredAmount: number;
  recoverableAmount: number;
  activeReservationCount: number;
  campaignStatus: string;
  isEligibleForRecovery: boolean;
  ineligibilityReason?: string;
}

export interface BudgetRecoveryRecord {
  id: number;
  recoveryReference: string;
  currency: string;
  recoveredAmount: number;
  previousAllocatedBudget: number;
  newAllocatedBudget: number;
  recoveryStatus: string;
  reasonCode?: string;
  recoveryReason?: string;
  createdAt?: string;
}

export interface EnterpriseContract {
  id: number;
  contractNumber: string;
  title?: string;
  status: string;
  currency?: string;
  committedSeats?: number;
  billingInterval?: string;
  minimumFinancialCommitment?: number;
  contractOwnerEmail?: string;
  currentVersionNumber?: number;
  effectiveFrom?: string;
  effectiveTo?: string;
  approvedAt?: string;
}

export interface ContractPricingBreakdown {
  contractPriceApplied: boolean;
  contractNumber?: string;
  planName?: string;
  billingInterval?: string;
  currency: string;
  standardPlanPrice?: number;
  negotiatedBasePrice?: number;
  committedSeats?: number;
  requestedSeats?: number;
  discountAmount?: number;
  taxAmount?: number;
  finalPayableAmount: number;
  pricingExplanation?: string;
}

export interface ContractVersion {
  id: number;
  versionNumber: number;
  status?: string;
  effectiveFrom?: string;
  createdAt?: string;
}

export interface ContractDocument {
  id: number;
  documentName?: string;
  documentType?: string;
  uploadedAt?: string;
  downloadUrl?: string;
}

export interface SubscriptionException {
  id: number;
  exceptionNumber: string;
  category: string;
  exceptionType: string;
  status: string;
  riskLevel: string;
  title: string;
  justification: string;
  requestedSeatLimit?: number;
  requestedQuotaLimit?: number;
  effectiveFrom?: string;
  effectiveTo?: string;
  currentlyEffective?: boolean;
  createdAt?: string;
}

export interface EffectiveSubscriptionAccess {
  companyId: number;
  standardStatus?: string;
  effectiveStatus?: string;
  standardSeatLimit?: number;
  effectiveSeatLimit?: number;
  suspensionExempt: boolean;
  accessGranted: boolean;
  activeExceptionCount: number;
  explanation?: string;
}
