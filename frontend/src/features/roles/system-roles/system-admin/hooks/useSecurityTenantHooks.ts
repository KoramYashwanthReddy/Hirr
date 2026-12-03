import { useState, useEffect, useCallback } from 'react';
import { securityTenantApi } from '../api/security-tenant.api';
import { TenantSecuritySummary, TenantSecurityPolicy, TenantCrossCompanyAuth } from '../types/system-admin-security.types';

export function useSecurityTenant() {
  const [summary, setSummary] = useState<TenantSecuritySummary | null>(null);
  const [policies, setPolicies] = useState<TenantSecurityPolicy[]>([]);
  const [grants, setGrants] = useState<TenantCrossCompanyAuth[]>([]);
  const [loading, setLoading] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [sumData, polData, grantData] = await Promise.all([
        securityTenantApi.getSummary().catch(() => null),
        securityTenantApi.getPolicies().catch(() => []),
        securityTenantApi.listActiveGrants().catch(() => []),
      ]);
      setSummary(sumData);
      setPolicies(polData);
      setGrants(grantData);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const grantAccess = async (payload: {
    sourceCompanyId: number;
    targetCompanyId: number;
    purpose: string;
    expiresInHours?: number;
  }) => {
    await securityTenantApi.grantCrossCompanyAccess(payload);
    await loadData();
  };

  const revokeAccess = async (authId: string) => {
    await securityTenantApi.revokeCrossCompanyAccess(authId);
    await loadData();
  };

  return {
    summary,
    policies,
    grants,
    loading,
    refresh: loadData,
    grantAccess,
    revokeAccess,
  };
}
