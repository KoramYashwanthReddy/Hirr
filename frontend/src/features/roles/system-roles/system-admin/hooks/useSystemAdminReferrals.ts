import { useState, useEffect, useCallback } from 'react';
import { ReferralCommandCenterOverview, ReferralCampaignSummary } from '../types/system-admin-referrals.types';
import { systemAdminReferralsCoreApi } from '../api/system-admin-referrals-core.api';

export const useSystemAdminReferrals = () => {
  const [overview, setOverview] = useState<ReferralCommandCenterOverview | null>(null);
  const [campaigns, setCampaigns] = useState<ReferralCampaignSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [timePreset, setTimePreset] = useState('30d');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ov, camps] = await Promise.all([
        systemAdminReferralsCoreApi.getOverview(timePreset),
        systemAdminReferralsCoreApi.getCampaigns(),
      ]);
      setOverview(ov);
      setCampaigns(camps);
    } catch (err: any) {
      setError(err.message || 'Failed to load referral command center');
    } finally {
      setLoading(false);
    }
  }, [timePreset]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  return {
    overview,
    campaigns,
    loading,
    error,
    timePreset,
    setTimePreset,
    refresh: loadData,
  };
};
