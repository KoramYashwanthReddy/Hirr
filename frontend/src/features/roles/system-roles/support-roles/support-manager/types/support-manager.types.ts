import { SupportTicketItem } from '../../common/types/support-common.types';

export interface ManagerWorkloadSummary {
  totalAgents?: number;
  availableAgents?: number;
  busyAgents?: number;
  activeTickets?: number;
  utilizationPercentage?: number;
  unassignedPool?: number;
}

export interface ManagerAgentItem {
  agentId: number | string;
  agentName?: string;
  name?: string;
  availabilityStatus?: string;
  status?: string;
  activeTicketCount?: number;
  activeTickets?: number;
  maxCapacity?: number;
}

export interface ManagerNoteItem {
  id?: number | string;
  authorName?: string;
  content: string;
  createdAt?: string;
}

export interface ManagerHistoryItem {
  id?: number | string;
  fromAgentName?: string;
  toAgentName?: string;
  reason?: string;
  createdAt?: string;
}

export type ManagerBacklogTicket = SupportTicketItem;
