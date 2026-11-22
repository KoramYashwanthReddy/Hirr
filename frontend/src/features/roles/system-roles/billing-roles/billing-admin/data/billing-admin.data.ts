import { BillingAdminMetrics } from '../types/billing-admin.types';

export const DEFAULT_BILLING_ADMIN_METRICS: BillingAdminMetrics = {
  mrrFormatted: '$384,250',
  activeSubscribersCount: 1420,
  failedDunningRatePct: 0.82,
  gateways: [
    {
      id: 'gw-stripe-primary',
      gatewayName: 'Stripe Global Enterprise',
      isPrimary: true,
      webhookLatencyMs: 142,
      successRatePct: 99.4,
      status: 'OPERATIONAL',
    },
    {
      id: 'gw-razorpay-in',
      gatewayName: 'Razorpay India Subscriptions',
      isPrimary: false,
      webhookLatencyMs: 188,
      successRatePct: 98.9,
      status: 'OPERATIONAL',
    },
  ],
  subscriptionTiers: [
    {
      id: 'tier-starter',
      name: 'Startup Tier',
      monthlyPrice: 199,
      activeSubscribers: 820,
      jobPostLimit: 5,
      candidateSearchLimit: 100,
      status: 'ACTIVE',
    },
    {
      id: 'tier-growth',
      name: 'Growth Scale',
      monthlyPrice: 599,
      activeSubscribers: 430,
      jobPostLimit: 25,
      candidateSearchLimit: 500,
      status: 'ACTIVE',
    },
    {
      id: 'tier-enterprise',
      name: 'Custom Enterprise',
      monthlyPrice: 1899,
      activeSubscribers: 170,
      jobPostLimit: 999,
      candidateSearchLimit: 5000,
      status: 'ACTIVE',
    },
  ],
};
