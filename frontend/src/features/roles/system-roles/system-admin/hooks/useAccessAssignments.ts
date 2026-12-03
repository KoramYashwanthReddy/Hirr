import { useCallback, useEffect, useState } from 'react';
import { iamExplorerApi } from '../api/iam-explorer.api';
import type { PagedResult } from '../types/iam-admin.types';
import type {
  AssignmentImpactPreview,
  AssignmentRequestItem,
  AssignmentRequestKind,
} from '../types/iam-explorer.types';

export function useAccessAssignments(tenantId?: number) {
  const [requests, setRequests] = useState<PagedResult<AssignmentRequestItem> | null>(null);
  const [impact, setImpact] = useState<AssignmentImpactPreview | null>(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await iamExplorerApi.listAssignmentRequests({ tenantId, page: 0, size: 20 });
      setRequests(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load assignment requests.');
    } finally {
      setLoading(false);
    }
  }, [tenantId]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const preview = useCallback(
    async (payload: {
      targetPrincipalId: number;
      scopeType: string;
      requestKind: AssignmentRequestKind;
      targetRoleOrPermission: string;
      justification: string;
    }) => {
      setError(null);
      try {
        const res = await iamExplorerApi.previewAssignmentImpact({
          ...payload,
          tenantId: tenantId ?? null,
          correlationId: `m53-prev-${Date.now()}`,
        });
        setImpact(res);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Unable to preview assignment impact.');
      }
    },
    [tenantId],
  );

  const runAction = useCallback(
    async (fn: () => Promise<unknown>, successText: string) => {
      setSubmitting(true);
      setError(null);
      setMessage(null);
      try {
        await fn();
        setMessage(successText);
        await refresh();
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Assignment governance operation failed.');
      } finally {
        setSubmitting(false);
      }
    },
    [refresh],
  );

  return {
    requests,
    impact,
    loading,
    submitting,
    error,
    message,
    refresh,
    preview,
    runAction,
  };
}
