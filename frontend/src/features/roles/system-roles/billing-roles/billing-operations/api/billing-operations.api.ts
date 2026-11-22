import { BillingOpsMetrics } from '../types/billing-operations.types';
import { DEFAULT_BILLING_OPS_METRICS } from '../data/billing-operations.data';

export const billingOperationsApi = {
  fetchMetrics: async (): Promise<BillingOpsMetrics> => {
    return Promise.resolve(DEFAULT_BILLING_OPS_METRICS);
  },
  triggerManualCapture: async (invoiceId: string): Promise<{ success: boolean; message: string }> => {
    return Promise.resolve({
      success: true,
      message: `Manual capture for invoice ${invoiceId} dispatched via primary gateway.`,
    });
  },
};
