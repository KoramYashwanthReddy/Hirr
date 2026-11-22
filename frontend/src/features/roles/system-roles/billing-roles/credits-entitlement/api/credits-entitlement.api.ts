import { CreditsEntitlementMetrics } from '../types/credits-entitlement.types';
import { DEFAULT_CREDITS_ENTITLEMENT_METRICS } from '../data/credits-entitlement.data';

export const creditsEntitlementApi = {
  fetchMetrics: async (): Promise<CreditsEntitlementMetrics> => {
    return new Promise((resolve) => {
      setTimeout(() => resolve(DEFAULT_CREDITS_ENTITLEMENT_METRICS), 150);
    });
  },
  grantCredits: async (_companyId: string, _credits: number, _reason: string): Promise<boolean> => {
    return new Promise((resolve) => {
      setTimeout(() => resolve(true), 200);
    });
  },
};
