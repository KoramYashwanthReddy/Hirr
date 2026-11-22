import { RefundDisputesMetrics } from '../types/refund-disputes.types';
import { DEFAULT_REFUND_DISPUTES_METRICS } from '../data/refund-disputes.data';

export const refundDisputesApi = {
  fetchMetrics: async (): Promise<RefundDisputesMetrics> => {
    return Promise.resolve(DEFAULT_REFUND_DISPUTES_METRICS);
  },
  approveRefund: async (refundId: string): Promise<{ success: boolean; message: string }> => {
    return Promise.resolve({
      success: true,
      message: `Refund ${refundId} approved and submitted to payment gateway.`,
    });
  },
};
