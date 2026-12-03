import { useState, useEffect, useCallback } from 'react';
import { securityAuditApi } from '../api/security-audit.api';
import { AuditSummary, AuditEventItem } from '../types/system-admin-security.types';

export function useSecurityAudit() {
  const [summary, setSummary] = useState<AuditSummary | null>(null);
  const [events, setEvents] = useState<AuditEventItem[]>([]);
  const [verifying, setVerifying] = useState(false);
  const [verifyResult, setVerifyResult] = useState<any>(null);
  const [loading, setLoading] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [sumData, evtData] = await Promise.all([
        securityAuditApi.getSummary().catch(() => null),
        securityAuditApi.listAuditEvents(0, 15).catch(() => []),
      ]);
      setSummary(sumData);
      setEvents(evtData);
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
    } finally {
      setVerifying(false);
    }
  };

  return {
    summary,
    events,
    verifying,
    verifyResult,
    loading,
    refresh: loadData,
    verifyIntegrity,
  };
}
