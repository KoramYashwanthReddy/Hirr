import { useCallback, useEffect, useState } from 'react';
import { iamCompanyApi } from '../api/iam-company.api';
import { resolveActiveCompanyId } from '../api/company-api.client';
import type { PagedResult } from '../../../system-roles/system-admin/types/iam-admin.types';
import type {
  AuthorizedCompanySummary,
  CompanyAccessDashboard,
  CompanyCustomRoleItem,
  CompanyGovernanceRequestItem,
  CompanyMemberItem,
  OrgUnitItem,
} from '../types/iam-company.types';

export function useCompanyGovernance(initialTenantId?: number) {
  const [companies, setCompanies] = useState<AuthorizedCompanySummary[]>([]);
  const [tenantId, setTenantId] = useState<number | null>(initialTenantId ?? null);
  const [resolvingTenant, setResolvingTenant] = useState<boolean>(!initialTenantId);
  const [dashboard, setDashboard] = useState<CompanyAccessDashboard | null>(null);
  const [members, setMembers] = useState<PagedResult<CompanyMemberItem> | null>(null);
  const [customRoles, setCustomRoles] = useState<CompanyCustomRoleItem[]>([]);
  const [orgUnits, setOrgUnits] = useState<OrgUnitItem[]>([]);
  const [requests, setRequests] = useState<PagedResult<CompanyGovernanceRequestItem> | null>(null);

  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    async function resolveTenant() {
      try {
        const [list, activeIdStr] = await Promise.all([
          iamCompanyApi.listAuthorizedCompanies().catch(() => [] as AuthorizedCompanySummary[]),
          resolveActiveCompanyId().catch(() => null),
        ]);
        if (!active) return;
        setCompanies(list);
        if (initialTenantId) {
          setTenantId(initialTenantId);
        } else if (activeIdStr && Number(activeIdStr) > 0) {
          setTenantId(Number(activeIdStr));
        } else if (list.length > 0) {
          setTenantId(list[0].tenantId);
        } else {
          setLoading(false);
        }
      } finally {
        if (active) setResolvingTenant(false);
      }
    }
    void resolveTenant();
    return () => {
      active = false;
    };
  }, [initialTenantId]);

  const refresh = useCallback(async () => {
    if (!tenantId) return;
    setLoading(true);
    setError(null);
    try {
      const [dash, mems, roles, orgs, reqs] = await Promise.all([
        iamCompanyApi.getDashboard(tenantId),
        iamCompanyApi.listMembers(tenantId, search || undefined, 0),
        iamCompanyApi.listCustomRoles(tenantId),
        iamCompanyApi.listOrgUnits(tenantId),
        iamCompanyApi.listRequests(tenantId),
      ]);
      setDashboard(dash);
      setMembers(mems);
      setCustomRoles(roles);
      setOrgUnits(orgs);
      setRequests(reqs);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load company governance data.');
    } finally {
      setLoading(false);
    }
  }, [tenantId, search]);

  useEffect(() => {
    if (tenantId) {
      void refresh();
    }
  }, [tenantId, refresh]);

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
        setError(err instanceof Error ? err.message : 'Company governance operation failed.');
      } finally {
        setSubmitting(false);
      }
    },
    [refresh],
  );

  return {
    companies,
    tenantId: tenantId ?? 0,
    setTenantId: (id: number) => setTenantId(id),
    resolvingTenant,
    dashboard,
    members,
    customRoles,
    orgUnits,
    requests,
    search,
    setSearch,
    loading,
    submitting,
    error,
    message,
    refresh,
    runAction,
  };
}
