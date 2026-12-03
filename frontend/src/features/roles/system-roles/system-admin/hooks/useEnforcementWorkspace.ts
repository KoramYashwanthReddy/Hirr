import { useCallback, useEffect, useRef, useState } from 'react';
import { EnforcementApiError, enforcementApi } from '../api/enforcement.api';
import type {
  DecisionComparison,
  DomainAdapter,
  EnforcementDiscrepancy,
  EnforcementMode,
  EnforcementModeConfig,
  EnforcementOverview,
  EnforcementPoint,
  ParityCoverageReport,
  Phase08ReadinessReport,
  PolicyConsumer,
} from '../types/enforcement.types';
import { useEnforcementActions } from './useEnforcementActions';

export interface EnforcementWorkspaceState {
  overview: EnforcementOverview | null;
  adapters: DomainAdapter[];
  points: EnforcementPoint[];
  consumers: PolicyConsumer[];
  modeConfigs: EnforcementModeConfig[];
  supportedModes: EnforcementMode[];
  parityCoverage: ParityCoverageReport | null;
  comparisons: DecisionComparison[];
  discrepancies: EnforcementDiscrepancy[];
  phase08: Phase08ReadinessReport | null;
}

const EMPTY_STATE: EnforcementWorkspaceState = {
  overview: null, adapters: [], points: [], consumers: [], modeConfigs: [],
  supportedModes: [], parityCoverage: null, comparisons: [], discrepancies: [], phase08: null,
};

export function useEnforcementWorkspace(domainFilter: string, tenantId: string | null) {
  const [state, setState] = useState<EnforcementWorkspaceState>(EMPTY_STATE);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [permissionDenied, setPermissionDenied] = useState(false);
  const requestSeq = useRef(0);

  const loadAll = useCallback(async () => {
    const seq = ++requestSeq.current;
    const controller = new AbortController();
    setLoading(true);
    setError(null);
    setPermissionDenied(false);
    try {
      const d = domainFilter || undefined;
      const results = await Promise.allSettled([
        enforcementApi.getOverview(controller.signal),
        enforcementApi.getAdapters(controller.signal),
        enforcementApi.getPoints(d, controller.signal),
        enforcementApi.getConsumers(controller.signal),
        enforcementApi.getModes(d, tenantId, controller.signal),
        enforcementApi.getParityOverview(d, tenantId, controller.signal),
        enforcementApi.getDiscrepancies(d, tenantId, controller.signal),
        enforcementApi.getPhase08Readiness(controller.signal),
      ]);
      if (seq !== requestSeq.current) return undefined;
      const forbidden = results.some(
        (r) => r.status === 'rejected' && r.reason instanceof EnforcementApiError && r.reason.status === 403,
      );
      if (forbidden && results.every((r) => r.status === 'rejected')) {
        setPermissionDenied(true);
        setState(EMPTY_STATE);
        return undefined;
      }
      const [overview, adapters, points, consumers, modes, parity, discrepancies, phase08] = results;
      setState({
        overview: overview.status === 'fulfilled' ? overview.value : null,
        adapters: adapters.status === 'fulfilled' ? adapters.value : [],
        points: points.status === 'fulfilled' ? points.value : [],
        consumers: consumers.status === 'fulfilled' ? consumers.value : [],
        modeConfigs: modes.status === 'fulfilled' ? modes.value.configurations : [],
        supportedModes: modes.status === 'fulfilled' ? modes.value.supportedModes : [],
        parityCoverage: parity.status === 'fulfilled' ? parity.value.coverage : null,
        comparisons: parity.status === 'fulfilled' ? parity.value.recentComparisons : [],
        discrepancies: discrepancies.status === 'fulfilled' ? discrepancies.value : [],
        phase08: phase08.status === 'fulfilled' ? phase08.value : null,
      });
      const failedCount = results.filter((r) => r.status === 'rejected').length;
      if (failedCount > 0) setError(`Partial telemetry degradation: ${failedCount} diagnostic feed(s) failed.`);
    } catch (err) {
      if (seq === requestSeq.current) setError(err instanceof Error ? err.message : 'Failed to load enforcement telemetry');
    } finally {
      if (seq === requestSeq.current) setLoading(false);
    }
    return () => controller.abort();
  }, [domainFilter, tenantId]);

  const actions = useEnforcementActions(domainFilter, loadAll, setError);

  useEffect(() => {
    actions.clearPreview();
    void loadAll();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loadAll]);

  return {
    ...state,
    ...actions,
    loading,
    error,
    permissionDenied,
    refresh: loadAll,
  };
}
