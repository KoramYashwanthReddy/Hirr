import { useState, useCallback } from 'react';
import { CreditsEntitlementMetrics } from '../types/credits-entitlement.types';
import { DEFAULT_CREDITS_ENTITLEMENT_METRICS } from '../data/credits-entitlement.data';
import { creditsEntitlementApi } from '../api/credits-entitlement.api';

export const useCreditsEntitlement = () => {
  const [metrics, setMetrics] = useState<CreditsEntitlementMetrics>(DEFAULT_CREDITS_ENTITLEMENT_METRICS);
  const [isSyncing, setIsSyncing] = useState<boolean>(false);

  const syncTelemetry = useCallback(async () => {
    setIsSyncing(true);
    try {
      const data = await creditsEntitlementApi.fetchMetrics();
      setMetrics(data);
    } finally {
      setIsSyncing(false);
    }
  }, []);

  const grantCredits = useCallback(async (companyId: string, credits: number, reason: string) => {
    const success = await creditsEntitlementApi.grantCredits(companyId, credits, reason);
    if (success) {
      setMetrics((prev) => ({
        ...prev,
        totalCirculatingCredits: prev.totalCirculatingCredits + credits,
      }));
    }
    return success;
  }, []);

  return {
    metrics,
    isSyncing,
    syncTelemetry,
    grantCredits,
  };
};
