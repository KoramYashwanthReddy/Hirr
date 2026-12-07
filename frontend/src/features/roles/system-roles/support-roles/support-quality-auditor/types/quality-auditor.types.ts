import { SupportTicketItem } from '../../common/types/support-common.types';

export interface QualityAuditSummary {
  totalRuns?: number;
  verifiedCount?: number;
  flaggedCount?: number;
  complianceScore?: number;
}

export interface QualityAuditRunItem {
  id: number | string;
  runCode?: string;
  scope?: string;
  verificationStatus?: string;
  integritySeal?: string;
  createdAt?: string;
}

export type QualityAuditTicket = SupportTicketItem;
