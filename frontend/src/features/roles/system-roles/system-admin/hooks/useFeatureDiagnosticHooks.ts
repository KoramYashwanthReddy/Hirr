import { useState, useEffect, useCallback } from 'react';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';
import type {
  DiagnosticEvaluationRequest, FeatureEvaluationResult, FeatureAuditItem,
  FeatureAnalyticsSummary, EvaluationTimeSeriesPoint, FeatureFlagItem, EnvironmentItem,
} from '../types/system-admin-features.types';
import type {
  FeatureAuditStats, FeatureAnalyticsHealth, TopFeatureMetric,
  EvaluationEventItem, DependencyFailureAnalytics, EvaluationErrorAnalytics,
} from '../types/system-admin-features-diag.types';

const HOURS_MAP: Record<string, number> = { '1h': 1, '24h': 24, '7d': 168, '30d': 720 };

export const useFeatureEvaluator = () => {
  const [result, setResult] = useState<FeatureEvaluationResult | null>(null);
  const [evaluating, setEvaluating] = useState(false);
  const [features, setFeatures] = useState<FeatureFlagItem[]>([]);
  const [environments, setEnvironments] = useState<EnvironmentItem[]>([]);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    Promise.all([
      systemAdminFeaturesApi.getFeatures({ size: 100 }),
      systemAdminFeaturesApi.getEnvironments(),
    ]).then(([fRes, envRes]) => {
      setFeatures(fRes.content);
      setEnvironments(envRes);
    }).catch(() => {});
  }, []);

  const evaluate = async (req: DiagnosticEvaluationRequest) => {
    setEvaluating(true);
    setError(null);
    try {
      const res = await systemAdminFeaturesApi.evaluateDiagnostic(req);
      setResult(res);
      return res;
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Evaluation execution failed.');
      return null;
    } finally {
      setEvaluating(false);
    }
  };

  return { result, evaluating, features, environments, error, evaluate, clearResult: () => setResult(null) };
};

export const useFeatureAudit = () => {
  const [auditLogs, setAuditLogs] = useState<FeatureAuditItem[]>([]);
  const [stats, setStats] = useState<FeatureAuditStats | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('ALL');
  const [outcome, setOutcome] = useState('ALL');
  const [resourceType, setResourceType] = useState('ALL');
  const [securityOnly, setSecurityOnly] = useState(false);
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, statsRes] = await Promise.all([
        systemAdminFeaturesApi.getAuditLogs({ page, size: 15, search, category, outcome, resourceType, securityOnly }),
        systemAdminFeaturesApi.getAuditStats(),
      ]);
      setAuditLogs(res.content);
      setTotal(res.totalElements);
      setStats(statsRes);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load feature flag audit logs.');
    } finally {
      setLoading(false);
    }
  }, [page, search, category, outcome, resourceType, securityOnly]);

  useEffect(() => { load(); }, [load]);

  return {
    auditLogs, stats, loading, error,
    search, setSearch: (v: string) => { setSearch(v); setPage(0); },
    category, setCategory: (v: string) => { setCategory(v); setPage(0); },
    outcome, setOutcome: (v: string) => { setOutcome(v); setPage(0); },
    resourceType, setResourceType: (v: string) => { setResourceType(v); setPage(0); },
    securityOnly, setSecurityOnly: (v: boolean) => { setSecurityOnly(v); setPage(0); },
    page, setPage, total, refresh: load,
  };
};

export const useFeatureAnalytics = () => {
  const [summary, setSummary] = useState<FeatureAnalyticsSummary | null>(null);
  const [timeseries, setTimeseries] = useState<EvaluationTimeSeriesPoint[]>([]);
  const [health, setHealth] = useState<FeatureAnalyticsHealth | null>(null);
  const [topFeatures, setTopFeatures] = useState<TopFeatureMetric[]>([]);
  const [depFailures, setDepFailures] = useState<DependencyFailureAnalytics | null>(null);
  const [errorAnalytics, setErrorAnalytics] = useState<EvaluationErrorAnalytics | null>(null);
  const [recentEvents, setRecentEvents] = useState<EvaluationEventItem[]>([]);
  const [environments, setEnvironments] = useState<EnvironmentItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [environmentKey, setEnvironmentKey] = useState('ALL');
  const [timeRange, setTimeRange] = useState<'1h' | '24h' | '7d' | '30d'>('24h');

  useEffect(() => {
    systemAdminFeaturesApi.getEnvironments().then(setEnvironments).catch(() => {});
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    const hours = HOURS_MAP[timeRange] ?? 24;
    const start = new Date(Date.now() - hours * 3600 * 1000).toISOString();
    try {
      const [sumRes, timeRes, healthRes, topRes, depRes, errRes, evtRes] = await Promise.all([
        systemAdminFeaturesApi.getAnalyticsSummary(environmentKey, start),
        systemAdminFeaturesApi.getTimeSeries(environmentKey, start),
        systemAdminFeaturesApi.getAnalyticsHealth(),
        systemAdminFeaturesApi.getTopFeatures(environmentKey, start),
        systemAdminFeaturesApi.getDependencyFailures(environmentKey, start),
        systemAdminFeaturesApi.getErrorAnalytics(environmentKey, start),
        systemAdminFeaturesApi.getRecentEvaluationEvents(environmentKey),
      ]);
      setSummary(sumRes);
      setTimeseries(timeRes);
      setHealth(healthRes);
      setTopFeatures(topRes);
      setDepFailures(depRes);
      setErrorAnalytics(errRes);
      setRecentEvents(evtRes);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load feature flag telemetry.');
    } finally {
      setLoading(false);
    }
  }, [environmentKey, timeRange]);

  useEffect(() => { load(); }, [load]);

  return {
    summary, timeseries, health, topFeatures, depFailures, errorAnalytics, recentEvents,
    environments, loading, error, environmentKey, setEnvironmentKey, timeRange, setTimeRange, refresh: load,
  };
};
