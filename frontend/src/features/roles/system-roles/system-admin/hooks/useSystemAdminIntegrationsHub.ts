import { useState, useEffect, useCallback } from 'react';
import {
  ApiIntegrationsOverviewData,
  SystemHealthData,
  IntegrationTestResult,
  IntegrationCardData,
} from '../types/system-admin-integrations.types';
import { systemAdminIntegrationsCoreApi } from '../api/system-admin-integrations-core.api';

export function useSystemAdminIntegrationsHub() {
  const [overview, setOverview] = useState<ApiIntegrationsOverviewData | null>(null);
  const [health, setHealth] = useState<SystemHealthData | null>(null);
  const [testResults, setTestResults] = useState<IntegrationTestResult[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [testingAll, setTestingAll] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ovData, healthData] = await Promise.all([
        systemAdminIntegrationsCoreApi.getOverview(),
        systemAdminIntegrationsCoreApi.getSystemHealth(),
      ]);
      setOverview(ovData);
      setHealth(healthData);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load integration data');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const testAll = async () => {
    setTestingAll(true);
    try {
      const results = await systemAdminIntegrationsCoreApi.testAll();
      setTestResults(results);
    } finally {
      setTestingAll(false);
    }
  };

  const testDatabase = async () => {
    const res = await systemAdminIntegrationsCoreApi.testDatabase();
    setTestResults(prev => [res, ...prev.filter(r => r.integrationKey !== 'DATABASE')]);
    return res;
  };

  const sendTestEmail = async (email: string) => {
    const res = await systemAdminIntegrationsCoreApi.sendTestEmail(email);
    setTestResults(prev => [res, ...prev.filter(r => r.integrationKey !== 'SMTP')]);
    return res;
  };

  const toggleGoogleOAuth = async (disconnect: boolean) => {
    const updated = await systemAdminIntegrationsCoreApi.toggleGoogleOAuth(disconnect);
    setOverview(prev => prev ? { ...prev, googleOAuth: updated } : null);
    return updated;
  };

  const regenerateApiKey = async () => {
    const updated = await systemAdminIntegrationsCoreApi.regenerateApiKey();
    setOverview(prev => prev ? { ...prev, restApi: updated } : null);
    return updated;
  };

  const updateConfig = async (endpoint: string, payload: Record<string, unknown>): Promise<IntegrationCardData> => {
    const updated = await systemAdminIntegrationsCoreApi.updateIntegration(endpoint, payload);
    await loadData();
    return updated;
  };

  return {
    overview,
    health,
    testResults,
    loading,
    testingAll,
    error,
    refresh: loadData,
    testAll,
    testDatabase,
    sendTestEmail,
    toggleGoogleOAuth,
    regenerateApiKey,
    updateConfig,
  };
}
