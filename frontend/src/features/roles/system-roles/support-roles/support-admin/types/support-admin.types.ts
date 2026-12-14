export interface SupportTeamRecord {
  id: number | string;
  name: string;
  scopeType?: string;
  companyId?: number | string | null;
  status?: string;
}

export interface SupportCategoryRecord {
  id: number | string;
  code: string;
  displayName?: string;
  name?: string;
  displayOrder?: number;
  active?: boolean;
}

export interface SupportPriorityRecord {
  id?: number | string;
  code: string;
  displayName?: string;
  name?: string;
  targetFirstResponseMinutes?: number;
  targetResolutionMinutes?: number;
  active?: boolean;
}

export interface SupportStatusRecord {
  id?: number | string;
  code: string;
  displayName?: string;
  terminal?: boolean;
  active?: boolean;
}

export type SupportAdminTab =
  | 'teams'
  | 'queues'
  | 'categories'
  | 'priorities'
  | 'lifecycle'
  | 'sla'
  | 'routing'
  | 'saved-replies'
  | 'audit';

export interface SupportAdminGenericRow {
  id?: number | string;
  policyId?: number | string;
  templateId?: number | string;
  name?: string;
  title?: string;
  code?: string;
  status?: string;
  active?: boolean;
  enabled?: boolean;
  archived?: boolean;
  priorityTier?: string;
  activeTicketCount?: number;
  memberCount?: number;
  targetFirstResponseMinutes?: number;
  targetResolutionMinutes?: number;
  category?: string;
  action?: string;
  actorEmail?: string;
  createdAt?: string;
  [key: string]: unknown;
}
