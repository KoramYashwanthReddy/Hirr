import { useState, useEffect, useCallback } from 'react';
import {
  AnalyticsOverview,
  ReadinessOverview,
  IntegrationFinding,
  RoleCapabilityMatrixItem,
  ApiDocumentation,
} from '../types/system-admin-integrations.types';
import { systemAdminIntegrationsInsightsApi } from '../api/system-admin-integrations-insights.api';

export function useSystemAdminIntegrationInsights() {
  const [analytics, setAnalytics] = useState<AnalyticsOverview | null>(null);
  const [readiness, setReadiness] = useState<ReadinessOverview | null>(null);
  const [findings, setFindings] = useState<IntegrationFinding[]>([]);
  const [matrix, setMatrix] = useState<RoleCapabilityMatrixItem[]>([]);
  const [apiDoc, setApiDoc] = useState<ApiDocumentation | null>(null);
  const [activeTopic, setActiveTopic] = useState<string>('overview');
  const [loading, setLoading] = useState<boolean>(true);
  const [auditing, setAuditing] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [an, rd, fd, mx, dc] = await Promise.all([
        systemAdminIntegrationsInsightsApi.getAnalyticsOverview(),
        systemAdminIntegrationsInsightsApi.getReadinessOverview(),
        systemAdminIntegrationsInsightsApi.getReadinessFindings(),
        systemAdminIntegrationsInsightsApi.getCapabilityMatrix(),
        systemAdminIntegrationsInsightsApi.getApiDocs(activeTopic),
      ]);
      setAnalytics(an);
      setReadiness(rd);
      setFindings(fd);
      setMatrix(mx);
      setApiDoc(dc);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load insights');
    } finally {
      setLoading(false);
    }
  }, [activeTopic]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const runAudit = async () => {
    setAuditing(true);
    try {
      const ok = await systemAdminIntegrationsInsightsApi.runReadinessAudit();
      if (ok) await loadData();
      return ok;
    } finally {
      setAuditing(false);
    }
  };

  return {
    analytics,
    readiness,
    findings,
    matrix,
    apiDoc,
    activeTopic,
    setActiveTopic,
    loading,
    auditing,
    error,
    refresh: loadData,
    runAudit,
  };
}
