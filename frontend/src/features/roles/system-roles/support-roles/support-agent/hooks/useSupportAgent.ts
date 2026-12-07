import { useCallback, useEffect, useMemo, useState } from 'react';
import { supportAgentApi } from '../api/support-agent.api';
import { supportAgentChatApi } from '../api/support-agent-chat.api';
import { AgentInboxView, LiveChatSession, SupportAgentTicket } from '../types/support-agent.types';

export function useSupportAgent() {
  const [tickets, setTickets] = useState<SupportAgentTicket[]>([]);
  const [chatQueue, setChatQueue] = useState<LiveChatSession[]>([]);
  const [activeChats, setActiveChats] = useState<LiveChatSession[]>([]);
  const [agentStatus, setAgentStatus] = useState<'AVAILABLE' | 'BUSY' | 'AWAY' | 'OFFLINE'>('AVAILABLE');
  const [workload, setWorkload] = useState({ active: 0, max: 5 });

  const [inboxView, setInboxView] = useState<AgentInboxView>('ALL');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const [inboxRes, availRes, workRes, qRes, actRes] = await Promise.all([
      supportAgentApi.getInbox(statusFilter),
      supportAgentApi.getAvailability(),
      supportAgentApi.getWorkload(),
      supportAgentChatApi.getQueue(),
      supportAgentChatApi.getActiveChats(),
    ]);
    if (!inboxRes.ok) {
      setError(inboxRes.error || 'Failed to load agent inbox.');
      setCorrelationId(inboxRes.correlationId);
    } else {
      setTickets(inboxRes.data || []);
    }
    if (availRes.ok && availRes.data?.status) setAgentStatus(availRes.data.status);
    if (workRes.ok && workRes.data) {
      setWorkload({ active: workRes.data.activeTickets ?? 0, max: workRes.data.maxCapacity ?? 5 });
    }
    if (qRes.ok) setChatQueue(qRes.data || []);
    if (actRes.ok) setActiveChats(actRes.data || []);
    setIsLoading(false);
  }, [statusFilter]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const changeAvailability = async (next: 'AVAILABLE' | 'BUSY' | 'AWAY' | 'OFFLINE') => {
    setAgentStatus(next);
    await supportAgentApi.updateAvailability(next);
  };

  const counts = useMemo(() => {
    const assignedToMe = tickets.filter((t) => t.assignedAgentId || t.assignedToMe).length;
    const unassigned = tickets.filter((t) => !t.assignedAgentId && !t.assignedAgent).length;
    const awaitingCust = tickets.filter((t) => t.status === 'AWAITING_CUSTOMER').length;
    const urgent = tickets.filter((t) => t.priority === 'HIGH' || t.priority === 'CRITICAL').length;
    return { assignedToMe, unassigned, awaitingCust, urgent };
  }, [tickets]);

  const filteredTickets = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return tickets.filter((t) => {
      if (inboxView === 'ASSIGNED_TO_ME' && !t.assignedAgentId && !t.assignedToMe) return false;
      if (inboxView === 'UNASSIGNED' && (t.assignedAgentId || t.assignedAgent)) return false;
      if (inboxView === 'HIGH_PRIORITY' && t.priority !== 'HIGH' && t.priority !== 'CRITICAL') return false;
      if (q) {
        const ref = (t.referenceCode || t.ticketNumber || String(t.id)).toLowerCase();
        if (!ref.includes(q) && !(t.subject || '').toLowerCase().includes(q)) return false;
      }
      return true;
    });
  }, [tickets, inboxView, searchQuery]);

  return {
    filteredTickets,
    counts,
    chatQueue,
    activeChats,
    agentStatus,
    changeAvailability,
    workload,
    inboxView,
    setInboxView,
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
