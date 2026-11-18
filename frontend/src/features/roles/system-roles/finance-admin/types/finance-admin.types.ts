export interface FinancialTransactionItem {
  id: string;
  companyName: string;
  type: 'SUBSCRIPTION' | 'CREDIT_PURCHASE' | 'REFUND' | 'DISPUTE_HOLD';
  amountFormatted: string;
  timestamp: string;
  status: 'SETTLED' | 'PENDING' | 'REFUNDED' | 'DISPUTED';
}

export interface RefundApprovalItem {
  id: string;
  companyName: string;
  amountFormatted: string;
  reason: string;
  requestedBy: string;
  requestedAt: string;
  status: 'PENDING_REVIEW' | 'APPROVED' | 'REJECTED';
}

export interface CreditLedgerInfo {
  totalIssued: number;
  totalRedeemed: number;
  reserveBalance: number;
  burnRatePerDay: number;
}

export interface FinanceMetricsData {
  mrrFormatted: string;
  arrFormatted: string;
  burnRateFormatted: string;
  credits: CreditLedgerInfo;
  pendingRefundRequestsCount: number;
  activeDisputesCount: number;
  slaBreachPenaltyExposure: string;
  recentTransactions: FinancialTransactionItem[];
  refundApprovals: RefundApprovalItem[];
}

export interface FinanceOperationResult {
  action: string;
  success: boolean;
  message: string;
  timestamp: string;
}
