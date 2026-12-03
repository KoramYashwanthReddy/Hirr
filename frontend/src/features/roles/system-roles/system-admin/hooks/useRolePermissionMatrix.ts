import { useCallback, useEffect, useState } from 'react';
import { iamMatrixApi } from '../api/iam-matrix.api';
import type { PagedResult } from '../types/iam-admin.types';
import type {
  MappingImpactPreview,
  MappingProposalItem,
  MatrixChangeRequestItem,
  RolePermissionMatrixData,
  RoleToRoleComparison,
} from '../types/iam-matrix.types';

export function useRolePermissionMatrix(tenantId?: number) {
  const [matrix, setMatrix] = useState<RolePermissionMatrixData | null>(null);
  const [requests, setRequests] = useState<PagedResult<MatrixChangeRequestItem> | null>(null);
  const [roleComparison, setRoleComparison] = useState<RoleToRoleComparison | null>(null);
  const [impactPreview, setImpactPreview] = useState<MappingImpactPreview | null>(null);
  const [proposals, setProposals] = useState<MappingProposalItem[]>([]);

  const [domain, setDomain] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);

  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [mat, reqs] = await Promise.all([
        iamMatrixApi.getMatrix({
          tenantId,
          domain: domain || undefined,
          search: search || undefined,
          page,
          size: 20,
        }),
        iamMatrixApi.listRequests({ tenantId, page: 0, size: 15 }),
      ]);
      setMatrix(mat);
      setRequests(reqs);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load role-permission matrix.');
    } finally {
      setLoading(false);
    }
  }, [tenantId, domain, search, page]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const toggleProposal = useCallback((item: MappingProposalItem) => {
    setProposals((prev) => {
      const idx = prev.findIndex(
        (p) => p.canonicalRoleId === item.canonicalRoleId && p.permissionKey === item.permissionKey,
      );
      if (idx >= 0) {
        return prev.filter((_, i) => i !== idx);
      }
      return [...prev, item];
    });
  }, []);

  const previewProposals = useCallback(
    async (justification: string) => {
      if (proposals.length === 0) return;
      setError(null);
      try {
        const res = await iamMatrixApi.previewImpact({
          tenantId: tenantId ?? null,
          items: proposals,
          justification: justification || 'Preview impact',
          correlationId: `m52-prev-${Date.now()}`,
        });
        setImpactPreview(res);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Unable to preview mapping impact.');
      }
    },
    [proposals, tenantId],
  );

  const submitProposals = useCallback(
    async (justification: string) => {
      if (proposals.length === 0) return;
      setSubmitting(true);
      setError(null);
      setMessage(null);
      try {
        const res = await iamMatrixApi.submitBulkRequest({
          tenantId: tenantId ?? null,
          items: proposals,
          justification,
          correlationId: `m52-bulk-${Date.now()}`,
        });
        setMessage(`Submitted governed bulk mapping request ${res.requestCode}`);
        setProposals([]);
        setImpactPreview(null);
        await refresh();
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Bulk mapping request failed.');
      } finally {
        setSubmitting(false);
      }
    },
    [proposals, tenantId, refresh],
  );

  const compareRoles = useCallback(
    async (leftRole: string, rightRole: string) => {
      setError(null);
      try {
        const res = await iamMatrixApi.compareRoles(leftRole, rightRole, tenantId);
        setRoleComparison(res);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Unable to compare roles.');
      }
    },
    [tenantId],
  );

  const actOnRequest = useCallback(
    async (fn: () => Promise<unknown>, successText: string) => {
      setSubmitting(true);
      setError(null);
      setMessage(null);
      try {
        await fn();
        setMessage(successText);
        await refresh();
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Matrix governance action failed.');
      } finally {
        setSubmitting(false);
      }
    },
    [refresh],
  );

  return {
    matrix,
    requests,
    roleComparison,
    impactPreview,
    proposals,
    domain,
    setDomain,
    search,
    setSearch,
    page,
    setPage,
    loading,
    submitting,
    error,
    message,
    refresh,
    toggleProposal,
    previewProposals,
    submitProposals,
    compareRoles,
    actOnRequest,
  };
}
