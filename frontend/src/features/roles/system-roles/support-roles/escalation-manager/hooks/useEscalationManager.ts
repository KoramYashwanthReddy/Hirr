import { useCallback, useEffect, useMemo, useState } from 'react';
import { escalationManagerApi } from '../api/escalation-manager.api';
import { EscalationRecord, EscalationWorkspaceMetrics } from '../types/escalation-manager.types';

export function useEscalationManager() {
  const [metrics, setMetrics] = useState<EscalationWorkspaceMetrics>({});
  const [escalations, setEscalations] = useState<EscalationRecord[]>([]);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const [mRes, eRes] = await Promise.all([
      escalationManagerApi.getMetrics(),
      escalationManagerApi.getEscalations(statusFilter),
    ]);
    if (!eRes.ok) {
      setError(eRes.error || 'Failed to load escalations.');
      setCorrelationId(eRes.correlationId);
    } else {
      setEscalations(eRes.data || []);
    }
    if (mRes.ok && mRes.data) setMetrics(mRes.data);
    setIsLoading(false);
  }, [statusFilter]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const filtered = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return escalations;
    return escalations.filter((e) => {
      const ref = (e.referenceCode || e.ticketReference || String(e.id)).toLowerCase();
      const title = (e.title || e.subject || '').toLowerCase();
      return ref.includes(q) || title.includes(q);
    });
  }, [escalations, searchQuery]);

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
