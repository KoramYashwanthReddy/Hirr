import { useState, useEffect, useCallback } from 'react';
import { ReferralInvestigationItem, ReferralKillSwitchState } from '../types/system-admin-referrals.types';
import { systemAdminReferralsGovernanceApi } from '../api/system-admin-referrals-governance.api';

export const useSystemAdminReferralRisk = () => {
  const [investigations, setInvestigations] = useState<ReferralInvestigationItem[]>([]);
  const [killSwitch, setKillSwitch] = useState<ReferralKillSwitchState | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [inv, ks] = await Promise.all([
        systemAdminReferralsGovernanceApi.getInvestigations(),
        systemAdminReferralsGovernanceApi.getKillSwitch(),
      ]);
      setInvestigations(inv);
      setKillSwitch(ks);
    } catch (err: any) {
      setError(err.message || 'Failed to load referral risk controls');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const runSweep = async () => {
    const ok = await systemAdminReferralsGovernanceApi.runRiskSweep();
    if (ok) {
      setActionSuccess('Risk detection sweep initiated successfully.');
      await loadData();
    } else {
      setError('Failed to trigger risk detection sweep.');
    }
  };

  const applyDecision = async (caseReference: string, decision: string, notes?: string) => {
    const ok = await systemAdminReferralsGovernanceApi.recordCaseDecision(caseReference, decision, notes);
    if (ok) {
      setActionSuccess(`Case ${caseReference} decision recorded: ${decision}.`);
      await loadData();
    } else {
      setError('Failed to record investigation decision.');
    }
  };

  const toggleEmergencyStop = async (activate: boolean, reason: string) => {
    const ok = activate
      ? await systemAdminReferralsGovernanceApi.activateKillSwitch({ scope: 'GLOBAL', reason })
      : await systemAdminReferralsGovernanceApi.deactivateKillSwitch(1);
    if (ok) {
      setActionSuccess(`Emergency referral stop ${activate ? 'activated' : 'restored'}.`);
      await loadData();
    } else {
      setError(`Failed to ${activate ? 'activate' : 'restore'} emergency stop.`);
    }
  };

  return {
    investigations,
    killSwitch,
    loading,
    error,
    actionSuccess,
    clearSuccess: () => setActionSuccess(null),
    runSweep,
    applyDecision,
    toggleEmergencyStop,
    refresh: loadData,
  };
};
