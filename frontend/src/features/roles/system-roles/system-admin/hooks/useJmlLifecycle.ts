import { useCallback, useEffect, useState } from 'react';
import { IamGovernanceApiError } from '../api/permissions-governance.api';
import { jmlLifecycleApi, type CreateJmlCasePayload } from '../api/jml-lifecycle.api';
import type { JmlCase, JmlCaseStatus, JmlCaseType, JmlDashboard, JmlHistoryEntry } from '../types/jml-lifecycle.types';

export function useJmlLifecycle() {
  const [dashboard, setDashboard] = useState<JmlDashboard | null>(null);
  const [cases, setCases] = useState<JmlCase[]>([]);
  const [history, setHistory] = useState<JmlHistoryEntry[] | null>(null);
  const [historyCaseId, setHistoryCaseId] = useState<number | null>(null);
  const [tenantFilter, setTenantFilter] = useState<number | null>(null);
  const [typeFilter, setTypeFilter] = useState<JmlCaseType | ''>('');
  const [statusFilter, setStatusFilter] = useState<JmlCaseStatus | ''>('');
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
      const [dash, list] = await Promise.all([
        jmlLifecycleApi.dashboard(tenantFilter),
        jmlLifecycleApi.listCases(tenantFilter, typeFilter, statusFilter),
      ]);
      setDashboard(dash);
      setCases(list.content);
    } catch (err) {
      if (err instanceof IamGovernanceApiError && err.status === 403) setPermissionDenied(true);
      setError(err instanceof Error ? err.message : 'Failed to load JML lifecycle data');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, tenantFilter, typeFilter]);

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

  const createCase = useCallback((p: CreateJmlCasePayload) =>
    runMutation(`Created ${p.caseType} lifecycle case`, () => jmlLifecycleApi.createCase(p)), [runMutation]);
  const approveCase = useCallback((id: number, ref: string, ver: number) =>
    runMutation(`Approved JML case #${id}`, () => jmlLifecycleApi.approveCase(id, ref, ver, tenantFilter)), [runMutation, tenantFilter]);
  const rejectCase = useCallback((id: number, reason: string, ver: number) =>
    runMutation(`Rejected JML case #${id}`, () => jmlLifecycleApi.rejectCase(id, reason, ver, tenantFilter)), [runMutation, tenantFilter]);
  const executeCase = useCallback((id: number) =>
    runMutation(`Executed JML case #${id}`, () => jmlLifecycleApi.executeCase(id, tenantFilter)), [runMutation, tenantFilter]);
  const verifyCase = useCallback((id: number, notes: string, ver: number) =>
    runMutation(`Verified JML case #${id}`, () => jmlLifecycleApi.verifyCase(id, notes, ver, tenantFilter)), [runMutation, tenantFilter]);

  const inspectHistory = useCallback(async (id: number) => {
    setBusy(true);
    try {
      setHistory(await jmlLifecycleApi.caseHistory(id, tenantFilter));
      setHistoryCaseId(id);
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed to load JML history'); }
    finally { setBusy(false); }
  }, [tenantFilter]);

  return {
    dashboard, cases, history, historyCaseId,
    tenantFilter, setTenantFilter, typeFilter, setTypeFilter, statusFilter, setStatusFilter,
    loading, busy, error, feedback, permissionDenied, loadAll,
    createCase, approveCase, rejectCase, executeCase, verifyCase,
    inspectHistory, clearHistory: () => { setHistory(null); setHistoryCaseId(null); },
  };
}
