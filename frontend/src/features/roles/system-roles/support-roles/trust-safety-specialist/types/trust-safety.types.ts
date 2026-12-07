export interface TrustSafetyDashboardMetrics {
  openInvestigations?: number;
  highRiskCount?: number;
  escalatedCount?: number;
  closedCount?: number;
}

export interface TrustSafetyInvestigation {
  id: number | string;
  referenceCode?: string;
  title?: string;
  subject?: string;
  category?: string;
  severity?: string;
  status: string;
  assigneeName?: string;
  createdAt?: string;
}

export interface TrustSafetyNote {
  id?: number | string;
  authorName?: string;
  content: string;
  createdAt?: string;
}
