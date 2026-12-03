import { useState, useEffect, useCallback } from 'react';
import { securityIncidentsApi } from '../api/security-incidents.api';
import { IncidentSummary, SecurityIncident } from '../types/system-admin-security.types';

export function useSecurityIncidents() {
  const [summary, setSummary] = useState<IncidentSummary | null>(null);
  const [incidents, setIncidents] = useState<SecurityIncident[]>([]);
  const [loading, setLoading] = useState(false);
  const [severity, setSeverity] = useState('');
  const [status, setStatus] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [sumData, incData] = await Promise.all([
        securityIncidentsApi.getSummary().catch(() => null),
        securityIncidentsApi.listIncidents(status || undefined, severity || undefined).catch(() => []),
      ]);
      setSummary(sumData);
      setIncidents(incData);
    } finally {
      setLoading(false);
    }
  }, [status, severity]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const transitionStatus = async (ref: string, targetState: string, reason: string) => {
    await securityIncidentsApi.transitionLifecycle(ref, targetState, reason);
    await loadData();
  };

  const executeContainment = async (ref: string, actionType: string, target: string) => {
    await securityIncidentsApi.executeContainment(ref, actionType, target);
    await loadData();
  };

  return {
    summary,
    incidents,
    loading,
    severity,
    setSeverity,
    status,
    setStatus,
    refresh: loadData,
    transitionStatus,
    executeContainment,
  };
}
