import { useState, useEffect, useCallback } from 'react';
import { ReferralPolicyItem } from '../types/system-admin-referrals.types';
import { systemAdminReferralsGovernanceApi } from '../api/system-admin-referrals-governance.api';

export const useSystemAdminReferralPolicies = () => {
  const [policies, setPolicies] = useState<ReferralPolicyItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const loadPolicies = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await systemAdminReferralsGovernanceApi.getPolicies();
      setPolicies(data);
    } catch (err: any) {
      setError(err.message || 'Failed to load referral policies');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadPolicies();
  }, [loadPolicies]);

  const publishPolicy = async (policyKey: string) => {
    const ok = await systemAdminReferralsGovernanceApi.publishPolicy(policyKey);
    if (ok) {
      setActionSuccess(`Policy ${policyKey} published successfully.`);
      await loadPolicies();
    } else {
      setError(`Failed to publish policy ${policyKey}.`);
    }
  };

  return {
    policies,
    loading,
    error,
    actionSuccess,
    clearSuccess: () => setActionSuccess(null),
    publishPolicy,
    refresh: loadPolicies,
  };
};
