import { SupportTicketItem } from '../../common/types/support-common.types';

export interface TeamQueueItem {
  id: number | string;
  name: string;
  code?: string;
  activeTicketCount?: number;
  priorityTier?: string;
  status?: string;
}

export interface TeamAgentAvailability {
  agentId: number | string;
  agentName?: string;
  name?: string;
  email?: string;
  status: string;
  activeTickets?: number;
  maxCapacity?: number;
}

export interface TicketMessageItem {
  id?: number | string;
  senderName?: string;
  senderRole?: string;
  content: string;
  createdAt?: string;
}

export interface TicketInternalNoteItem {
  id?: number | string;
  authorName?: string;
  noteType?: string;
  content: string;
  createdAt?: string;
}

export interface OwnershipHistoryItem {
  id?: number | string;
  fromAgentName?: string;
  toAgentName?: string;
  reason?: string;
  changedBy?: string;
  createdAt?: string;
}

export interface TeamLeadTicket extends SupportTicketItem {
  queueName?: string;
  version?: number;
}
