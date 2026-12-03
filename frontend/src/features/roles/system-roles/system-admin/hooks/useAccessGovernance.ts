import { useCallback, useState } from 'react';
import {
  accessGovernanceApi, type CreatePermissionGrantPayload,
  type CreateRoleAssignmentPayload, type EffectiveEvalPayload,
} from '../api/access-governance.api';
import { IamGovernanceApiError } from '../api/permissions-governance.api';
import { useRoleHierarchyActions } from './useRoleHierarchyActions';
import type { EffectiveDecision, EffectiveResolution, PrincipalAccessResponse } from '../types/access-governance.types';

export function useAccessGovernance() {
  const [principalAccess, setPrincipalAccess] = useState<PrincipalAccessResponse | null>(null);
  const [effectiveResolution, setEffectiveResolution] = useState<EffectiveResolution | null>(null);
  const [effectiveDecision, setEffectiveDecision] = useState<EffectiveDecision | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [permissionDenied, setPermissionDenied] = useState(false);

  const runAction = useCallback(async <T>(label: string, fn: () => Promise<T>): Promise<T | null> => {
    setBusy(true);
    setError(null);
    setFeedback(null);
    setPermissionDenied(false);
    try {
      const result = await fn();
      setFeedback(label);
      return result;
    } catch (err) {
      if (err instanceof IamGovernanceApiError && err.status === 403) setPermissionDenied(true);
      setError(err instanceof Error ? err.message : 'Operation failed');
      return null;
    } finally {
      setBusy(false);
    }
  }, []);

  const hierarchy = useRoleHierarchyActions(runAction);

  const inspectPrincipal = useCallback(async (principalId: number, tenantId?: number | null) => {
    const res = await runAction(`Loaded access assignments for principal #${principalId}`, () =>
      accessGovernanceApi.inspectPrincipal(principalId, tenantId));
    if (res) setPrincipalAccess(res);
  }, [runAction]);

  const assignRole = useCallback(async (payload: CreateRoleAssignmentPayload) => {
    const res = await runAction('Created role assignment', () => accessGovernanceApi.createRoleAssignment(payload));
    if (res) await inspectPrincipal(payload.principalId, payload.tenantId ?? null);
  }, [inspectPrincipal, runAction]);

  const grantPermission = useCallback(async (payload: CreatePermissionGrantPayload) => {
    const res = await runAction('Created direct permission grant', () => accessGovernanceApi.createPermissionGrant(payload));
    if (res) await inspectPrincipal(payload.principalId, payload.tenantId ?? null);
  }, [inspectPrincipal, runAction]);

  const mutateAssignment = useCallback(async (
    kind: 'suspendRole' | 'revokeRole' | 'suspendPermission' | 'revokePermission',
    id: number, expectedVersion: number, reason: string, principalId: number, tenantId?: number | null,
  ) => {
    const res = await runAction(`Executed ${kind} on #${id}`, () =>
      accessGovernanceApi[kind](id, reason, expectedVersion, tenantId) as Promise<unknown>);
    if (res) await inspectPrincipal(principalId, tenantId);
  }, [inspectPrincipal, runAction]);

  const evaluateEffective = useCallback(async (mode: 'resolve' | 'evaluate' | 'shadow', payload: EffectiveEvalPayload) => {
    if (mode === 'resolve') {
      const res = await runAction('Resolved effective permission contributions', () => accessGovernanceApi.resolveEffective(payload));
      if (res) setEffectiveResolution(res);
      return;
    }
    const fn = mode === 'shadow' ? accessGovernanceApi.shadowEvaluateEffective : accessGovernanceApi.evaluateEffective;
    const res = await runAction(`Evaluated effective permission (${mode})`, () => fn(payload));
    if (res) setEffectiveDecision(res);
  }, [runAction]);

  return {
    ...hierarchy, principalAccess, effectiveResolution, effectiveDecision,
    busy, error, feedback, permissionDenied,
    inspectPrincipal, assignRole, grantPermission, mutateAssignment, evaluateEffective,
  };
}
