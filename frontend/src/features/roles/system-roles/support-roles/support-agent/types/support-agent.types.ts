import { SupportTicketItem } from '../../common/types/support-common.types';

export type AgentInboxView = 'ALL' | 'ASSIGNED_TO_ME' | 'UNASSIGNED' | 'HIGH_PRIORITY';

export interface AgentAvailabilityState {
  status: 'AVAILABLE' | 'BUSY' | 'AWAY' | 'OFFLINE';
  activeTickets?: number;
  maxCapacity?: number;
}

export interface LiveChatSession {
  id: string | number;
  sessionId?: string;
  topic?: string;
  customerName?: string;
  customerEmail?: string;
  status: string;
  createdAt?: string;
}

export interface LiveChatMessage {
  id?: string | number;
  senderName?: string;
  senderType?: string;
  content: string;
  createdAt?: string;
}

export interface SavedReplyItem {
  id: string | number;
  title: string;
  content: string;
  category?: string;
}

export interface TicketAttachmentItem {
  id: string | number;
  fileName: string;
  fileSize?: number;
  contentType?: string;
  scanStatus?: string;
}

export interface AgentTicketMessage {
  id?: string | number;
  senderName?: string;
  senderRole?: string;
  content: string;
  createdAt?: string;
}

export interface AgentInternalNote {
  id?: string | number;
  authorName?: string;
  noteType?: string;
  content: string;
  createdAt?: string;
}

export interface SupportAgentTicket extends SupportTicketItem {
  assignedToMe?: boolean;
  assignedAgent?: string;
}
