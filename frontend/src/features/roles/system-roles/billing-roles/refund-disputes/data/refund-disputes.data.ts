import { RefundDisputesMetrics } from '../types/refund-disputes.types';

export const DEFAULT_REFUND_DISPUTES_METRICS: RefundDisputesMetrics = {
  activeDisputesCount: 4,
  disputedVolumeFormatted: '$3,840',
  chargebackWinRatePct: 82.5,
  pendingRefundApprovalsCount: 2,
  disputes: [
    {
      id: 'dsp-10492',
      disputeCaseNumber: 'DSP-US-2026-0041',
      originalChargeAmount: 1899,
      customerClaimReason: 'Unrecognized recurring enterprise charge',
      cardNetwork: 'VISA',
      submissionDeadline: '2026-11-24',
      status: 'EVIDENCE_REQUIRED',
    },
    {
      id: 'dsp-10493',
      disputeCaseNumber: 'DSP-EU-2026-0019',
      originalChargeAmount: 599,
      customerClaimReason: 'Canceled subscription prior to monthly billing',
      cardNetwork: 'MASTERCARD',
      submissionDeadline: '2026-11-28',
      status: 'SUBMITTED_TO_BANK',
    },
    {
      id: 'dsp-10490',
      disputeCaseNumber: 'DSP-US-2026-0038',
      originalChargeAmount: 199,
      customerClaimReason: 'Duplicate transaction charged twice',
      cardNetwork: 'AMEX',
      submissionDeadline: '2026-11-12',
      status: 'DISPUTE_WON',
    },
  ],
  refundApprovals: [
    {
      id: 'ref-req-841',
      companyName: 'Vanguard Retail Systems',
      requestedAmount: 599,
      reason: 'Accidental plan upgrade duplicate invoice credit',
      riskScorePct: 4,
      requestedAt: '2026-11-18 14:22',
      status: 'PENDING_APPROVAL',
    },
    {
      id: 'ref-req-842',
      companyName: 'Helios Data Solutions',
      requestedAmount: 199,
      reason: 'Unused candidate search credits refund request',
      riskScorePct: 12,
      requestedAt: '2026-11-19 01:10',
      status: 'PENDING_APPROVAL',
    },
  ],
};
