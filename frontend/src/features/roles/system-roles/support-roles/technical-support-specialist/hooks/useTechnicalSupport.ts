import { useCallback, useEffect, useMemo, useState } from 'react';
import { technicalSupportApi } from '../api/technical-support.api';
import { TechnicalSupportTicket } from '../types/technical-support.types';

export function useTechnicalSupport() {
  const [tickets, setTickets] = useState<TechnicalSupportTicket[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const res = await technicalSupportApi.getTickets();
    if (!res.ok) {
      setError(res.error || 'Failed to load technical queue.');
      setCorrelationId(res.correlationId);
    } else {
      setTickets(res.data || []);
    }
    setIsLoading(false);
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const metrics = useMemo(() => {
    const critical = tickets.filter((t) => t.priority === 'CRITICAL' || t.priority === 'HIGH').length;
    const awaiting = tickets.filter((t) => t.status === 'AWAITING_CUSTOMER').length;
    const resolved = tickets.filter((t) => t.status === 'RESOLVED' || t.status === 'CLOSED').length;
    return { total: tickets.length, critical, awaiting, resolved };
  }, [tickets]);

  const filteredTickets = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return tickets.filter((t) => {
      if (statusFilter !== 'ALL' && t.status !== statusFilter) return false;
      if (q) {
        const ref = (t.referenceCode || t.ticketNumber || String(t.id)).toLowerCase();
        if (!ref.includes(q) && !(t.subject || '').toLowerCase().includes(q)) return false;
      }
      return true;
    });
  }, [tickets, statusFilter, searchQuery]);

  return {
    filteredTickets,
    metrics,
    isLoading,
    error,
    correlationId,
    statusFilter,
    setStatusFilter,
    searchQuery,
    setSearchQuery,
    refresh,
  };
}
