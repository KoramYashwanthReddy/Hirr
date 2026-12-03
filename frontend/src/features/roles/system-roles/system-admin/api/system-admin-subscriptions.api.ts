import { ensureAdminAuthHeaders, adminFetch } from './system-admin.api';
import { SubscriptionLifecycleMetrics, SubscriptionItem } from '../types/system-admin-billing.types';
import { EMPTY_LIFECYCLE_METRICS } from '../data/system-admin-billing.data';

export const systemAdminSubscriptionsApi = {
  async getLifecycleMetrics(): Promise<SubscriptionLifecycleMetrics> {
    const headers = await ensureAdminAuthHeaders();
    try {
      const res = await adminFetch('/api/v1/system-roles/billing/lifecycle/metrics', headers);
      if (res?.ok) {
        const body = await res.json();
        const d = body.data || body;
        return {
          activeSubscriptions: Number(d.activeSubscriptions || 0),
          cancelScheduledSubscriptions: Number(d.cancelScheduledSubscriptions || 0),
          inGracePeriodSubscriptions: Number(d.inGracePeriodSubscriptions || 0),
          pastDueSubscriptions: Number(d.pastDueSubscriptions || 0),
          expiredSubscriptions: Number(d.expiredSubscriptions || 0),
          cancelledSubscriptions: Number(d.cancelledSubscriptions || 0),
          totalActiveOrAtRisk: Number(d.totalActiveOrAtRisk || 0),
        };
      }
    } catch {
      // fallback to empty state
    }
    return EMPTY_LIFECYCLE_METRICS;
  },

  async getSubscriptions(
    page = 0,
    size = 20,
    status?: string,
    audience?: string,
    search?: string
  ): Promise<{ content: SubscriptionItem[]; totalElements: number }> {
    const headers = await ensureAdminAuthHeaders();
    const params = new URLSearchParams({ page: String(page), size: String(size) });
    if (status && status !== 'ALL') params.append('status', status);
    if (audience && audience !== 'ALL') params.append('subscriberType', audience);
    if (search?.trim()) params.append('search', search.trim());

    try {
      const res = await adminFetch(`/api/v1/system-roles/billing/operations/subscriptions?${params.toString()}`, headers);
      if (res?.ok) {
        const body = await res.json();
        const data = body.data || body;
        const list = Array.isArray(data) ? data : data.content || [];
        return {
          content: list.map((item: any) => ({
            subscriptionId: item.subscriptionId || item.id,
            id: item.id || item.subscriptionId,
            status: item.status || 'ACTIVE',
            statusDescription: item.statusDescription || 'Subscription record',
            subscriberType: item.subscriberType || (item.companyId ? 'COMPANY' : 'INDIVIDUAL_USER'),
            cancelAtPeriodEnd: Boolean(item.cancelAtPeriodEnd),
            gracePeriodExpiresAt: item.gracePeriodExpiresAt,
            currentPeriodStart: item.currentPeriodStart || item.startDate,
            currentPeriodEnd: item.currentPeriodEnd || item.endDate,
            companyId: item.companyId,
            companyName: item.companyName || (item.companyId ? `Company #${item.companyId}` : undefined),
            userId: item.userId,
            userName: item.userName || (item.userId ? `User #${item.userId}` : undefined),
            userEmail: item.userEmail || item.customerEmail || '',
            planId: item.planId,
            planCode: item.planCode || '',
            planName: item.planName || '',
            billingInterval: item.billingInterval || item.interval || 'MONTHLY',
            amount: Number(item.amount || 0),
            currency: item.currency || 'INR',
            autoRenew: item.autoRenew !== false,
            isPaused: Boolean(item.isPaused),
            trialEndsAt: item.trialEndsAt,
          })),
          totalElements: data.totalElements ?? list.length,
        };
      }
    } catch {
      // Return empty state
    }

    return { content: [], totalElements: 0 };
  },

  async cancelSubscription(subId: number, immediate = false, reason = 'Administrative cancellation'): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/subscriptions/${subId}/cancel`, headers, {
      method: 'POST',
      body: JSON.stringify({ immediate, reason }),
    });
    return res?.json();
  },

  async pauseSubscription(subId: number, reason = 'Administrative hold'): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/subscriptions/${subId}/suspend`, headers, {
      method: 'POST',
      body: JSON.stringify({ reason }),
    });
    return res?.json();
  },

  async resumeSubscription(subId: number): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/subscriptions/${subId}/unsuspend`, headers, {
      method: 'POST',
    });
    return res?.json();
  },

  async extendGracePeriod(subId: number, additionalDays = 7, reason = 'Administrative extension'): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/lifecycle/subscriptions/${subId}/extend-grace-period`, headers, {
      method: 'POST',
      body: JSON.stringify({ additionalDays, reason }),
    });
    return res?.json();
  },

  async extendTrial(subId: number, additionalDays = 7): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/subscriptions/${subId}/extend-trial`, headers, {
      method: 'POST',
      body: JSON.stringify({ days: additionalDays }),
    });
    return res?.json();
  },

  async changeSubscriptionPlan(subId: number, planId: number, immediate = true): Promise<any> {
    const headers = await ensureAdminAuthHeaders();
    const res = await adminFetch(`/api/v1/system-roles/billing/subscriptions/${subId}/plan-change/execute`, headers, {
      method: 'POST',
      body: JSON.stringify({ planId, immediate }),
    });
    return res?.json();
  },
};
