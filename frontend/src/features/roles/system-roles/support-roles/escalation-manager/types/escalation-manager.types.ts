export interface EscalationWorkspaceMetrics {
  activeEscalations?: number;
  pendingAcceptance?: number;
  slaPausedCount?: number;
  resolvedToday?: number;
}

export interface EscalationRecord {
  id: number | string;
  referenceCode?: string;
  ticketReference?: string;
  title?: string;
  subject?: string;
  severity?: string;
  priority?: string;
  status: string;
  ownerName?: string;
  slaPaused?: boolean;
  createdAt?: string;
}
