import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { PlanDefinition, PlanComparisonData } from '../types/system-admin-billing.types';

export interface CreatePlanPayload {
  code: string;
  name: string;
  description?: string;
  audience: 'COMPANY' | 'INDIVIDUAL_USER';
  billingInterval: 'MONTHLY' | 'ANNUAL' | 'QUARTERLY';
  price: number;
  currency: string;
  trialPeriodDays: number;
  features?: string[];
  quotas?: Record<string, number | boolean>;
}

export const systemAdminPlanBuilderApi = {
  async getPlans(audience?: string): Promise<PlanDefinition[]> {
    const headers = await ensureAdminAuthHeaders();
    const query = audience ? `?audience=${encodeURIComponent(audience)}` : '';
    try {
      const res = await adminFetch(`/api/v1/superadmin/subscription/plan-builder/plans${query}`, headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data || body;
        if (Array.isArray(list)) return list;
      }
    } catch {
      // Fallback to billing plans
      const fallbackRes = await adminFetch('/api/v1/system-roles/billing/plans', headers);
      if (fallbackRes?.ok) {
        const body = await fallbackRes.json();
        const list = body.data || body;
        if (Array.isArray(list)) return list;
      }
    }
    return [];
  },

  async createPlan(payload: CreatePlanPayload | Partial<PlanDefinition>): Promise<{ success: boolean; data?: any; error?: string }> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/superadmin/subscription/plan-builder/plans', headers, {
        method: 'POST',
        body: JSON.stringify(payload),
      });
      if (res?.ok) {
        const body = await res.json();
        return { success: true, data: body.data || body };
      }
      // If 404 or method issue, fallback to billing/plans
      const fb = await adminFetch('/api/v1/system-roles/billing/plans', headers, {
        method: 'POST',
        body: JSON.stringify(payload),
      });
      if (fb?.ok) {
        const fbBody = await fb.json();
        return { success: true, data: fbBody.data || fbBody };
      }
      return { success: false, error: 'Failed to create plan' };
    } catch (err: any) {
      return { success: false, error: err.message || 'Network error' };
    }
  },

  async comparePlans(planIdA: number, planIdB: number): Promise<PlanComparisonData | null> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(
        `/api/v1/superadmin/subscription/plan-builder/compare?planIdA=${planIdA}&planIdB=${planIdB}`,
        headers
      );
      if (res?.ok) {
        const body = await res.json();
        return body.data || body;
      }
    } catch {
      // return null
    }
    return null;
  },

  async updatePlanStatus(planId: number, status: string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(
        `/api/v1/superadmin/subscription/plan-builder/plans/${planId}/status?status=${encodeURIComponent(status)}`,
        headers,
        { method: 'PATCH' }
      );
      return res?.ok || false;
    } catch {
      return false;
    }
  },

  async deletePlan(planId: number | string): Promise<boolean> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch(
        `/api/v1/superadmin/subscription/plan-builder/plans/${encodeURIComponent(planId)}`,
        headers,
        { method: 'DELETE' }
      );
      return res?.ok || false;
    } catch {
      return false;
    }
  },
};
