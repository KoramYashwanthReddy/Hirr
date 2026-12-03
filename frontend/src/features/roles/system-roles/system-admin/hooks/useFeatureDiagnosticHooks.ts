import { useState, useEffect, useCallback } from 'react';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';
import {
  DiagnosticEvaluationRequest,
  FeatureEvaluationResult,
  FeatureAuditItem,
  FeatureAnalyticsSummary,
  EvaluationTimeSeriesPoint,
  FeatureFlagItem,
  EnvironmentItem,
} from '../types/system-admin-features.types';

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
    } catch {
      setError('Evaluation execution failed.');
      return null;
    } finally {
      setEvaluating(false);
    }
  };

  return { result, evaluating, features, environments, error, evaluate, clearResult: () => setResult(null) };
};

export const useFeatureAudit = () => {
  const [auditLogs, setAuditLogs] = useState<FeatureAuditItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('ALL');
  const [outcome, setOutcome] = useState('ALL');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await systemAdminFeaturesApi.getAuditLogs({ search, category, outcome });
      setAuditLogs(res.content);
    } catch {
      setError('Failed to load feature flag audit logs.');
    } finally {
      setLoading(false);
    }
  }, [search, category, outcome]);

  useEffect(() => { load(); }, [load]);

  return { auditLogs, loading, error, search, setSearch, category, setCategory, outcome, setOutcome, refresh: load };
};

export const useFeatureAnalytics = () => {
  const [summary, setSummary] = useState<FeatureAnalyticsSummary | null>(null);
  const [timeseries, setTimeseries] = useState<EvaluationTimeSeriesPoint[]>([]);
  const [environments, setEnvironments] = useState<EnvironmentItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [environmentKey, setEnvironmentKey] = useState('ALL');

  useEffect(() => {
    systemAdminFeaturesApi.getEnvironments().then(setEnvironments).catch(() => {});
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [sumRes, timeRes] = await Promise.all([
        systemAdminFeaturesApi.getAnalyticsSummary(environmentKey),
        systemAdminFeaturesApi.getTimeSeries(environmentKey),
      ]);
      setSummary(sumRes);
      setTimeseries(timeRes);
    } catch {
      setError('Failed to load feature flag telemetry.');
    } finally {
      setLoading(false);
    }
  }, [environmentKey]);

  useEffect(() => { load(); }, [load]);

  return { summary, timeseries, environments, loading, error, environmentKey, setEnvironmentKey, refresh: load };
};
