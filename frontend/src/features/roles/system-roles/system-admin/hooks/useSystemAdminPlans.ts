import { useState, useEffect, useCallback } from 'react';
import { systemAdminPlansApi } from '../api/system-admin-plans.api';
import { systemAdminPlanBuilderApi } from '../api/system-admin-plan-builder.api';
import { PlanDefinition } from '../types/system-admin-billing.types';
import { PlanFeatureConfigItem } from '../types/system-admin-plan-builder.types';

export function useSystemAdminPlans() {
  const [plans, setPlans] = useState<PlanDefinition[]>([]);
  const [featuresByPlan, setFeaturesByPlan] = useState<Record<number, PlanFeatureConfigItem[]>>({});
  const [selectedPlan, setSelectedPlan] = useState<PlanDefinition | null>(null);
  const [audienceFilter, setAudienceFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const fetchPlans = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const list = await systemAdminPlansApi.getPlans();
      setPlans(list);
      const entries = await Promise.all(
        list.map((p) =>
          systemAdminPlanBuilderApi.getPlanConfiguration(p.id)
            .then((cfg) => [p.id, cfg.features.filter((f) => f.enabled)] as const)
            .catch(() => [p.id, [] as PlanFeatureConfigItem[]] as const),
        ),
      );
      setFeaturesByPlan(Object.fromEntries(entries));
    } catch (err: any) {
      setError(err?.message || 'Failed to load plan catalog');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchPlans();
  }, [fetchPlans]);

  const handleStatusChange = async (planId: number, newStatus: string) => {
    try {
      await systemAdminPlansApi.updatePlanStatus(planId, newStatus);
      setActionSuccess(`Plan status transitioned to ${newStatus}.`);
      await fetchPlans();
    } catch (err: any) {
      setError(err?.message || 'Failed to update plan status');
    }
  };

  const handleCreatePlan = async (planData: Partial<PlanDefinition>) => {
    try {
      await systemAdminPlansApi.createPlan(planData);
      setActionSuccess(`Plan ${planData.name} created successfully.`);
      await fetchPlans();
    } catch (err: any) {
      setError(err?.message || 'Failed to create plan');
    }
  };

  const handleDeletePlan = async (planId: number | string) => {
    try {
      await systemAdminPlansApi.deletePlan(planId);
      setActionSuccess('Plan permanently deleted.');
      await fetchPlans();
    } catch (err: any) {
      setError(err?.message || 'Failed to delete plan');
    }
  };

  const filteredPlans = plans.filter((p) => {
    if (audienceFilter === 'ALL') return true;
    return p.audience === audienceFilter;
  });

  return {
    plans: filteredPlans,
    allPlans: plans,
    featuresByPlan,
    selectedPlan,
    setSelectedPlan,
    audienceFilter,
    setAudienceFilter,
    loading,
    error,
    actionSuccess,
    clearActionSuccess: () => setActionSuccess(null),
    reload: fetchPlans,
    updatePlanStatus: handleStatusChange,
    createPlan: handleCreatePlan,
    deletePlan: handleDeletePlan,
  };
}
