import { useState, useEffect, useCallback } from 'react';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';
import {
  TargetingRuleItem,
  FeatureScheduleItem,
  FeatureDependencyItem,
  FeatureFlagItem,
  EnvironmentItem,
} from '../types/system-admin-features.types';

export const useFeatureTargetingRules = () => {
  const [rules, setRules] = useState<TargetingRuleItem[]>([]);
  const [features, setFeatures] = useState<FeatureFlagItem[]>([]);
  const [environments, setEnvironments] = useState<EnvironmentItem[]>([]);
  const [selectedFeatureId, setSelectedFeatureId] = useState<number | null>(null);
  const [selectedEnvironmentId, setSelectedEnvironmentId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    Promise.all([
      systemAdminFeaturesApi.getFeatures({ size: 100 }),
      systemAdminFeaturesApi.getEnvironments(),
    ]).then(([fRes, envRes]) => {
      setFeatures(fRes.content);
      setEnvironments(envRes);
      if (fRes.content.length > 0) setSelectedFeatureId(fRes.content[0].id);
      if (envRes.length > 0) setSelectedEnvironmentId(envRes[0].id);
    }).catch((cause: unknown) => {
      setError(cause instanceof Error ? cause.message : 'Feature targeting options unavailable.');
      setLoading(false);
    });
  }, []);

  const load = useCallback(async () => {
    if (!selectedFeatureId || !selectedEnvironmentId) {
      setRules([]);
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const res = await systemAdminFeaturesApi.getTargetingRules(selectedFeatureId, selectedEnvironmentId);
      setRules(res);
    } catch {
      setError('Failed to load targeting rules.');
    } finally {
      setLoading(false);
    }
  }, [selectedFeatureId, selectedEnvironmentId]);

  useEffect(() => { load(); }, [load]);

  const archive = async (ruleId: number) => {
    try {
      const ok = await systemAdminFeaturesApi.archiveTargetingRule(ruleId);
      if (ok) await load();
      return ok;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Targeting rule archive failed.');
      return false;
    }
  };

  return {
    rules,
    features,
    environments,
    selectedFeatureId,
    setSelectedFeatureId,
    selectedEnvironmentId,
    setSelectedEnvironmentId,
    loading,
    error,
    refresh: load,
    archive,
  };
};

export const useFeatureSchedules = () => {
  const [schedules, setSchedules] = useState<FeatureScheduleItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [status, setStatus] = useState('ALL');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await systemAdminFeaturesApi.getSchedules({ status });
      setSchedules(res.content);
    } catch {
      setError('Failed to load feature schedules.');
    } finally {
      setLoading(false);
    }
  }, [status]);

  useEffect(() => { load(); }, [load]);

  const cancel = async (id: number, reason?: string) => {
    try {
      const ok = await systemAdminFeaturesApi.cancelSchedule(id, reason);
      if (ok) await load();
      return ok;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Schedule cancellation failed.');
      return false;
    }
  };

  return { schedules, loading, error, status, setStatus, refresh: load, cancel };
};

export const useFeatureDependencies = () => {
  const [dependencies, setDependencies] = useState<FeatureDependencyItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await systemAdminFeaturesApi.getDependencies();
      setDependencies(res);
    } catch {
      setError('Failed to load feature dependencies.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  return { dependencies, loading, error, refresh: load };
};
