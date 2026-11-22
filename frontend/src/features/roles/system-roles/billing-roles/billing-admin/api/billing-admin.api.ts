import { BillingAdminMetrics } from '../types/billing-admin.types';
import { DEFAULT_BILLING_ADMIN_METRICS } from '../data/billing-admin.data';

export const billingAdminApi = {
  fetchMetrics: async (): Promise<BillingAdminMetrics> => {
    return Promise.resolve(DEFAULT_BILLING_ADMIN_METRICS);
  },
  syncGateway: async (gatewayId: string): Promise<{ success: boolean; message: string }> => {
    return Promise.resolve({
      success: true,
      message: `Gateway ${gatewayId} webhooks synced successfully.`,
    });
  },
};
