import { useState, useEffect, useCallback } from 'react';
import { PlanDefinition, PlanComparisonData } from '../types/system-admin-billing.types';
import { systemAdminPlanBuilderApi, CreatePlanPayload } from '../api/system-admin-plan-builder.api';

export const useSystemAdminPlanBuilder = () => {
  const [plans, setPlans] = useState<PlanDefinition[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);
  const [comparison, setComparison] = useState<PlanComparisonData | null>(null);
  const [comparing, setComparing] = useState(false);

  const loadPlans = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await systemAdminPlanBuilderApi.getPlans();
      setPlans(data);
    } catch (err: any) {
      setError(err.message || 'Failed to fetch subscription plans');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadPlans();
  }, [loadPlans]);

  const handleCreatePlan = async (payload: CreatePlanPayload) => {
    setError(null);
    const res = await systemAdminPlanBuilderApi.createPlan(payload);
    if (res.success) {
      setActionSuccess(`Plan '${payload.name}' created successfully.`);
      await loadPlans();
      return true;
    }
    setError(res.error || 'Failed to create plan');
    return false;
  };

  const handleCompare = async (planIdA: number, planIdB: number) => {
    setComparing(true);
    try {
      const comp = await systemAdminPlanBuilderApi.comparePlans(planIdA, planIdB);
      setComparison(comp);
    } finally {
      setComparing(false);
    }
  };

  return {
    plans,
    loading,
    error,
    actionSuccess,
    clearSuccess: () => setActionSuccess(null),
    comparison,
    comparing,
    refreshPlans: loadPlans,
    createPlan: handleCreatePlan,
    comparePlans: handleCompare,
    clearComparison: () => setComparison(null),
  };
};
