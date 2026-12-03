import { useCallback, useEffect, useState } from 'react';
import { remediationGovernanceApi } from '../api/remediation-governance.api';
import type {
  CreateRemediationCasePayload,
  GovernanceExceptionItem,
  RemediationCaseItem,
  RemediationCaseStatus,
  RemediationDashboardData,
  RemediationHistoryItem,
  RequestExceptionPayload,
  RiskAcceptanceItem,
} from '../types/remediation-governance.types';

export function useRemediationGovernance(initialTenantId?: number) {
  const [tenantId, setTenantId] = useState<number | undefined>(initialTenantId);
  const [caseStatusFilter, setCaseStatusFilter] = useState<RemediationCaseStatus | undefined>(undefined);
  const [dashboard, setDashboard] = useState<RemediationDashboardData | null>(null);
  const [cases, setCases] = useState<RemediationCaseItem[]>([]);
  const [exceptions, setExceptions] = useState<GovernanceExceptionItem[]>([]);
  const [acceptances, setAcceptances] = useState<RiskAcceptanceItem[]>([]);
  const [selectedCase, setSelectedCase] = useState<RemediationCaseItem | null>(null);
  const [history, setHistory] = useState<RemediationHistoryItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const reload = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [dash, casePage, excPage, accPage] = await Promise.all([
        remediationGovernanceApi.getDashboard(tenantId),
        remediationGovernanceApi.listCases({ tenantId, status: caseStatusFilter, page: 0, size: 50 }),
        remediationGovernanceApi.listExceptions({ tenantId, page: 0, size: 50 }),
        remediationGovernanceApi.listRiskAcceptances(tenantId),
      ]);
      setDashboard(dash);
      setCases(casePage.content);
      setExceptions(excPage.content);
      setAcceptances(accPage.content);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load remediation governance workspace');
    } finally {
      setLoading(false);
    }
  }, [tenantId, caseStatusFilter]);

  useEffect(() => { void reload(); }, [reload]);

  const runAction = useCallback(async (fn: () => Promise<void>) => {
    setBusy(true);
    setError(null);
    try {
      await fn();
      await reload();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Governance action failed');
    } finally {
      setBusy(false);
    }
  }, [reload]);

  const openHistory = useCallback(async (c: RemediationCaseItem) => {
    setSelectedCase(c);
    try {
      setHistory(await remediationGovernanceApi.getCaseHistory(c.id));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load case history');
    }
  }, []);

  return {
    tenantId, setTenantId, caseStatusFilter, setCaseStatusFilter,
    dashboard, cases, exceptions, acceptances, selectedCase, setSelectedCase, history,
    loading, busy, error, reload, openHistory,
    createCase: (p: CreateRemediationCasePayload) => runAction(async () => { await remediationGovernanceApi.createCase(p); }),
    actOnCase: (id: number, action: 'submit-plan' | 'approve-plan' | 'execute' | 'verify' | 'reopen', v: number) =>
      runAction(async () => { await remediationGovernanceApi.actOnCase(id, action, `Module 50 ${action}`, v); }),
    requestException: (p: RequestExceptionPayload) => runAction(async () => { await remediationGovernanceApi.requestException(p); }),
    decideException: (id: number, ok: boolean, v: number) =>
      runAction(async () => { await remediationGovernanceApi.decideException(id, ok, 'Independent decision', v); }),
    revokeException: (id: number, v: number) =>
      runAction(async () => { await remediationGovernanceApi.revokeException(id, 'Revoked via console', v); }),
    decideRiskAcceptance: (id: number, ok: boolean, v: number) =>
      runAction(async () => { await remediationGovernanceApi.decideRiskAcceptance(id, ok, 'Independent risk decision', v); }),
  };
}
