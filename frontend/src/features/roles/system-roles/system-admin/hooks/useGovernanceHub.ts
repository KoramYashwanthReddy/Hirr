import { useCallback, useEffect, useState } from 'react';
import { iamGovernanceApi } from '../api/iam-governance.api';
import type { PagedResult } from '../types/iam-admin.types';
import type {
  BulkApprovalResult,
  GovernanceHubDashboard,
  PersonalAccessRequestItem,
  PolicyChangeRequestItem,
  PolicySimulationResult,
  PolicyVersionComparison,
  PolicyVersionSummary,
  UnifiedApprovalItem,
} from '../types/iam-governance.types';

export function useGovernanceHub(tenantId?: number) {
  const [dashboard, setDashboard] = useState<GovernanceHubDashboard | null>(null);
  const [policies, setPolicies] = useState<PolicyVersionSummary[]>([]);
  const [policyRequests, setPolicyRequests] = useState<PagedResult<PolicyChangeRequestItem> | null>(null);
  const [inbox, setInbox] = useState<UnifiedApprovalItem[]>([]);
  const [myRequests, setMyRequests] = useState<PagedResult<PersonalAccessRequestItem> | null>(null);
  const [simulation, setSimulation] = useState<PolicySimulationResult | null>(null);
  const [comparison, setComparison] = useState<PolicyVersionComparison | null>(null);
  const [bulkResult, setBulkResult] = useState<BulkApprovalResult | null>(null);

  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [dash, pols, polReqs, inb] = await Promise.all([
        iamGovernanceApi.getDashboard(tenantId),
        iamGovernanceApi.listPolicies(tenantId),
        iamGovernanceApi.listPolicyRequests(tenantId),
        iamGovernanceApi.listUnifiedInbox(tenantId),
      ]);
      setDashboard(dash);
      setPolicies(pols);
      setPolicyRequests(polReqs);
      setInbox(inb);
      try {
        setMyRequests(await iamGovernanceApi.listMyAccessRequests());
      } catch {
        // Optional when user has no personal access requests
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load governance hub.');
    } finally {
      setLoading(false);
    }
  }, [tenantId]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const runAction = useCallback(
    async (fn: () => Promise<unknown>, successText: string) => {
      setSubmitting(true);
      setError(null);
      setMessage(null);
      try {
        await fn();
        setMessage(successText);
        await refresh();
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Governance operation failed.');
      } finally {
        setSubmitting(false);
      }
    },
    [refresh],
  );

  return {
    dashboard,
    policies,
    policyRequests,
    inbox,
    myRequests,
    simulation,
    setSimulation,
    comparison,
    setComparison,
    bulkResult,
    setBulkResult,
    loading,
    submitting,
    error,
    message,
    refresh,
    runAction,
  };
}
