import { useCallback, useEffect, useState } from 'react';
import { supportRequest } from '../../common';

export interface AuditRunRow {
  id: number | string;
  runCode?: string;
  scope?: string;
  verificationStatus?: string;
  integritySeal?: string;
  createdAt?: string;
}

export interface TicketAuditRow {
  id?: number | string;
  ticketReference?: string;
  action?: string;
  actorEmail?: string;
  actorRole?: string;
  createdAt?: string;
  sha256Hash?: string;
}

export interface QualityReviewRow {
  id?: number | string;
  ticketReference?: string;
  agentName?: string;
  score?: number;
  status?: string;
  createdAt?: string;
}

function unwrap<T>(raw: unknown): T[] {
  if (Array.isArray(raw)) return raw as T[];
  if (raw && typeof raw === 'object') {
    const obj = raw as Record<string, unknown>;
    if (Array.isArray(obj.content)) return obj.content as T[];
    if (Array.isArray(obj.items)) return obj.items as T[];
  }
  return [];
}

export function useSupportAuditor() {
  const [runs, setRuns] = useState<AuditRunRow[]>([]);
  const [ticketAudits, setTicketAudits] = useState<TicketAuditRow[]>([]);
  const [reviews, setReviews] = useState<QualityReviewRow[]>([]);
  const [summary, setSummary] = useState<Record<string, unknown>>({});
  const [ownershipHistory, setOwnershipHistory] = useState<Array<Record<string, unknown>>>([]);
  const [inspectRef, setInspectRef] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const [rRes, sRes, aRes, qRes] = await Promise.all([
      supportRequest<unknown>('/api/v1/support/audit/runs'),
      supportRequest<Record<string, unknown>>('/api/v1/support/audit/summary'),
      supportRequest<unknown>('/api/v1/support/tickets/audits/page?page=0&size=30'),
      supportRequest<unknown>('/api/v1/support/quality/reviews'),
    ]);
    if (!rRes.ok && !sRes.ok) {
      setError(rRes.error || sRes.error || 'Failed to load audit compliance records.');
      setCorrelationId(rRes.correlationId || sRes.correlationId);
    }
    if (rRes.ok) setRuns(unwrap<AuditRunRow>(rRes.data));
    if (sRes.ok && sRes.data) setSummary(sRes.data);
    if (aRes.ok) setTicketAudits(unwrap<TicketAuditRow>(aRes.data));
    if (qRes.ok) setReviews(unwrap<QualityReviewRow>(qRes.data));
    setIsLoading(false);
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const inspectOwnership = async (ticketRef: string) => {
    setInspectRef(ticketRef);
    const res = await supportRequest<unknown>(`/api/v1/support/tickets/${encodeURIComponent(ticketRef)}/ownership-history`);
    setOwnershipHistory(res.ok ? unwrap<Record<string, unknown>>(res.data) : []);
  };

  return {
    runs, ticketAudits, reviews, summary, ownershipHistory, inspectRef,
    setInspectRef, isLoading, error, correlationId, refresh, inspectOwnership,
  };
}
