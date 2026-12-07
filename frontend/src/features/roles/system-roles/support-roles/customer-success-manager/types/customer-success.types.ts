export interface CustomerSuccessDashboardMetrics {
  activeRelationships?: number;
  atRiskCount?: number;
  healthyCount?: number;
  openObjectives?: number;
}

export interface CustomerRelationshipItem {
  id: number | string;
  companyName?: string;
  accountName?: string;
  healthStatus?: string;
  healthScore?: number;
  ownerName?: string;
  tier?: string;
  updatedAt?: string;
}

export interface CustomerObjectiveItem {
  id: number | string;
  title: string;
  status: string;
}
