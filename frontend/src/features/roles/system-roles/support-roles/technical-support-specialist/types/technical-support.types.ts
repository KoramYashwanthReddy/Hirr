import { SupportTicketItem } from '../../common/types/support-common.types';

export type TechnicalSupportTicket = SupportTicketItem;

export interface TechnicalNoteItem {
  id?: string | number;
  authorName?: string;
  content: string;
  createdAt?: string;
}

export interface TechnicalHistoryItem {
  id?: string | number;
  action?: string;
  reason?: string;
  actorName?: string;
  createdAt?: string;
}

export interface TechnicalEvidenceItem {
  id?: string | number;
  fileName: string;
  scanStatus?: string;
}
