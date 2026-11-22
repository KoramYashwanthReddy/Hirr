export interface SubscriptionTierItem {
  id: string;
  name: string;
  monthlyPrice: number;
  activeSubscribers: number;
  jobPostLimit: number;
  candidateSearchLimit: number;
  status: 'ACTIVE' | 'SUNSET';
}

export interface GatewayConfiguration {
  id: string;
  gatewayName: string;
  isPrimary: boolean;
  webhookLatencyMs: number;
  successRatePct: number;
  status: 'OPERATIONAL' | 'DEGRADED';
}

export interface BillingAdminMetrics {
  mrrFormatted: string;
  activeSubscribersCount: number;
  failedDunningRatePct: number;
  gateways: GatewayConfiguration[];
  subscriptionTiers: SubscriptionTierItem[];
}
