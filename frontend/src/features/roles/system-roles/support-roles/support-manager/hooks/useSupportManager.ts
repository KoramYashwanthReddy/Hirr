import { useCallback, useEffect, useMemo, useState } from 'react';
import { supportManagerApi } from '../api/support-manager.api';
import { ManagerAgentItem, ManagerBacklogTicket, ManagerWorkloadSummary } from '../types/support-manager.types';

export function useSupportManager() {
  const [summary, setSummary] = useState<ManagerWorkloadSummary>({});
  const [agents, setAgents] = useState<ManagerAgentItem[]>([]);
  const [backlog, setBacklog] = useState<ManagerBacklogTicket[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [priorityFilter, setPriorityFilter] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const [wRes, aRes, bRes] = await Promise.all([
      supportManagerApi.getWorkload(),
      supportManagerApi.getAvailability(),
      supportManagerApi.getBacklog(statusFilter),
    ]);
    if (!bRes.ok && !aRes.ok) {
      setError(bRes.error || aRes.error || 'Failed to load support manager data.');
      setCorrelationId(bRes.correlationId || aRes.correlationId);
    }
    if (wRes.ok && wRes.data) setSummary(wRes.data);
    if (aRes.ok && Array.isArray(aRes.data)) setAgents(aRes.data);
    if (bRes.ok) setBacklog(bRes.data || []);
    setIsLoading(false);
  }, [statusFilter]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const filteredBacklog = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return backlog.filter((t) => {
      if (priorityFilter !== 'ALL' && (t.priority || '').toUpperCase() !== priorityFilter) return false;
      if (q) {
        const ref = (t.referenceCode || t.ticketNumber || String(t.id)).toLowerCase();
        if (!ref.includes(q) && !(t.subject || '').toLowerCase().includes(q)) return false;
      }
      return true;
    });
  }, [backlog, priorityFilter, searchQuery]);

  const toggleAgentStatus = async (agentId: string | number, nextStatus: string) => {
    await supportManagerApi.updateAvailability(agentId, nextStatus);
    await refresh();
  };

  const closeTicket = async (ref: string) => {
    await supportManagerApi.closeTicket(ref);
    await refresh();
  };

  return {
    summary,
    agents,
    filteredBacklog,
    isLoading,
    error,
    correlationId,
    statusFilter,
    setStatusFilter,
    priorityFilter,
    setPriorityFilter,
    searchQuery,
    setSearchQuery,
    refresh,
    toggleAgentStatus,
    closeTicket,
  };
}
