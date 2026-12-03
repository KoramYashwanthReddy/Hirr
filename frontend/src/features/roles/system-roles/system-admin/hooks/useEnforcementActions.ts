import { useCallback, useState } from 'react';
import { enforcementApi } from '../api/enforcement.api';
import type { DiscrepancyLifecycleState, ModeTransitionPreview } from '../types/enforcement.types';

export function useEnforcementActions(
  domainFilter: string,
  refresh: () => Promise<(() => void) | undefined>,
  onError: (msg: string | null) => void,
) {
  const [busyAction, setBusyAction] = useState<string | null>(null);
  const [actionNotice, setActionNotice] = useState<string | null>(null);
  const [preview, setPreview] = useState<ModeTransitionPreview | null>(null);

  const runAction = useCallback(async (label: string, fn: () => Promise<void>) => {
    setBusyAction(label);
    setActionNotice(null);
    onError(null);
    try {
      await fn();
      await refresh();
    } catch (err) {
      onError(err instanceof Error ? err.message : 'Governance operation rejected');
    } finally {
      setBusyAction(null);
    }
  }, [onError, refresh]);

  return {
    busyAction,
    actionNotice,
    preview,
    clearPreview: () => setPreview(null),
    validateAdapter: (id: string) => runAction(`validate:${id}`, async () => {
      await enforcementApi.validateAdapter(id);
      setActionNotice(`Validated compatibility for ${id}`);
    }),
    suspendAdapter: (id: string, reason: string) => runAction(`suspend:${id}`, async () => {
      await enforcementApi.suspendAdapter(id, reason);
      setActionNotice(`Suspended adapter ${id}`);
    }),
    reconcileConsumer: (id: string) => runAction(`reconcile:${id}`, async () => {
      await enforcementApi.reconcileConsumer(id);
      setActionNotice(`Reconciled policy consumer ${id}`);
    }),
    previewModeTransition: (payload: Record<string, unknown>) => runAction('preview-mode', async () => {
      setPreview(await enforcementApi.previewModeTransition(payload));
    }),
    executeModeTransition: (payload: Record<string, unknown>) => runAction('transition-mode', async () => {
      await enforcementApi.transitionMode(payload);
      setPreview(null);
      setActionNotice('Enforcement mode transitioned safely');
    }),
    emergencyRestrict: (payload: Record<string, unknown>) => runAction('emergency-restrict', async () => {
      await enforcementApi.emergencyRestrict(payload);
      setActionNotice('Emergency RESTRICTED mode activated');
    }),
    reproduceComparison: (id: string) => runAction(`repro:${id}`, async () => {
      await enforcementApi.reproduceComparison(id);
      setActionNotice(`Comparison ${id} reproduced via non-authoritative simulation`);
    }),
    updateDiscrepancy: (id: string, nextState: DiscrepancyLifecycleState, evidence: string) =>
      runAction(`disc:${id}`, async () => {
        await enforcementApi.updateDiscrepancyStatus(id, nextState, evidence);
        setActionNotice(`Discrepancy ${id} transitioned to ${nextState}`);
      }),
    runVerification: (scope: string) => runAction(`verify:${scope}`, async () => {
      await enforcementApi.triggerVerificationRun(scope, domainFilter || undefined);
      setActionNotice(`Recorded ${scope} verification run`);
    }),
  };
}
