import { useCallback, useEffect, useState } from 'react';
import { IamGovernanceApiError } from '../api/permissions-governance.api';
import { temporalAccessApi, type TemporalListQuery } from '../api/temporal-access.api';
import type {
  AccessTier,
  CreateTemporalAccessPayload,
  TemporalAccessDashboard,
  TemporalAccessHistoryEntry,
  TemporalAccessItem,
  TemporalDecisionResult,
  TemporalStatus,
} from '../types/temporal-access.types';

export function useTemporalAccess() {
  const [dashboard, setDashboard] = useState<TemporalAccessDashboard | null>(null);
  const [items, setItems] = useState<TemporalAccessItem[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [selectedHistory, setSelectedHistory] = useState<TemporalAccessHistoryEntry[] | null>(null);
  const [selectedHistoryId, setSelectedHistoryId] = useState<number | null>(null);
  const [decision, setDecision] = useState<TemporalDecisionResult | null>(null);
  const [tenantFilter, setTenantFilter] = useState<number | null>(null);
  const [statusFilter, setStatusFilter] = useState<TemporalStatus | ''>('');
  const [tierFilter, setTierFilter] = useState<AccessTier | ''>('');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [permissionDenied, setPermissionDenied] = useState(false);

  const loadAll = useCallback(async (query?: Partial<TemporalListQuery>) => {
    const tId = query?.tenantId !== undefined ? query.tenantId : tenantFilter;
    const st = query?.status !== undefined ? query.status : statusFilter;
    const tr = query?.tier !== undefined ? query.tier : tierFilter;
    setLoading(true);
    setError(null);
    setPermissionDenied(false);
    try {
      const [dash, page] = await Promise.all([
        temporalAccessApi.dashboard(tId),
        temporalAccessApi.list({ tenantId: tId, status: st, tier: tr, page: query?.page ?? 0, size: 25 }),
      ]);
      setDashboard(dash);
      setItems(page.content);
      setTotalElements(page.totalElements);
    } catch (err) {
      if (err instanceof IamGovernanceApiError && err.status === 403) setPermissionDenied(true);
      setError(err instanceof Error ? err.message : 'Failed to load temporal access data');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, tenantFilter, tierFilter]);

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

  const createRequest = useCallback((payload: CreateTemporalAccessPayload) =>
    runMutation('Created temporary access request', () => temporalAccessApi.create(payload)), [runMutation]);

  const approveRequest = useCallback((id: number, ref: string, ver: number, reason?: string) =>
    runMutation(`Processed approval for #${id}`, () => temporalAccessApi.approve(id, ref, ver, reason, tenantFilter)), [runMutation, tenantFilter]);

  const rejectRequest = useCallback((id: number, reason: string, ver: number) =>
    runMutation(`Rejected request #${id}`, () => temporalAccessApi.reject(id, reason, ver, tenantFilter)), [runMutation, tenantFilter]);

  const renewRequest = useCallback((id: number, effectiveFrom: string, expiresAt: string, reason: string) =>
    runMutation(`Submitted renewal/extension for #${id}`, () => temporalAccessApi.renew(id, effectiveFrom, expiresAt, reason, tenantFilter)), [runMutation, tenantFilter]);

  const revokeRequest = useCallback((id: number, reason: string, ver: number) =>
    runMutation(`Revoked temporal access #${id}`, () => temporalAccessApi.revoke(id, reason, ver, tenantFilter)), [runMutation, tenantFilter]);

  const cancelRequest = useCallback((id: number, reason: string, ver: number) =>
    runMutation(`Cancelled temporal access #${id}`, () => temporalAccessApi.cancel(id, reason, ver, tenantFilter)), [runMutation, tenantFilter]);

  const inspectHistory = useCallback(async (id: number) => {
    setBusy(true);
    try {
      const entries = await temporalAccessApi.history(id, tenantFilter);
      setSelectedHistoryId(id);
      setSelectedHistory(entries);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load lifecycle history');
    } finally {
      setBusy(false);
    }
  }, [tenantFilter]);

  const evaluateDecision = useCallback(async (id: number) => {
    setBusy(true);
    try {
      const result = await temporalAccessApi.evaluate(id, tenantFilter);
      setDecision(result);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to evaluate temporal access');
    } finally {
      setBusy(false);
    }
  }, [tenantFilter]);

  return {
    dashboard, items, totalElements, selectedHistory, selectedHistoryId, decision,
    tenantFilter, setTenantFilter, statusFilter, setStatusFilter, tierFilter, setTierFilter,
    loading, busy, error, feedback, permissionDenied,
    loadAll, createRequest, approveRequest, rejectRequest, renewRequest, revokeRequest, cancelRequest,
    inspectHistory, evaluateDecision, clearHistory: () => { setSelectedHistory(null); setSelectedHistoryId(null); },
  };
}
