export interface ChargebackDisputeItem {
  id: string;
  disputeCaseNumber: string;
  originalChargeAmount: number;
  customerClaimReason: string;
  cardNetwork: 'VISA' | 'MASTERCARD' | 'AMEX';
  submissionDeadline: string;
  status: 'EVIDENCE_REQUIRED' | 'SUBMITTED_TO_BANK' | 'DISPUTE_WON' | 'DISPUTE_LOST';
}

export interface DisputeRefundApprovalItem {
  id: string;
  companyName: string;
  requestedAmount: number;
  reason: string;
  riskScorePct: number;
  requestedAt: string;
  status: 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED';
}

export interface RefundDisputesMetrics {
  activeDisputesCount: number;
  disputedVolumeFormatted: string;
  chargebackWinRatePct: number;
  pendingRefundApprovalsCount: number;
  disputes: ChargebackDisputeItem[];
  refundApprovals: DisputeRefundApprovalItem[];
}
