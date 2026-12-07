import { useCallback, useEffect, useMemo, useState } from 'react';
import { supportTeamLeadApi } from '../api/support-team-lead.api';
import { TeamAgentAvailability, TeamLeadTicket, TeamQueueItem } from '../types/support-team-lead.types';

export function useSupportTeamLead() {
  const [queues, setQueues] = useState<TeamQueueItem[]>([]);
  const [tickets, setTickets] = useState<TeamLeadTicket[]>([]);
  const [roster, setRoster] = useState<TeamAgentAvailability[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);

  const [queueFilter, setQueueFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [priorityFilter, setPriorityFilter] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const [qRes, tRes, rRes] = await Promise.all([
      supportTeamLeadApi.getQueues(),
      supportTeamLeadApi.getTickets(statusFilter),
      supportTeamLeadApi.getAvailability(),
    ]);
    if (!tRes.ok) {
      setError(tRes.error || 'Failed to load team triage data.');
      setCorrelationId(tRes.correlationId);
    } else {
      setTickets(tRes.data || []);
    }
    if (qRes.ok && Array.isArray(qRes.data)) setQueues(qRes.data);
    if (rRes.ok && Array.isArray(rRes.data)) setRoster(rRes.data);
    setIsLoading(false);
  }, [statusFilter]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const filteredTickets = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return tickets.filter((t) => {
      if (queueFilter !== 'ALL' && (t.queueName || t.category) !== queueFilter) return false;
      if (priorityFilter !== 'ALL' && (t.priority || '').toUpperCase() !== priorityFilter) return false;
      if (q) {
        const ref = (t.referenceCode || t.ticketNumber || String(t.id)).toLowerCase();
        const subj = (t.subject || '').toLowerCase();
        if (!ref.includes(q) && !subj.includes(q)) return false;
      }
      return true;
    });
  }, [tickets, queueFilter, priorityFilter, searchQuery]);

  const metrics = useMemo(() => {
    const pendingReassignment = tickets.filter((t) => !t.assigneeName || t.status === 'ESCALATED').length;
    const criticalSla = tickets.filter((t) => t.priority === 'CRITICAL' || t.slaBreached).length;
    const onlineAgents = roster.filter((a) => ['AVAILABLE', 'ONLINE', 'BUSY'].includes((a.status || '').toUpperCase())).length;
    return { queueCount: queues.length, pendingReassignment, criticalSla, onlineAgents };
  }, [queues, tickets, roster]);

  return {
    queues,
    roster,
    filteredTickets,
    metrics,
    isLoading,
    error,
    correlationId,
    queueFilter,
    setQueueFilter,
    statusFilter,
    setStatusFilter,
    priorityFilter,
    setPriorityFilter,
    searchQuery,
    setSearchQuery,
    refresh,
  };
}
