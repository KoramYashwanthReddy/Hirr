import { useState, useEffect, useCallback } from 'react';
import { ReferralDisputeItem } from '../types/system-admin-referrals.types';
import { systemAdminReferralsOperationsApi } from '../api/system-admin-referrals-operations.api';

export const useSystemAdminReferralDisputes = () => {
  const [disputes, setDisputes] = useState<ReferralDisputeItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const loadDisputes = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await systemAdminReferralsOperationsApi.getDisputes();
      setDisputes(data);
    } catch (err: any) {
      setError(err.message || 'Failed to load referral disputes');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDisputes();
  }, [loadDisputes]);

  const adjudicateDispute = async (disputeReference: string, outcome: string, notes?: string) => {
    const ok = await systemAdminReferralsOperationsApi.resolveDispute(disputeReference, outcome, notes);
    if (ok) {
      setActionSuccess(`Dispute ${disputeReference} adjudication recorded: ${outcome}.`);
      await loadDisputes();
    } else {
      setError(`Failed to adjudicate dispute ${disputeReference}.`);
    }
  };

  return {
    disputes,
    loading,
    error,
    actionSuccess,
    clearSuccess: () => setActionSuccess(null),
    adjudicateDispute,
    refresh: loadDisputes,
  };
};
