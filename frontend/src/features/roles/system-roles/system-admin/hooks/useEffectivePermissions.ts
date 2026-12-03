import { useCallback, useState } from 'react';
import { iamExplorerApi } from '../api/iam-explorer.api';
import type { AccessSimulationResult, EffectiveAccessAnalysis } from '../types/iam-explorer.types';

export function useEffectivePermissions(tenantId?: number) {
  const [analysis, setAnalysis] = useState<EffectiveAccessAnalysis | null>(null);
  const [simulation, setSimulation] = useState<AccessSimulationResult | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const analyze = useCallback(
    async (principalId: number) => {
      setLoading(true);
      setError(null);
      setSimulation(null);
      try {
        const res = await iamExplorerApi.analyzeEffectiveAccess(principalId, tenantId);
        setAnalysis(res);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Unable to analyze effective permissions.');
      } finally {
        setLoading(false);
      }
    },
    [tenantId],
  );

  const simulate = useCallback(
    async (principalId: number, proposedPermissions: string[]) => {
      setError(null);
      try {
        const res = await iamExplorerApi.simulateAccess({
          principalId,
          tenantId: tenantId ?? null,
          proposedRoles: [],
          proposedPermissions,
        });
        setSimulation(res);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Simulation failed.');
      }
    },
    [tenantId],
  );

  return {
    analysis,
    simulation,
    loading,
    error,
    analyze,
    simulate,
  };
}
