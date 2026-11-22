import { useState, useEffect, useCallback } from 'react';
import { ReferralAuditEventItem, DualControlApprovalItem } from '../types/system-admin-referrals.types';
import { systemAdminReferralsOperationsApi } from '../api/system-admin-referrals-operations.api';
import { systemAdminReferralsGovernanceApi } from '../api/system-admin-referrals-governance.api';

export const useSystemAdminReferralAudit = () => {
  const [auditEvents, setAuditEvents] = useState<ReferralAuditEventItem[]>([]);
  const [dualControl, setDualControl] = useState<DualControlApprovalItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [events, dc] = await Promise.all([
        systemAdminReferralsOperationsApi.getAuditEvents(),
        systemAdminReferralsGovernanceApi.getDualControl(),
      ]);
      setAuditEvents(events);
      setDualControl(dc);
    } catch (err: any) {
      setError(err.message || 'Failed to load audit and dual-control records');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const actOnApproval = async (id: string, approve: boolean, notes?: string) => {
    const ok = await systemAdminReferralsGovernanceApi.actOnDualControl(id, approve, notes);
    if (ok) {
      setActionSuccess(`Dual-control request ${id} ${approve ? 'approved' : 'rejected'}.`);
      await loadData();
    } else {
      setError('Failed to act on dual-control request.');
    }
  };

  const generateReport = async (reportType: string) => {
    const ok = await systemAdminReferralsOperationsApi.generateAuditReport(reportType);
    if (ok) {
      setActionSuccess(`Compliance audit report (${reportType}) requested successfully.`);
      await loadData();
    } else {
      setError('Failed to generate compliance report.');
    }
  };

  return {
    auditEvents,
    dualControl,
    loading,
    error,
    actionSuccess,
    clearSuccess: () => setActionSuccess(null),
    refresh: loadData,
    actOnApproval,
    generateReport,
  };
};
