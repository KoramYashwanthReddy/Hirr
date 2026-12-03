import { useCallback, useEffect, useState } from 'react';
import { IamGovernanceApiError } from '../api/permissions-governance.api';
import {
  sodGovernanceApi,
  type CreateDualControlPayload,
  type CreateSodRulePayload,
} from '../api/sod-governance.api';
import type {
  ConflictStatus,
  DualControlRequest,
  DualControlStatus,
  Phase09Readiness,
  SensitiveAction,
  SodConflict,
  SodDashboard,
  SodHistoryEntry,
  SodRule,
} from '../types/sod-governance.types';

export function useSodGovernance() {
  const [dashboard, setDashboard] = useState<SodDashboard | null>(null);
  const [phase09, setPhase09] = useState<Phase09Readiness | null>(null);
  const [actions, setActions] = useState<SensitiveAction[]>([]);
  const [rules, setRules] = useState<SodRule[]>([]);
  const [requests, setRequests] = useState<DualControlRequest[]>([]);
  const [conflicts, setConflicts] = useState<SodConflict[]>([]);
  const [history, setHistory] = useState<SodHistoryEntry[] | null>(null);
  const [historyReqId, setHistoryReqId] = useState<number | null>(null);
  const [tenantFilter, setTenantFilter] = useState<number | null>(null);
  const [statusFilter, setStatusFilter] = useState<DualControlStatus | ''>('');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [permissionDenied, setPermissionDenied] = useState(false);

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    setPermissionDenied(false);
    try {
      const [dash, acts, rls, reqs, confs, p09] = await Promise.all([
        sodGovernanceApi.dashboard(tenantFilter),
        sodGovernanceApi.listActions(),
        sodGovernanceApi.listRules(tenantFilter),
        sodGovernanceApi.listRequests(tenantFilter, statusFilter),
        sodGovernanceApi.listConflicts(tenantFilter),
        sodGovernanceApi.phase09Readiness().catch(() => null),
      ]);
      setDashboard(dash);
      setActions(acts);
      setRules(rls.content);
      setRequests(reqs.content);
      setConflicts(confs.content);
      setPhase09(p09);
    } catch (err) {
      if (err instanceof IamGovernanceApiError && err.status === 403) setPermissionDenied(true);
      setError(err instanceof Error ? err.message : 'Failed to load SoD governance data');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, tenantFilter]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const runMutation = useCallback(async <T>(label: string, fn: () => Promise<T>): Promise<T | null> => {
    setBusy(true);
    setError(null);
    setFeedback(null);
    setPermissionDenied(false);
    try {
      const res = await fn();
      setFeedback(label);
      await loadAll();
      return res;
    } catch (err) {
      if (err instanceof IamGovernanceApiError && err.status === 403) setPermissionDenied(true);
      setError(err instanceof Error ? err.message : 'Operation failed');
      return null;
    } finally {
      setBusy(false);
    }
  }, [loadAll]);

  const createRule = useCallback((p: CreateSodRulePayload) =>
    runMutation('Created Separation of Duties rule', () => sodGovernanceApi.createRule(p)), [runMutation]);

  const createRequest = useCallback((p: CreateDualControlPayload) =>
    runMutation('Created dual-control action request', () => sodGovernanceApi.createRequest(p)), [runMutation]);

  const approveRequest = useCallback((id: number, decision: 'APPROVE' | 'REJECT', reason: string, digest: string, ver: number) =>
    runMutation(`Recorded ${decision} for request #${id}`, () =>
      sodGovernanceApi.approveRequest(id, decision, reason, digest, ver, tenantFilter)), [runMutation, tenantFilter]);

  const executeRequest = useCallback((id: number, digest: string, ver: number) =>
    runMutation(`Processed execution for request #${id}`, () =>
      sodGovernanceApi.executeRequest(id, digest, ver, tenantFilter)), [runMutation, tenantFilter]);

  const remediateConflict = useCallback((id: number, status: ConflictStatus, notes: string, ver: number) =>
    runMutation(`Updated conflict #${id} to ${status}`, () =>
      sodGovernanceApi.remediateConflict(id, status, notes, ver, tenantFilter)), [runMutation, tenantFilter]);

  const inspectHistory = useCallback(async (id: number) => {
    setBusy(true);
    try {
      setHistory(await sodGovernanceApi.requestHistory(id, tenantFilter));
      setHistoryReqId(id);
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed to load history'); }
    finally { setBusy(false); }
  }, [tenantFilter]);

  return {
    dashboard, phase09, actions, rules, requests, conflicts, history, historyReqId,
    tenantFilter, setTenantFilter, statusFilter, setStatusFilter,
    loading, busy, error, feedback, permissionDenied, loadAll,
    createRule, createRequest, approveRequest, executeRequest, remediateConflict,
    inspectHistory, clearHistory: () => { setHistory(null); setHistoryReqId(null); },
  };
}
