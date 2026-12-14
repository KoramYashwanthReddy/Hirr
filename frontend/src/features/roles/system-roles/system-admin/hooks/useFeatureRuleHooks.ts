import { useState, useEffect, useCallback } from 'react';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';
import type {
  TargetingRuleItem,
  FeatureFlagItem,
  EnvironmentItem,
} from '../types/system-admin-features.types';
import type { CreateTargetingRulePayload } from '../types/system-admin-features-extra.types';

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

  const create = async (payload: CreateTargetingRulePayload) => {
    if (!selectedFeatureId || !selectedEnvironmentId) return null;
    try {
      const res = await systemAdminFeaturesApi.createTargetingRule(selectedFeatureId, selectedEnvironmentId, payload);
      if (res) await load();
      return res;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Failed to create targeting rule.');
      return null;
    }
  };

  const update = async (ruleId: number, payload: Partial<CreateTargetingRulePayload>) => {
    try {
      const res = await systemAdminFeaturesApi.updateTargetingRule(ruleId, payload);
      if (res) await load();
      return res;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Failed to update targeting rule.');
      return null;
    }
  };

  const toggleStatus = async (ruleId: number, currentStatus: TargetingRuleItem['status']) => {
    const next = currentStatus === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
    try {
      await systemAdminFeaturesApi.updateTargetingRuleStatus(ruleId, next);
      await load();
      return true;
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Status update failed.');
      return false;
    }
  };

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
    rules, features, environments, selectedFeatureId, setSelectedFeatureId,
    selectedEnvironmentId, setSelectedEnvironmentId, loading, error,
    refresh: load, create, update, toggleStatus, archive,
  };
};
