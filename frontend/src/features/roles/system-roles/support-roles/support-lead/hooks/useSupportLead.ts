import { useCallback, useEffect, useState } from 'react';
import { supportRequest } from '../../common';
import { SupportAgentTicket } from '../../support-agent/types/support-agent.types';

export interface LeadQueueRow {
  id: number | string;
  name: string;
  description?: string;
  activeTicketCount?: number;
  memberCount?: number;
  priorityTier?: string;
  enabled?: boolean;
}

export interface EligibleAgentRow {
  agentId?: number | string;
  userId?: number | string;
  fullName?: string;
  name?: string;
  email?: string;
  activeTicketCount?: number;
  maxCapacity?: number;
  available?: boolean;
}

function unwrapList<T>(raw: unknown): T[] {
  if (Array.isArray(raw)) return raw as T[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    if (Array.isArray(obj.content)) return obj.content as T[];
    if (Array.isArray(obj.items)) return obj.items as T[];
  }
  return [];
}

export function useSupportLead() {
  const [queues, setQueues] = useState<LeadQueueRow[]>([]);
  const [tickets, setTickets] = useState<SupportAgentTicket[]>([]);
  const [selectedQueueId, setSelectedQueueId] = useState<string | null>(null);
  const [eligibleAgents, setEligibleAgents] = useState<EligibleAgentRow[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const [qRes, tRes] = await Promise.all([
      supportRequest<unknown>('/api/v1/support/queues'),
      supportRequest<unknown>('/api/v1/support/tickets/agent?page=0&size=50'),
    ]);
    if (!qRes.ok) {
      setError(qRes.error || 'Failed to load team queues.');
      setCorrelationId(qRes.correlationId);
    } else {
      const qList = unwrapList<LeadQueueRow>(qRes.data);
      setQueues(qList);
      if (!selectedQueueId && qList.length > 0) {
        setSelectedQueueId(String(qList[0].id));
      }
    }
    if (tRes.ok) setTickets(unwrapList<SupportAgentTicket>(tRes.data));
    setIsLoading(false);
  }, [selectedQueueId]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  useEffect(() => {
    if (!selectedQueueId) return;
    let active = true;
    supportRequest<unknown>(`/api/v1/support/queues/${encodeURIComponent(selectedQueueId)}/eligible-agents`).then((res) => {
      if (active && res.ok) setEligibleAgents(unwrapList<EligibleAgentRow>(res.data));
    });
    return () => { active = false; };
  }, [selectedQueueId]);

  const reassignTicket = async (ticketRef: string, agentId: string) => {
    setFeedback(null);
    const res = await supportRequest<unknown>(`/api/v1/support/tickets/${encodeURIComponent(ticketRef)}/assignment`, {
      method: 'PUT',
      body: JSON.stringify({ agentId: Number(agentId) || agentId, reason: 'Support Lead queue balance' }),
    });
    if (!res.ok) {
      setFeedback(res.error || 'Failed to reassign ticket.');
      return;
    }
    setFeedback(`Ticket ${ticketRef} assigned.`);
    await refresh();
  };

  return {
    queues, tickets, selectedQueueId, setSelectedQueueId,
    eligibleAgents, isLoading, error, correlationId, feedback,
    refresh, reassignTicket,
  };
}
