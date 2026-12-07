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

export type SupportAdminTab = 'teams' | 'categories' | 'priorities' | 'lifecycle';
