import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import {
  CreatePlanBuilderRequest,
  PlanBuilderSummary,
  PlanComparisonResult,
  PlanConfiguration,
  PlanConfigurationReview,
  PlanFeatureConfigItem,
  PlanStatusType,
} from '../types/system-admin-plan-builder.types';

const BASE = '/api/super-admin/subscription/plan-builder';
export type CreatePlanPayload = CreatePlanBuilderRequest;

async function unwrap<T>(res: Response | null, fallbackMsg: string): Promise<T> {
  if (!res) throw new Error(fallbackMsg);
  const body = (await res.json().catch(() => null)) as { data?: T; message?: string; success?: boolean } | null;
  if (!res.ok || body?.success === false) {
    throw new Error(body?.message || `${fallbackMsg} (HTTP ${res.status})`);
  }
  return (body?.data ?? body) as T;
}

export const systemAdminPlanBuilderApi = {
  async getManageablePlans(audience?: string): Promise<PlanBuilderSummary[]> {
    const headers = await ensureAdminAuthHeaders();
    const q = audience ? `?audience=${encodeURIComponent(audience)}` : '';
    const res = await adminFetch(`${BASE}/plans${q}`, headers);
    const data = await unwrap<PlanBuilderSummary[]>(res, 'Failed to load plans');
    return Array.isArray(data) ? data : [];
  },

  async getPlanConfiguration(planId: number): Promise<PlanConfiguration> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`${BASE}/plans/${planId}`, headers);
    return unwrap<PlanConfiguration>(res, 'Failed to load plan configuration');
  },

  async reviewConfiguration(planId: number, version: number, features: PlanFeatureConfigItem[]): Promise<PlanConfigurationReview> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`${BASE}/plans/${planId}/review`, headers, {
      method: 'POST',
      body: JSON.stringify({ planId, version, features }),
    });
    return unwrap<PlanConfigurationReview>(res, 'Failed to review plan changes');
  },

  async saveConfiguration(planId: number, version: number, features: PlanFeatureConfigItem[]): Promise<PlanConfiguration> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`${BASE}/plans/${planId}`, headers, {
      method: 'PUT',
      body: JSON.stringify({ planId, version, features }),
    });
    return unwrap<PlanConfiguration>(res, 'Failed to save plan configuration');
  },

  async comparePlans(planIdA: number, planIdB: number): Promise<PlanComparisonResult> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`${BASE}/compare?planIdA=${planIdA}&planIdB=${planIdB}`, headers);
    return unwrap<PlanComparisonResult>(res, 'Failed to compare plans');
  },

  async createPlan(payload: CreatePlanBuilderRequest): Promise<PlanBuilderSummary> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`${BASE}/plans`, headers, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    return unwrap<PlanBuilderSummary>(res, 'Failed to create plan');
  },

  async updatePlanStatus(planId: number, status: PlanStatusType): Promise<PlanBuilderSummary> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`${BASE}/plans/${planId}/status?status=${encodeURIComponent(status)}`, headers, {
      method: 'PATCH',
    });
    return unwrap<PlanBuilderSummary>(res, 'Failed to update plan status');
  },

  async deletePlan(planId: number): Promise<void> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`${BASE}/plans/${planId}`, headers, { method: 'DELETE' });
    await unwrap<unknown>(res, 'Failed to delete plan');
  },

  async getCatalogFeatures(audience?: string): Promise<PlanFeatureConfigItem[]> {
    const headers = await ensureAdminAuthHeaders();
    const endpoints = [
      '/api/v1/superadmin/subscription/catalog',
      '/api/super-admin/subscription/catalog/features',
      '/api/v1/subscription/catalog/features',
    ];
    let rawList: PlanFeatureConfigItem[] = [];
    for (const url of endpoints) {
      try {
        const res = await adminFetch(url, headers);
        if (res?.ok) {
          const body = (await res.json().catch(() => null)) as { data?: PlanFeatureConfigItem[] } | PlanFeatureConfigItem[] | null;
          const candidate = Array.isArray(body) ? body : body?.data;
          if (Array.isArray(candidate) && candidate.length > 0) {
            rawList = candidate;
            break;
          }
        }
      } catch {
        // try next endpoint
      }
    }
    const allowed = audience === 'COMPANY'
      ? new Set(['COMPANY', 'EMPLOYER', 'ALL'])
      : audience === 'INDIVIDUAL_USER'
        ? new Set(['INDIVIDUAL_USER', 'USER', 'CANDIDATE', 'ALL'])
        : null;
    const filtered = rawList.filter((f) => !allowed || allowed.has(String(f.audience || 'ALL').toUpperCase()));
    let finalItems = filtered.length > 0 ? filtered : rawList;
    if (finalItems.length === 0) {
      try {
        const plans = await systemAdminPlanBuilderApi.getManageablePlans(audience);
        if (plans.length > 0) {
          const cfg = await systemAdminPlanBuilderApi.getPlanConfiguration(plans[0].id);
          if (Array.isArray(cfg.features)) finalItems = cfg.features;
        }
      } catch {
        // ignore fallback error
      }
    }
    return finalItems.map((f) => ({
      ...f,
      enabled: Boolean(f.isMandatory),
      numericLimit: f.numericLimit ?? null,
      isUnlimited: Boolean(f.isUnlimited),
    }));
  },
};
