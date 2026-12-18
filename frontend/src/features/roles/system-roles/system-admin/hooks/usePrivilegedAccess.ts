import { useCallback, useEffect, useState } from 'react';
import { IamGovernanceApiError } from '../api/permissions-governance.api';
import { privilegedAccessApi } from '../api/privileged-access.api';
import type {
  AccessMode,
  CreateEligibilityPayload,
  CreatePamSessionPayload,
  PamDashboard,
  PamDecision,
  PamEligibility,
  PamHistoryEntry,
  PamSession,
  PamSessionStatus,
  ReviewStatus,
} from '../types/privileged-access.types';

export function usePrivilegedAccess() {
  const [dashboard, setDashboard] = useState<PamDashboard | null>(null);
  const [eligibilities, setEligibilities] = useState<PamEligibility[]>([]);
  const [sessions, setSessions] = useState<PamSession[]>([]);
  const [history, setHistory] = useState<PamHistoryEntry[] | null>(null);
  const [historySessionId, setHistorySessionId] = useState<number | null>(null);
  const [decision, setDecision] = useState<PamDecision | null>(null);
  const [issuedStepUp, setIssuedStepUp] = useState<{ sessionId: number; token: string } | null>(null);
  const [tenantFilter, setTenantFilter] = useState<number | null>(null);
  const [statusFilter, setStatusFilter] = useState<PamSessionStatus | ''>('');
  const [modeFilter, setModeFilter] = useState<AccessMode | ''>('');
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
      const [dash, eligs, sess] = await Promise.all([
        privilegedAccessApi.dashboard(tenantFilter),
        privilegedAccessApi.listEligibilities(tenantFilter),
        privilegedAccessApi.listSessions(tenantFilter, statusFilter, modeFilter),
      ]);
      setDashboard(dash);
      setEligibilities(eligs.content);
      setSessions(sess.content);
    } catch (err) {
      if (err instanceof IamGovernanceApiError && err.status === 403) setPermissionDenied(true);
      setError(err instanceof Error ? err.message : 'Failed to load privileged access data');
    } finally {
      setLoading(false);
    }
  }, [modeFilter, statusFilter, tenantFilter]);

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

  const createEligibility = useCallback((p: CreateEligibilityPayload) =>
    runMutation('Granted privileged eligibility (no active permission)', () => privilegedAccessApi.createEligibility(p)), [runMutation]);

  const revokeEligibility = useCallback((id: number, reason: string, ver: number) =>
    runMutation(`Revoked eligibility #${id}`, () => privilegedAccessApi.revokeEligibility(id, reason, ver, tenantFilter)), [runMutation, tenantFilter]);

  const requestElevation = useCallback((p: CreatePamSessionPayload) =>
    runMutation('Submitted privileged elevation request', () => privilegedAccessApi.requestElevation(p, tenantFilter)), [runMutation, tenantFilter]);

  const decideApproval = useCallback((id: number, d: 'APPROVE' | 'REJECT', reason: string, ver: number) =>
    runMutation(`Recorded ${d} decision for session #${id}`, () => privilegedAccessApi.approveSession(id, d, reason, ver, tenantFilter)), [runMutation, tenantFilter]);

  const verifyStepUpForSession = useCallback(async (session: PamSession, credential: string) => {
    const scope = `PAM_SESSION:${session.id}:${session.intentDigest}`;
    const res = await runMutation(`Verified bound step-up token for session #${session.id}`, () =>
      privilegedAccessApi.verifyStepUp(scope, credential, tenantFilter));
    if (res) setIssuedStepUp({ sessionId: session.id, token: res.authToken });
  }, [runMutation, tenantFilter]);

  const activateSession = useCallback((id: number, token: string, ver: number) =>
    runMutation(`Processed activation for session #${id}`, () => privilegedAccessApi.activateSession(id, token, ver, tenantFilter)), [runMutation, tenantFilter]);

  const revokeSession = useCallback((id: number, reason: string, ver: number) =>
    runMutation(`Revoked privileged session #${id}`, () => privilegedAccessApi.revokeSession(id, reason, ver, tenantFilter)), [runMutation, tenantFilter]);

  const reviewEmergency = useCallback((id: number, rs: ReviewStatus, findings: string, ver: number) =>
    runMutation(`Recorded emergency review for session #${id}`, () => privilegedAccessApi.reviewEmergency(id, rs, findings, ver, tenantFilter)), [runMutation, tenantFilter]);

  const evaluateSession = useCallback(async (id: number) => {
    setBusy(true);
    try { setDecision(await privilegedAccessApi.evaluateSession(id, tenantFilter)); }
    catch (err) { setError(err instanceof Error ? err.message : 'Evaluation failed'); }
    finally { setBusy(false); }
  }, [tenantFilter]);

  const inspectHistory = useCallback(async (id: number) => {
    setBusy(true);
    try {
      setHistory(await privilegedAccessApi.sessionHistory(id, tenantFilter));
      setHistorySessionId(id);
    } catch (err) { setError(err instanceof Error ? err.message : 'History load failed'); }
    finally { setBusy(false); }
  }, [tenantFilter]);

  return {
    dashboard, eligibilities, sessions, history, historySessionId, decision, issuedStepUp,
    tenantFilter, setTenantFilter, statusFilter, setStatusFilter, modeFilter, setModeFilter,
    loading, busy, error, feedback, permissionDenied, loadAll,
    createEligibility, revokeEligibility, requestElevation, decideApproval,
    verifyStepUpForSession, activateSession, revokeSession, reviewEmergency,
    evaluateSession, inspectHistory, clearHistory: () => { setHistory(null); setHistorySessionId(null); },
  };
}
