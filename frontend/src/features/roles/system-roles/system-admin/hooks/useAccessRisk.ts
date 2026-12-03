import { useCallback, useEffect, useState } from 'react';
import { accessRiskApi } from '../api/access-risk.api';
import type {
  CreateRiskPolicyPayload,
  FindingActionPayload,
  FindingStatus,
  RiskCategory,
  RiskDashboardData,
  RiskFindingItem,
  RiskHistoryItem,
  RiskPolicyItem,
  RiskScanItem,
  RunRiskScanPayload,
} from '../types/access-risk.types';

type RiskAction =
  | 'assign'
  | 'verify'
  | 'request-remediation'
  | 'approve-remediation'
  | 'execute-remediation'
  | 'false-positive'
  | 'reopen';

export function useAccessRisk(initialTenantId?: number) {
  const [tenantId, setTenantId] = useState<number | undefined>(initialTenantId);
  const [statusFilter, setStatusFilter] = useState<FindingStatus | undefined>(undefined);
  const [categoryFilter, setCategoryFilter] = useState<RiskCategory | undefined>(undefined);
  const [dashboard, setDashboard] = useState<RiskDashboardData | null>(null);
  const [policies, setPolicies] = useState<RiskPolicyItem[]>([]);
  const [scans, setScans] = useState<RiskScanItem[]>([]);
  const [findings, setFindings] = useState<RiskFindingItem[]>([]);
  const [selectedFinding, setSelectedFinding] = useState<RiskFindingItem | null>(null);
  const [history, setHistory] = useState<RiskHistoryItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const reload = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [dashData, policyList, scanPage, findingPage] = await Promise.all([
        accessRiskApi.getDashboard(tenantId),
        accessRiskApi.listPolicies(tenantId),
        accessRiskApi.listScans(tenantId, 0, 10),
        accessRiskApi.listFindings({ tenantId, status: statusFilter, category: categoryFilter, page: 0, size: 50 }),
      ]);
      setDashboard(dashData);
      setPolicies(policyList);
      setScans(scanPage.content);
      setFindings(findingPage.content);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load access risk governance data');
    } finally {
      setLoading(false);
    }
  }, [tenantId, statusFilter, categoryFilter]);

  useEffect(() => {
    void reload();
  }, [reload]);

  const openHistory = useCallback(async (finding: RiskFindingItem) => {
    setSelectedFinding(finding);
    setBusy(true);
    try {
      setHistory(await accessRiskApi.getFindingHistory(finding.id));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load finding history');
    } finally {
      setBusy(false);
    }
  }, []);

  const createPolicy = useCallback(
    async (payload: CreateRiskPolicyPayload) => {
      setBusy(true);
      setError(null);
      try {
        await accessRiskApi.createPolicy(payload);
        await reload();
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Failed to create risk policy');
      } finally {
        setBusy(false);
      }
    },
    [reload],
  );

  const runScan = useCallback(
    async (payload: RunRiskScanPayload) => {
      setBusy(true);
      setError(null);
      try {
        await accessRiskApi.runScan(payload);
        await reload();
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Failed to run access risk scan');
      } finally {
        setBusy(false);
      }
    },
    [reload],
  );

  const actOnFinding = useCallback(
    async (findingId: number, action: RiskAction, payload: FindingActionPayload) => {
      setBusy(true);
      setError(null);
      try {
        const updated = await accessRiskApi.actOnFinding(findingId, action, payload);
        if (selectedFinding?.id === findingId) {
          setSelectedFinding(updated);
          setHistory(await accessRiskApi.getFindingHistory(findingId));
        }
        await reload();
      } catch (err) {
        setError(err instanceof Error ? err.message : `Failed to execute ${action}`);
      } finally {
        setBusy(false);
      }
    },
    [reload, selectedFinding],
  );

  return {
    tenantId, setTenantId, statusFilter, setStatusFilter, categoryFilter, setCategoryFilter,
    dashboard, policies, scans, findings, selectedFinding, setSelectedFinding, history,
    loading, busy, error, reload, openHistory, createPolicy, runScan, actOnFinding,
  };
}
