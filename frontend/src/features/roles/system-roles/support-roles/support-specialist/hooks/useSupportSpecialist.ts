import { useCallback, useEffect, useMemo, useState } from 'react';
import { supportRequest } from '../../common/api/support-http';
import { SupportTicketItem } from '../../common/types/support-common.types';

function unwrapList(raw: unknown): SupportTicketItem[] {
  if (Array.isArray(raw)) return raw as SupportTicketItem[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    if (Array.isArray(obj.content)) return obj.content as SupportTicketItem[];
    if (Array.isArray(obj.items)) return obj.items as SupportTicketItem[];
  }
  return [];
}

export function useSupportSpecialist() {
  const [tickets, setTickets] = useState<SupportTicketItem[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const res = await supportRequest<unknown>('/api/v1/support/tickets/agent?page=0&size=50');
    if (!res.ok) {
      setError(res.error || 'Failed to load specialized queue.');
      setCorrelationId(res.correlationId);
    } else {
      setTickets(unwrapList(res.data));
    }
    setIsLoading(false);
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const counts = useMemo(() => {
    const tech = tickets.filter((t) => (t.category || '').toUpperCase().includes('TECH')).length;
    const billing = tickets.filter((t) => (t.category || '').toUpperCase().includes('BILL')).length;
    const trust = tickets.filter((t) => (t.category || '').toUpperCase().includes('TRUST')).length;
    const esc = tickets.filter((t) => t.status === 'ESCALATED' || t.priority === 'CRITICAL').length;
    return { tech, billing, trust, esc };
  }, [tickets]);

  return { tickets, counts, isLoading, error, correlationId, refresh };
}
