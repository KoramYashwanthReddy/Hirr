import { SupportTicketItem } from '../../common/types/support-common.types';

export type BillingSupportTab = 'tickets' | 'refunds' | 'disputes' | 'reconciliation';

export interface RefundRequestItem {
  id: number | string;
  referenceCode?: string;
  transactionReference?: string;
  amountCents?: number;
  amount?: number;
  currency?: string;
  status: string;
  reason?: string;
  createdAt?: string;
}

export interface BillingDisputeItem {
  id: number | string;
  referenceCode?: string;
  disputeType?: string;
  amount?: number;
  status: string;
  createdAt?: string;
}

export interface RefundStatsSummary {
  pendingCount?: number;
  approvedCount?: number;
  executedCount?: number;
  disputedCount?: number;
}

export type BillingTicketItem = SupportTicketItem;
