import { useCallback, useEffect, useState } from 'react';
import { iamMatrixApi } from '../api/iam-matrix.api';
import type { RoleHierarchyComparison, RoleHierarchyGraphData } from '../types/iam-matrix.types';

export function useRoleHierarchyExplorer(tenantId?: number) {
  const [graph, setGraph] = useState<RoleHierarchyGraphData | null>(null);
  const [comparison, setComparison] = useState<RoleHierarchyComparison | null>(null);
  const [rootRole, setRootRole] = useState('');
  const [maxDepth, setMaxDepth] = useState(4);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await iamMatrixApi.getHierarchyGraph({
        tenantId,
        rootRole: rootRole || undefined,
        maxDepth,
      });
      setGraph(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load role hierarchy graph.');
    } finally {
      setLoading(false);
    }
  }, [tenantId, rootRole, maxDepth]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const compare = useCallback(
    async (leftRole: string, rightRole: string) => {
      setError(null);
      try {
        const res = await iamMatrixApi.compareHierarchies(leftRole, rightRole, tenantId);
        setComparison(res);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Unable to compare role hierarchies.');
      }
    },
    [tenantId],
  );

  const submitHierarchyChange = useCallback(
    async (payload: {
      inheritingRole: string;
      inheritedRole: string;
      relationshipType: string;
      justification: string;
    }) => {
      setSubmitting(true);
      setError(null);
      setMessage(null);
      try {
        const res = await iamMatrixApi.submitHierarchyRequest({
          ...payload,
          tenantId: tenantId ?? null,
          scope: 'GLOBAL',
          correlationId: `m52-hier-${Date.now()}`,
        });
        setMessage(`Submitted hierarchy governance request ${res.requestCode}`);
        await refresh();
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Hierarchy change request failed.');
      } finally {
        setSubmitting(false);
      }
    },
    [tenantId, refresh],
  );

  return {
    graph,
    comparison,
    rootRole,
    setRootRole,
    maxDepth,
    setMaxDepth,
    loading,
    submitting,
    error,
    message,
    refresh,
    compare,
    submitHierarchyChange,
  };
}
