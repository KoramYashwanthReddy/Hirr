import { useState, useEffect, useCallback } from 'react';
import { CircuitBreakerMetrics } from '../types/system-admin-integrations.types';
import { systemAdminIntegrationsHealthApi } from '../api/system-admin-integrations-health.api';

export function useSystemAdminIntegrationHealth() {
  const [circuits, setCircuits] = useState<CircuitBreakerMetrics[]>([]);
  const [healthSummary, setHealthSummary] = useState<Record<string, unknown>>({});
  const [loading, setLoading] = useState<boolean>(true);
  const [actingKey, setActingKey] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [cbList, summary] = await Promise.all([
        systemAdminIntegrationsHealthApi.getCircuitBreakers(),
        systemAdminIntegrationsHealthApi.getHealthSummary(),
      ]);
      setCircuits(cbList);
      setHealthSummary(summary);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load resilience metrics');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const tripCircuit = async (key: string) => {
    setActingKey(key);
    try {
      const ok = await systemAdminIntegrationsHealthApi.tripCircuitBreaker(key);
      if (ok) await loadData();
      return ok;
    } finally {
      setActingKey(null);
    }
  };

  const resetCircuit = async (key: string) => {
    setActingKey(key);
    try {
      const ok = await systemAdminIntegrationsHealthApi.resetCircuitBreaker(key);
      if (ok) await loadData();
      return ok;
    } finally {
      setActingKey(null);
    }
  };

  return {
    circuits,
    healthSummary,
    loading,
    actingKey,
    error,
    refresh: loadData,
    tripCircuit,
    resetCircuit,
  };
}
