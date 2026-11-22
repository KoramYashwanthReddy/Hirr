import { BillingOpsMetrics } from '../types/billing-operations.types';

export const DEFAULT_BILLING_OPS_METRICS: BillingOpsMetrics = {
  uncollectedTotalFormatted: '$42,850',
  pendingInvoicesCount: 28,
  dunningRecoveryRatePct: 94.6,
  invoices: [
    {
      id: 'inv-98214',
      companyName: 'Apex Cloud Logistics',
      invoiceNumber: 'INV-2026-0814',
      amountDue: 2450,
      dueDate: '2026-11-14',
      dunningStage: 'STAGE_2',
      status: 'OVERDUE',
    },
    {
      id: 'inv-98215',
      companyName: 'Nova BioTech Labs',
      invoiceNumber: 'INV-2026-0815',
      amountDue: 599,
      dueDate: '2026-11-17',
      dunningStage: 'STAGE_1',
      status: 'FAILED_RETRY',
    },
    {
      id: 'inv-98216',
      companyName: 'Starlight Media Group',
      invoiceNumber: 'INV-2026-0816',
      amountDue: 1899,
      dueDate: '2026-11-18',
      dunningStage: 'GRACE_PERIOD',
      status: 'PENDING_CAPTURE',
    },
  ],
  reconciliation: {
    reconciledTodayFormatted: '$128,400',
    gatewayDiscrepancyCount: 0,
    unallocatedCreditsCount: 2,
    settlementBatchStatus: 'SETTLED',
  },
};
