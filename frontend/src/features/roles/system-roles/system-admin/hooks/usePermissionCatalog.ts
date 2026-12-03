import { useCallback, useEffect, useState } from 'react';
import { iamMatrixApi } from '../api/iam-matrix.api';
import type { PagedResult } from '../types/iam-admin.types';
import type {
  CatalogSummary,
  PermissionBundleSummary,
  PermissionCatalogDetail,
  PermissionCatalogItem,
} from '../types/iam-matrix.types';

export function usePermissionCatalog(tenantId?: number) {
  const [summary, setSummary] = useState<CatalogSummary | null>(null);
  const [permissions, setPermissions] = useState<PagedResult<PermissionCatalogItem> | null>(null);
  const [bundles, setBundles] = useState<PermissionBundleSummary[]>([]);
  const [selectedDetail, setSelectedDetail] = useState<PermissionCatalogDetail | null>(null);

  const [search, setSearch] = useState('');
  const [domain, setDomain] = useState('');
  const [sensitivity, setSensitivity] = useState('');
  const [lifecycleStatus, setLifecycleStatus] = useState('');
  const [protectedOnly, setProtectedOnly] = useState(false);
  const [nonDelegableOnly, setNonDelegableOnly] = useState(false);
  const [page, setPage] = useState(0);

  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [sum, list, bnd] = await Promise.all([
        iamMatrixApi.getCatalogSummary(tenantId),
        iamMatrixApi.listPermissions({
          tenantId,
          search: search || undefined,
          domain: domain || undefined,
          sensitivity: sensitivity || undefined,
          lifecycleStatus: lifecycleStatus || undefined,
          protectedOnly: protectedOnly || undefined,
          nonDelegableOnly: nonDelegableOnly || undefined,
          page,
          size: 20,
        }),
        iamMatrixApi.listBundles(tenantId),
      ]);
      setSummary(sum);
      setPermissions(list);
      setBundles(bnd);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load permission catalog.');
    } finally {
      setLoading(false);
    }
  }, [tenantId, search, domain, sensitivity, lifecycleStatus, protectedOnly, nonDelegableOnly, page]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const selectPermission = useCallback(
    async (key: string) => {
      setError(null);
      try {
        const detail = await iamMatrixApi.getPermissionDetail(key, tenantId);
        setSelectedDetail(detail);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Unable to load permission detail.');
      }
    },
    [tenantId],
  );

  const submitMetadataRequest = useCallback(
    async (payload: {
      permissionKey: string;
      lifecycleStatus: string;
      nonDelegable: boolean;
      conditionalRule?: string;
      description: string;
      justification: string;
    }) => {
      setSubmitting(true);
      setError(null);
      setMessage(null);
      try {
        const res = await iamMatrixApi.submitPermissionMetadataRequest({
          ...payload,
          tenantId: tenantId ?? null,
          dependencyKeys: [],
          conflictKeys: [],
          correlationId: `m52-perm-${Date.now()}`,
        });
        setMessage(`Submitted governed request ${res.requestCode}`);
        await refresh();
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Permission metadata request failed.');
      } finally {
        setSubmitting(false);
      }
    },
    [tenantId, refresh],
  );

  return {
    summary,
    permissions,
    bundles,
    selectedDetail,
    setSelectedDetail,
    search,
    setSearch,
    domain,
    setDomain,
    sensitivity,
    setSensitivity,
    lifecycleStatus,
    setLifecycleStatus,
    protectedOnly,
    setProtectedOnly,
    nonDelegableOnly,
    setNonDelegableOnly,
    page,
    setPage,
    loading,
    submitting,
    error,
    message,
    refresh,
    selectPermission,
    submitMetadataRequest,
  };
}
