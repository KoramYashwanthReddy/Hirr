export type SupportNavKey =
  | 'agent'
  | 'specialist'
  | 'lead'
  | 'manager'
  | 'admin'
  | 'auditor'
  | 'technical'
  | 'billing'
  | 'trust-safety'
  | 'escalation'
  | 'customer-success'
  | 'quality-auditor'
  | 'support-lead'
  | 'modules';

export interface SupportNavRouteItem {
  key: SupportNavKey;
  title: string;
  href: string;
  roles: string[];
}

export interface SupportKpiItem {
  id: string;
  label: string;
  value: string | number;
  subtitle: string;
  valueColor?: string;
}

export interface SupportApiResult<T> {
  ok: boolean;
  status: number;
  data: T | null;
  error: string | null;
  correlationId: string | null;
}

export interface SupportTicketItem {
  id: number | string;
  referenceCode?: string;
  ticketNumber?: string;
  subject: string;
  description?: string;
  category?: string;
  priority?: string;
  status: string;
  requesterName?: string;
  requesterEmail?: string;
  assigneeName?: string;
  assignedAgentId?: number | string | null;
  createdAt?: string;
  updatedAt?: string;
  slaBreached?: boolean;
  slaRemainingMinutes?: number;
}
