import { useState, useEffect, useCallback } from 'react';
import { CompanyOverrideItem } from '../types/system-admin-billing.types';
import { systemAdminOverridesApi } from '../api/system-admin-overrides.api';

export const useSystemAdminOverrides = () => {
  const [overrides, setOverrides] = useState<CompanyOverrideItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const loadOverrides = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await systemAdminOverridesApi.getOverrides();
      setOverrides(data);
    } catch (err: any) {
      setError(err.message || 'Failed to load company overrides');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadOverrides();
  }, [loadOverrides]);

  const addOverride = async (payload: Partial<CompanyOverrideItem>) => {
    const res = await systemAdminOverridesApi.createOverride(payload);
    if (res.success) {
      setActionSuccess('Company override applied successfully.');
      await loadOverrides();
      return true;
    }
    setError(res.error || 'Failed to create override');
    return false;
  };

  const removeOverride = async (id: number) => {
    const ok = await systemAdminOverridesApi.deleteOverride(id);
    if (ok) {
      setActionSuccess('Override removed successfully.');
      await loadOverrides();
    }
  };

  return {
    overrides,
    loading,
    error,
    actionSuccess,
    clearSuccess: () => setActionSuccess(null),
    refresh: loadOverrides,
    addOverride,
    removeOverride,
  };
};
