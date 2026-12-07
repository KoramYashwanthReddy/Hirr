import { useCallback, useEffect, useMemo, useState } from 'react';
import { trustSafetyApi } from '../api/trust-safety.api';
import { TrustSafetyDashboardMetrics, TrustSafetyInvestigation } from '../types/trust-safety.types';

export function useTrustSafety() {
  const [metrics, setMetrics] = useState<TrustSafetyDashboardMetrics>({});
  const [investigations, setInvestigations] = useState<TrustSafetyInvestigation[]>([]);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const [mRes, iRes] = await Promise.all([
      trustSafetyApi.getDashboard(),
      trustSafetyApi.getInvestigations(statusFilter),
    ]);
    if (!iRes.ok) {
      setError(iRes.error || 'Failed to load trust & safety investigations.');
      setCorrelationId(iRes.correlationId);
    } else {
      setInvestigations(iRes.data || []);
    }
    if (mRes.ok && mRes.data) setMetrics(mRes.data);
    setIsLoading(false);
  }, [statusFilter]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const filtered = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return investigations;
    return investigations.filter((inv) => {
      const ref = (inv.referenceCode || String(inv.id)).toLowerCase();
      const title = (inv.title || inv.subject || '').toLowerCase();
      return ref.includes(q) || title.includes(q);
    });
  }, [investigations, searchQuery]);

  return {
    metrics,
    filtered,
    statusFilter,
    setStatusFilter,
    searchQuery,
    setSearchQuery,
    isLoading,
    error,
    correlationId,
    refresh,
  };
}
