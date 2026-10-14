// ==================================================
// COMPANY OWNER BUSINESS - SUBSCRIPTION & BILLING API
// Location: company-owner/business/subscription-billing/subscription-billing.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const subscriptionBillingApi = {
    /**
     * Get current active subscription details & plan tiers
     */
    async getSubscription(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/subscription`, { method: 'GET' });
        } catch (e) {
            return {
                success: true,
                data: null
            };
        }
    },

    /**
     * Get all available subscription plans for organizations
     */
    async getAvailablePlans() {
        try {
            const res = await fetch('/api/v1/plans?audience=COMPANY');
            if (res.ok) {
                const json = await res.json();
                if (json.data && json.data.length > 0) {
                    return json.data;
                }
            }
        } catch (e) {
            console.warn('[SubscriptionBillingApi] Failed to fetch plans from backend, checking cache:', e);
        }

        try {
            const cached = localStorage.getItem('hyrr_subscription_plans');
            if (cached) {
                const parsed = JSON.parse(cached);
                const compPlans = parsed.filter(p => (p.audience === 'COMPANY' || p.planType === 'company'));
                if (compPlans.length > 0) return compPlans;
            }
        } catch (e) {}

        return [];
    },

    /**
     * Upgrade or change organization subscription tier
     */
    async upgradePlan(companyId, planId) {
        return await apiClient.request(`/api/company/${companyId}/subscription/upgrade`, {
            method: 'POST',
            body: { planId }
        });
    }
};
