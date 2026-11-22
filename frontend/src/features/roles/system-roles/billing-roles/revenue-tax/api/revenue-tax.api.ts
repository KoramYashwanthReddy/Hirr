import { RevenueTaxMetrics } from '../types/revenue-tax.types';
import { DEFAULT_REVENUE_TAX_METRICS } from '../data/revenue-tax.data';

export const revenueTaxApi = {
  fetchMetrics: async (): Promise<RevenueTaxMetrics> => {
    return Promise.resolve(DEFAULT_REVENUE_TAX_METRICS);
  },
  recalculateAmortization: async (): Promise<{ success: boolean; message: string }> => {
    return Promise.resolve({
      success: true,
      message: 'ASC 606 deferred revenue amortization waterfall recalculated successfully.',
    });
  },
};
