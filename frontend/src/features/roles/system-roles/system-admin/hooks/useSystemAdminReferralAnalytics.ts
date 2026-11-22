import { useState, useEffect, useCallback } from 'react';
import { ReferralFunnelStage } from '../types/system-admin-referrals.types';
import { systemAdminReferralsAnalyticsApi } from '../api/system-admin-referrals-analytics.api';

export const useSystemAdminReferralAnalytics = () => {
  const [funnel, setFunnel] = useState<ReferralFunnelStage[]>([]);
  const [distribution, setDistribution] = useState<Record<string, number>>({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadAnalytics = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [fnl, dist] = await Promise.all([
        systemAdminReferralsAnalyticsApi.getFunnel(),
        systemAdminReferralsAnalyticsApi.getDistribution(),
      ]);
      setFunnel(fnl);
      setDistribution(dist);
    } catch (err: any) {
      setError(err.message || 'Failed to load referral analytics');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadAnalytics();
  }, [loadAnalytics]);

  return {
    funnel,
    distribution,
    loading,
    error,
    refresh: loadAnalytics,
  };
};
