import { useCallback, useEffect, useState } from 'react';
import { iamExplorerApi } from '../api/iam-explorer.api';
import type { PagedResult } from '../types/iam-admin.types';
import type {
  IdentityAccessDetail,
  IdentityClassification,
  IdentityComparison,
  IdentitySummary,
} from '../types/iam-explorer.types';

export function useIdentityExplorer(tenantId?: number) {
  const [identities, setIdentities] = useState<PagedResult<IdentitySummary> | null>(null);
  const [selectedDetail, setSelectedDetail] = useState<IdentityAccessDetail | null>(null);
  const [comparison, setComparison] = useState<IdentityComparison | null>(null);

  const [search, setSearch] = useState('');
  const [classification, setClassification] = useState<IdentityClassification | ''>('');
  const [activeOnly, setActiveOnly] = useState(false);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await iamExplorerApi.listIdentities({
        tenantId,
        search: search || undefined,
        classification: classification || undefined,
        activeOnly: activeOnly || undefined,
        page,
        size: 15,
      });
      setIdentities(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load identity directory.');
    } finally {
      setLoading(false);
    }
  }, [tenantId, search, classification, activeOnly, page]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const selectIdentity = useCallback(
    async (principalId: number) => {
      setError(null);
      try {
        const detail = await iamExplorerApi.getIdentityDetail(principalId, tenantId);
        setSelectedDetail(detail);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Unable to load identity details.');
      }
    },
    [tenantId],
  );

  const compare = useCallback(
    async (leftId: number, rightId: number) => {
      setError(null);
      try {
        const res = await iamExplorerApi.compareIdentities(leftId, rightId, tenantId);
        setComparison(res);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Unable to compare identities.');
      }
    },
    [tenantId],
  );

  return {
    identities,
    selectedDetail,
    setSelectedDetail,
    comparison,
    search,
    setSearch,
    classification,
    setClassification,
    activeOnly,
    setActiveOnly,
    page,
    setPage,
    loading,
    error,
    refresh,
    selectIdentity,
    compare,
  };
}
