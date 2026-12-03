import { useCallback, useEffect, useState } from 'react';
import { iamAdminApi } from '../api/iam-admin.api';
import type { IamAdminDashboardData, RoleCapabilitySummary } from '../types/iam-admin.types';

export function useIamAdminDashboard(tenantId?: number) {
  const [dashboard, setDashboard] = useState<IamAdminDashboardData | null>(null);
  const [capabilities, setCapabilities] = useState<RoleCapabilitySummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [dash, caps] = await Promise.all([
        iamAdminApi.getDashboard(tenantId),
        iamAdminApi.getCapabilities(),
      ]);
      setDashboard(dash);
      setCapabilities(caps);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load IAM administration dashboard.');
    } finally {
      setLoading(false);
    }
  }, [tenantId]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  return {
    dashboard,
    capabilities,
    loading,
    error,
    refresh,
  };
}
