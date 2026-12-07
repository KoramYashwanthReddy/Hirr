import { useCallback, useEffect, useMemo, useState } from 'react';
import { customerSuccessApi } from '../api/customer-success.api';
import { CustomerRelationshipItem, CustomerSuccessDashboardMetrics } from '../types/customer-success.types';

export function useCustomerSuccess() {
  const [metrics, setMetrics] = useState<CustomerSuccessDashboardMetrics>({});
  const [relationships, setRelationships] = useState<CustomerRelationshipItem[]>([]);
  const [healthFilter, setHealthFilter] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const [dRes, rRes] = await Promise.all([
      customerSuccessApi.getDashboard(),
      customerSuccessApi.getRelationships(healthFilter),
    ]);
    if (!rRes.ok) {
      setError(rRes.error || 'Failed to load customer success relationships.');
      setCorrelationId(rRes.correlationId);
    } else {
      setRelationships(rRes.data || []);
    }
    if (dRes.ok && dRes.data) setMetrics(dRes.data);
    setIsLoading(false);
  }, [healthFilter]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const filtered = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return relationships;
    return relationships.filter((r) =>
      (r.companyName || r.accountName || '').toLowerCase().includes(q),
    );
  }, [relationships, searchQuery]);

  return {
    metrics,
    filtered,
    healthFilter,
    setHealthFilter,
    searchQuery,
    setSearchQuery,
    isLoading,
    error,
    correlationId,
    refresh,
  };
}
