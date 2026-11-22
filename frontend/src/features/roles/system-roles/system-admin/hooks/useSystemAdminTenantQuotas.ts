import { useState, useEffect } from 'react';
import { systemAdminQuotasApi } from '../api/system-admin-quotas.api';
import { TenantQuotaItem } from '../types/system-admin-billing.types';

export const useSystemAdminTenantQuotas = () => {
  const [quotas, setQuotas] = useState<TenantQuotaItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);
  const [search, setSearch] = useState('');

  const loadQuotas = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await systemAdminQuotasApi.getTenantQuotas();
      setQuotas(data);
    } catch {
      setError('Unable to load tenant platform quota consumption.');
    } finally {
      setLoading(false);
    }
  };

  const adjustQuota = async (companyId: number, adjustment: { resource: string; newLimit: number; reason: string }) => {
    setError(null);
    try {
      await systemAdminQuotasApi.adjustTenantQuota(companyId, adjustment);
      setActionSuccess(`Quota adjusted successfully for company #${companyId}.`);
      await loadQuotas();
    } catch {
      setError('Failed to update tenant quota allocation.');
    }
  };

  useEffect(() => {
    loadQuotas();
  }, []);

  const filteredQuotas = quotas.filter((q) =>
    q.companyName.toLowerCase().includes(search.toLowerCase()) ||
    q.planName.toLowerCase().includes(search.toLowerCase()) ||
    String(q.companyId).includes(search)
  );

  return {
    quotas: filteredQuotas,
    totalCount: filteredQuotas.length,
    loading,
    error,
    actionSuccess,
    clearActionSuccess: () => setActionSuccess(null),
    search,
    setSearch,
    adjustQuota,
    reload: loadQuotas,
  };
};
