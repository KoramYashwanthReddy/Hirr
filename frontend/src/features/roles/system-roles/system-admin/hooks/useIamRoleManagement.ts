import { useCallback, useEffect, useState } from 'react';
import { iamAdminApi } from '../api/iam-admin.api';
import type {
  AssignedIdentitySummary,
  PagedResult,
  RoleCapabilitySummary,
  RoleChangeRequestItem,
  RoleVersionComparison,
  SystemRoleDetailData,
  SystemRoleSummary,
} from '../types/iam-admin.types';

export function useIamRoleManagement(tenantId?: number) {
  const [roles, setRoles] = useState<PagedResult<SystemRoleSummary> | null>(null);
  const [requests, setRequests] = useState<PagedResult<RoleChangeRequestItem> | null>(null);
  const [capabilities, setCapabilities] = useState<RoleCapabilitySummary | null>(null);
  const [selectedDetail, setSelectedDetail] = useState<SystemRoleDetailData | null>(null);
  const [identities, setIdentities] = useState<PagedResult<AssignedIdentitySummary> | null>(null);
  const [comparison, setComparison] = useState<RoleVersionComparison | null>(null);

  const [search, setSearch] = useState('');
  const [scopeType, setScopeType] = useState('');
  const [classification, setClassification] = useState('');
  const [lifecycle, setLifecycle] = useState('');
  const [protectedOnly, setProtectedOnly] = useState(false);
  const [sortBy, setSortBy] = useState('canonicalId');
  const [sortDir, setSortDir] = useState<'asc' | 'desc'>('asc');
  const [page, setPage] = useState(0);

  const [loading, setLoading] = useState(true);
  const [detailLoading, setDetailLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [actionMessage, setActionMessage] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [rolesRes, reqRes, capsRes] = await Promise.all([
        iamAdminApi.listRoles({
          tenantId,
          search: search || undefined,
          scopeType: scopeType || undefined,
          classification: classification || undefined,
          lifecycle: lifecycle || undefined,
          protectedOnly: protectedOnly || undefined,
          sortBy,
          sortDir,
          page,
          size: 15,
        }),
        iamAdminApi.listChangeRequests({ tenantId, page: 0, size: 15 }),
        iamAdminApi.getCapabilities(),
      ]);
      setRoles(rolesRes);
      setRequests(reqRes);
      setCapabilities(capsRes);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load system role directory.');
    } finally {
      setLoading(false);
    }
  }, [tenantId, search, scopeType, classification, lifecycle, protectedOnly, sortBy, sortDir, page]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const selectRole = useCallback(
    async (roleId: number) => {
      setDetailLoading(true);
      setError(null);
      setComparison(null);
      try {
        const [detail, ids] = await Promise.all([
          iamAdminApi.getRoleDetail(roleId, tenantId),
          iamAdminApi.listAssignedIdentities(roleId, 0, 10, tenantId),
        ]);
        setSelectedDetail(detail);
        setIdentities(ids);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Unable to load role details.');
      } finally {
        setDetailLoading(false);
      }
    },
    [tenantId],
  );

  const compareRoleVersions = useCallback(
    async (roleId: number, baseRev: number, targetRev: number) => {
      try {
        const res = await iamAdminApi.compareVersions(roleId, baseRev, targetRev, tenantId);
        setComparison(res);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Unable to compare role versions.');
      }
    },
    [tenantId],
  );

  const runAction = useCallback(
    async (fn: () => Promise<unknown>, successText: string) => {
      setSubmitting(true);
      setError(null);
      setActionMessage(null);
      try {
        await fn();
        setActionMessage(successText);
        await refresh();
        if (selectedDetail?.summary.id) {
          await selectRole(selectedDetail.summary.id);
        }
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Role governance operation failed.');
      } finally {
        setSubmitting(false);
      }
    },
    [refresh, selectRole, selectedDetail],
  );

  return {
    roles,
    requests,
    capabilities,
    selectedDetail,
    identities,
    comparison,
    search,
    setSearch,
    scopeType,
    setScopeType,
    classification,
    setClassification,
    lifecycle,
    setLifecycle,
    protectedOnly,
    setProtectedOnly,
    sortBy,
    setSortBy,
    sortDir,
    setSortDir,
    page,
    setPage,
    loading,
    detailLoading,
    submitting,
    error,
    actionMessage,
    refresh,
    selectRole,
    compareRoleVersions,
    runAction,
    setSelectedDetail,
  };
}
