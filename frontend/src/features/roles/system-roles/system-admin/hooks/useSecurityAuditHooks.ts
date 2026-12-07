import { useState, useEffect, useCallback } from 'react';
import { securityAuditApi } from '../api/security-audit.api';
import { AuditSummary, AuditEventItem, AuditIntegrityResult } from '../types/system-admin-security.types';

export function useSecurityAudit() {
  const [summary, setSummary] = useState<AuditSummary | null>(null);
  const [events, setEvents] = useState<AuditEventItem[]>([]);
  const [verifying, setVerifying] = useState(false);
  const [verifyResult, setVerifyResult] = useState<AuditIntegrityResult | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [sumData, evtData] = await Promise.all([
        securityAuditApi.getSummary(),
        securityAuditApi.listAuditEvents(0, 15),
      ]);
      setSummary(sumData);
      setEvents(evtData);
      setError(null);
    } catch (cause) {
      setSummary(null);
      setEvents([]);
      setError(cause instanceof Error ? cause.message : 'Audit data could not be loaded');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const verifyIntegrity = async () => {
    setVerifying(true);
    try {
      const res = await securityAuditApi.verifyChainIntegrity();
      setVerifyResult(res);
      await loadData();
    } catch (cause) {
      setVerifyResult(null);
      setError(cause instanceof Error ? cause.message : 'Integrity check failed');
    } finally {
      setVerifying(false);
    }
  };

  return {
    summary,
    events,
    verifying,
    verifyResult,
    error,
    loading,
    refresh: loadData,
    verifyIntegrity,
  };
}
