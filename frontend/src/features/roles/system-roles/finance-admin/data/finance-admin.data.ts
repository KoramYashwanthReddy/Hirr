import { FinanceMetricsData } from '../types/finance-admin.types';

export const DEFAULT_FINANCE_DATA: FinanceMetricsData = {
  mrrFormatted: '$148,250',
  arrFormatted: '$1.78M',
  burnRateFormatted: '$22,400 / mo',
  credits: {
    totalIssued: 84500,
    totalRedeemed: 62100,
    reserveBalance: 22400,
    burnRatePerDay: 480,
  },
  pendingRefundRequestsCount: 1,
  activeDisputesCount: 0,
  slaBreachPenaltyExposure: '$0.00',
  recentTransactions: [
    {
      id: 'TX-9021',
      companyName: 'Acme Enterprise Corp',
      type: 'SUBSCRIPTION',
      amountFormatted: '$4,800.00',
      timestamp: 'Nov 18, 2026',
      status: 'SETTLED',
    },
    {
      id: 'TX-9022',
      companyName: 'Nexus Global Logistics',
      type: 'CREDIT_PURCHASE',
      amountFormatted: '$1,200.00',
      timestamp: 'Nov 18, 2026',
      status: 'SETTLED',
    },
    {
      id: 'TX-9023',
      companyName: 'Apex Cloud Solutions',
      type: 'SUBSCRIPTION',
      amountFormatted: '$9,600.00',
      timestamp: 'Nov 17, 2026',
      status: 'SETTLED',
    },
  ],
  refundApprovals: [
    {
      id: 'REF-301',
      companyName: 'Hyperion Analytics',
      amountFormatted: '$450.00',
      reason: 'Unused recruiter seats due to organizational restructuring',
      requestedBy: 'billing@hyperion.io',
      requestedAt: 'Nov 18, 2026',
      status: 'PENDING_REVIEW',
    },
  ],
};
