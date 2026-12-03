import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { PlanDefinition } from '../types/system-admin-billing.types';

export const systemAdminPlansApi = {
  async getPlans(): Promise<PlanDefinition[]> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/plans', headers);
      if (res?.ok) {
        const body = await res.json();
        const list = body.data || body;
        if (Array.isArray(list)) {
          return list.map((p: any) => ({
            id: p.id,
            name: p.name || 'Unnamed Plan',
            code: p.code || 'CODE',
            description: p.description || '',
            audience: p.audience || 'COMPANY',
            status: p.status || 'ACTIVE',
            billingInterval: p.billingInterval || p.interval || 'MONTHLY',
            currency: p.currency || 'INR',
            price: Number(p.price || 0),
            trialPeriodDays: Number(p.trialPeriodDays || 0),
            currentVersionNumber: p.currentVersionNumber || 1,
            features: p.features || [],
          }));
        }
      }
    } catch {
      // Return empty array
    }
    return [];
  },

  async createPlan(planData: Partial<PlanDefinition>): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch('/api/v1/system-roles/billing/plans', headers, {
      method: 'POST',
      body: JSON.stringify(planData),
    });
    return res?.json();
  },

  async updatePlanStatus(planId: number, status: string): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/plans/${planId}/status`, headers, {
      method: 'PATCH',
      body: JSON.stringify({ status }),
    });
    return res?.json();
  },

  async deletePlan(planId: number | string): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/plans/${planId}`, headers, {
      method: 'DELETE',
    });
    return res?.json();
  },
};
