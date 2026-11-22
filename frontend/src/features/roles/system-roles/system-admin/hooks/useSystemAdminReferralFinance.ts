import { useState, useEffect, useCallback } from 'react';
import {
  ReferralFinancialLedgerSummary,
  ReferralDisputeItem,
  FinancialReconciliationSummary,
  FinancialReconciliationRun,
} from '../types/system-admin-referrals.types';
import { systemAdminReferralsOperationsApi } from '../api/system-admin-referrals-operations.api';

export const useSystemAdminReferralFinance = () => {
  const [ledger, setLedger] = useState<ReferralFinancialLedgerSummary | null>(null);
  const [disputes, setDisputes] = useState<ReferralDisputeItem[]>([]);
  const [reconciliation, setReconciliation] = useState<FinancialReconciliationSummary | null>(null);
  const [lastReconciliationRun, setLastReconciliationRun] = useState<FinancialReconciliationRun | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ledg, disp, rec] = await Promise.all([
        systemAdminReferralsOperationsApi.getFinancialLedger(),
        systemAdminReferralsOperationsApi.getDisputes(),
        systemAdminReferralsOperationsApi.getReconciliationSummary(),
      ]);
      setLedger(ledg);
      setDisputes(disp);
      setReconciliation(rec);
    } catch (err: any) {
      setError(err.message || 'Failed to load referral financials');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const runReconciliation = async () => {
    const res = await systemAdminReferralsOperationsApi.executeReconciliation();
    if (res) {
      setLastReconciliationRun(res);
      setActionSuccess(`Financial reconciliation finished with status: ${res.status}.`);
      await loadData();
    } else {
      setError('Failed to execute reconciliation audit.');
    }
  };

  return {
    ledger,
    disputes,
    reconciliation,
    lastReconciliationRun,
    loading,
    error,
    actionSuccess,
    clearSuccess: () => setActionSuccess(null),
    runReconciliation,
    refresh: loadData,
  };
};
