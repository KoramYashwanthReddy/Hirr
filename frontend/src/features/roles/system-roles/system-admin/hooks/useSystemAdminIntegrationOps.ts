import { useState, useEffect, useCallback } from 'react';
import {
  IntegrationEnvironment,
  AlertIncident,
  AlertSummaryMetrics,
  AlertRule,
} from '../types/system-admin-integrations.types';
import { systemAdminIntegrationsOpsApi } from '../api/system-admin-integrations-ops.api';

export function useSystemAdminIntegrationOps() {
  const [environments, setEnvironments] = useState<IntegrationEnvironment[]>([]);
  const [alertMetrics, setAlertMetrics] = useState<AlertSummaryMetrics | null>(null);
  const [incidents, setIncidents] = useState<AlertIncident[]>([]);
  const [rules, setRules] = useState<AlertRule[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [envs, metrics, inc, r] = await Promise.all([
        systemAdminIntegrationsOpsApi.getEnvironments(),
        systemAdminIntegrationsOpsApi.getAlertMetrics(),
        systemAdminIntegrationsOpsApi.getAlertIncidents(),
        systemAdminIntegrationsOpsApi.getAlertRules(),
      ]);
      setEnvironments(envs);
      setAlertMetrics(metrics);
      setIncidents(inc);
      setRules(r);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load ops metrics');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const acknowledgeAlert = async (id: number) => {
    const ok = await systemAdminIntegrationsOpsApi.acknowledgeAlert(id);
    if (ok) await loadData();
    return ok;
  };

  const resolveAlert = async (id: number) => {
    const ok = await systemAdminIntegrationsOpsApi.resolveAlert(id);
    if (ok) await loadData();
    return ok;
  };

  const toggleRule = async (ruleId: number) => {
    const ok = await systemAdminIntegrationsOpsApi.toggleAlertRule(ruleId);
    if (ok) await loadData();
    return ok;
  };

  return {
    environments,
    alertMetrics,
    incidents,
    rules,
    loading,
    error,
    refresh: loadData,
    acknowledgeAlert,
    resolveAlert,
    toggleRule,
  };
}
