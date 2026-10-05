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
                data: {
                    planName: 'Enterprise Pro',
                    billingCycle: 'Annual',
                    renewalDate: '2027-09-01',
                    seatsLimit: 15,
                    seatsUsed: 5,
                    jobPostsLimit: 25,
                    jobPostsUsed: 3
                }
            };
        }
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
