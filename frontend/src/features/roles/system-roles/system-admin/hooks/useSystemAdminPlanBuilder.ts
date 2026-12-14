import { useCallback, useEffect, useMemo, useState } from 'react';
import { systemAdminPlanBuilderApi } from '../api/system-admin-plan-builder.api';
import { systemAdminPlanGovernanceApi } from '../api/system-admin-plan-governance.api';
import {
  CreatePlanBuilderRequest,
  PlanBuilderSummary,
  PlanConfiguration,
  PlanConfigurationReview,
  PlanFeatureConfigItem,
  PlanStatusType,
} from '../types/system-admin-plan-builder.types';

function countDirtyFeatures(orig: PlanFeatureConfigItem[], draft: PlanFeatureConfigItem[]): number {
  const map = new Map(orig.map((f) => [f.featureKey, f]));
  return draft.filter((d) => {
    const o = map.get(d.featureKey);
    if (!o) return true;
    return o.enabled !== d.enabled || o.numericLimit !== d.numericLimit || o.isUnlimited !== d.isUnlimited || (o.structuredConfigJson || '') !== (d.structuredConfigJson || '');
  }).length;
}

export const useSystemAdminPlanBuilder = (initialPlanId?: number | null) => {
  const [plans, setPlans] = useState<PlanBuilderSummary[]>([]);
  const [audienceFilter, setAudienceFilter] = useState<string>('');
  const [selectedConfig, setSelectedConfig] = useState<PlanConfiguration | null>(null);
  const [draftFeatures, setDraftFeatures] = useState<PlanFeatureConfigItem[]>([]);
  const [loadingPlans, setLoadingPlans] = useState(true);
  const [loadingConfig, setLoadingConfig] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [reviewData, setReviewData] = useState<PlanConfigurationReview | null>(null);

  const loadPlans = useCallback(async (aud = audienceFilter) => {
    setLoadingPlans(true);
    setError(null);
    try {
      const list = await systemAdminPlanBuilderApi.getManageablePlans(aud || undefined);
      setPlans(list);
      return list;
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load plans');
      return [];
    } finally {
      setLoadingPlans(false);
    }
  }, [audienceFilter]);

  const selectPlan = useCallback(async (planId: number) => {
    setLoadingConfig(true);
    setError(null);
    try {
      const cfg = await systemAdminPlanBuilderApi.getPlanConfiguration(planId);
      setSelectedConfig(cfg);
      setDraftFeatures(cfg.features.map((f) => ({ ...f })));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load plan configuration');
    } finally {
      setLoadingConfig(false);
    }
  }, []);

  useEffect(() => {
    void loadPlans().then((list) => {
      if (initialPlanId) void selectPlan(initialPlanId);
      else if (list.length > 0 && !selectedConfig) void selectPlan(list[0].id);
    });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [audienceFilter]);

  const dirtyCount = useMemo(
    () => (selectedConfig ? countDirtyFeatures(selectedConfig.features, draftFeatures) : 0),
    [selectedConfig, draftFeatures],
  );

  const updateFeature = (featureKey: string, patch: Partial<PlanFeatureConfigItem>) => {
    setDraftFeatures((prev) => prev.map((f) => (f.featureKey === featureKey ? { ...f, ...patch } : f)));
  };

  const batchToggleEligible = (featureKeys: string[], enabled: boolean) => {
    const keySet = new Set(featureKeys);
    setDraftFeatures((prev) => prev.map((f) => (keySet.has(f.featureKey) && !f.isMandatory ? { ...f, enabled } : f)));
  };

  const resetChanges = () => {
    if (selectedConfig) setDraftFeatures(selectedConfig.features.map((f) => ({ ...f })));
  };

  const openReview = async () => {
    if (!selectedConfig) return;
    setError(null);
    try {
      const review = await systemAdminPlanBuilderApi.reviewConfiguration(selectedConfig.planId, selectedConfig.version, draftFeatures);
      setReviewData(review);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to review changes');
    }
  };

  const commitSave = async () => {
    if (!selectedConfig) return;
    setSaving(true);
    setError(null);
    try {
      const saved = await systemAdminPlanBuilderApi.saveConfiguration(selectedConfig.planId, selectedConfig.version, draftFeatures);
      setSelectedConfig(saved);
      setDraftFeatures(saved.features.map((f) => ({ ...f })));
      setReviewData(null);
      setSuccess(`Plan "${saved.planName}" configuration saved.`);
      await loadPlans();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to save configuration');
    } finally {
      setSaving(false);
    }
  };

  const saveDraftVersion = async (notes: string) => {
    if (!selectedConfig) return;
    setSaving(true);
    try {
      await systemAdminPlanGovernanceApi.saveDraftVersion(selectedConfig.planId, selectedConfig.version, draftFeatures, notes);
      setSuccess('Draft version saved for governance review.');
      await selectPlan(selectedConfig.planId);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to save draft version');
    } finally {
      setSaving(false);
    }
  };

  const createPlan = async (payload: CreatePlanBuilderRequest, configuredFeatures?: PlanFeatureConfigItem[]) => {
    setSaving(true);
    setError(null);
    try {
      const created = await systemAdminPlanBuilderApi.createPlan(payload);
      if (configuredFeatures && configuredFeatures.length > 0) {
        await systemAdminPlanBuilderApi.saveConfiguration(created.id, created.version ?? 0, configuredFeatures);
      }
      setSuccess(`Subscription plan "${created.name}" created.`);
      await loadPlans();
      await selectPlan(created.id);
      return true;
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to create plan');
      return false;
    } finally {
      setSaving(false);
    }
  };

  const updateStatus = async (planId: number, status: PlanStatusType) => {
    try {
      await systemAdminPlanBuilderApi.updatePlanStatus(planId, status);
      setSuccess(`Plan status updated to ${status}.`);
      await loadPlans();
      if (selectedConfig?.planId === planId) await selectPlan(planId);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to update status');
    }
  };

  const deletePlan = async (planId: number) => {
    try {
      await systemAdminPlanBuilderApi.deletePlan(planId);
      setSuccess('Plan permanently deleted.');
      if (selectedConfig?.planId === planId) setSelectedConfig(null);
      await loadPlans();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to delete plan');
    }
  };

  return {
    plans, audienceFilter, setAudienceFilter, selectedConfig, draftFeatures,
    loadingPlans, loadingConfig, saving, error, success, reviewData, dirtyCount,
    clearMessages: () => { setError(null); setSuccess(null); },
    closeReview: () => setReviewData(null),
    selectPlan, updateFeature, batchToggleEligible, resetChanges,
    openReview, commitSave, saveDraftVersion, createPlan, updateStatus, deletePlan,
  };
};
