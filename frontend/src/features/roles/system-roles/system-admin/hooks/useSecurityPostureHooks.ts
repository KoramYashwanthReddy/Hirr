import { useState, useEffect, useCallback } from 'react';
import { securityPostureApi } from '../api/security-posture.api';
import { SecurityPostureSummary, SecurityFinding, SecurityAuditEvent } from '../types/system-admin-security.types';

export function useSecurityPosture() {
  const [posture, setPosture] = useState<SecurityPostureSummary | null>(null);
  const [findings, setFindings] = useState<SecurityFinding[]>([]);
  const [events, setEvents] = useState<SecurityAuditEvent[]>([]);
  const [loading, setLoading] = useState(false);
  const [severityFilter, setSeverityFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [posData, findData, evtData] = await Promise.all([
        securityPostureApi.getPosture().catch(() => null),
        securityPostureApi.listFindings(statusFilter || undefined, severityFilter || undefined).catch(() => []),
        securityPostureApi.listAuditEvents(0, 10).catch(() => []),
      ]);
      setPosture(posData);
      setFindings(findData);
      setEvents(evtData);
    } finally {
      setLoading(false);
    }
  }, [severityFilter, statusFilter]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const verifyFinding = async (findingId: string, notes?: string) => {
    await securityPostureApi.verifyFinding(findingId, notes);
    await loadData();
  };

  return {
    posture,
    findings,
    events,
    loading,
    severityFilter,
    setSeverityFilter,
    statusFilter,
    setStatusFilter,
    refresh: loadData,
    verifyFinding,
  };
}
