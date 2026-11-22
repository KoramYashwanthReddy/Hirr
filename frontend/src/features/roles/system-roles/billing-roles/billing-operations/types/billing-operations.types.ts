export interface UncollectedInvoiceItem {
  id: string;
  companyName: string;
  invoiceNumber: string;
  amountDue: number;
  dueDate: string;
  dunningStage: 'STAGE_1' | 'STAGE_2' | 'STAGE_3' | 'GRACE_PERIOD';
  status: 'OVERDUE' | 'FAILED_RETRY' | 'PENDING_CAPTURE';
}

export interface BillingReconciliationSummary {
  reconciledTodayFormatted: string;
  gatewayDiscrepancyCount: number;
  unallocatedCreditsCount: number;
  settlementBatchStatus: 'SETTLED' | 'PENDING_BATCH';
}

export interface BillingOpsMetrics {
  uncollectedTotalFormatted: string;
  pendingInvoicesCount: number;
  dunningRecoveryRatePct: number;
  invoices: UncollectedInvoiceItem[];
  reconciliation: BillingReconciliationSummary;
}
