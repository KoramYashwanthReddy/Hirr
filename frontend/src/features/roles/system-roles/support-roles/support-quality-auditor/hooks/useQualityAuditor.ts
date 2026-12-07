import { useCallback, useEffect, useState } from 'react';
import { qualityAuditorApi } from '../api/quality-auditor.api';
import {
  QualityAuditRunItem,
  QualityAuditSummary,
  QualityAuditTicket,
} from '../types/quality-auditor.types';

export function useQualityAuditor() {
  const [summary, setSummary] = useState<QualityAuditSummary>({});
  const [runs, setRuns] = useState<QualityAuditRunItem[]>([]);
  const [tickets, setTickets] = useState<QualityAuditTicket[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const [sRes, rRes, tRes] = await Promise.all([
      qualityAuditorApi.getSummary(),
      qualityAuditorApi.getRuns(),
      qualityAuditorApi.getTickets(),
    ]);
    if (!rRes.ok && !tRes.ok) {
      setError(rRes.error || tRes.error || 'Failed to load quality audit data.');
      setCorrelationId(rRes.correlationId || tRes.correlationId);
    }
    if (sRes.ok && sRes.data) setSummary(sRes.data);
    if (rRes.ok) setRuns(rRes.data || []);
    if (tRes.ok) setTickets(tRes.data || []);
    setIsLoading(false);
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  return { summary, runs, tickets, isLoading, error, correlationId, refresh };
}
