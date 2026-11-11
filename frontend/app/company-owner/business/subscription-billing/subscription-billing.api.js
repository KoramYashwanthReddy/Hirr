// ==================================================
// COMPANY OWNER BUSINESS - SUBSCRIPTION & BILLING API
// Location: company-owner/business/subscription-billing/subscription-billing.api.js
// ==================================================

import { apiClient } from '/js/core/api.js';

export const subscriptionBillingApi = {
    /**
     * Get current active subscription details & plan tiers from authoritative lifecycle API
     */
    async getSubscription(companyId) {
        try {
            const url = companyId
                ? `/api/v1/billing/subscriptions/lifecycle/current?companyId=${encodeURIComponent(companyId)}`
                : `/api/v1/billing/subscriptions/lifecycle/current`;
            const res = await apiClient.get(url);
            return res?.data || res;
        } catch (e) {
            try {
                return await apiClient.get(`/api/company/${companyId}/subscription`);
            } catch (err) {
                return {
                    success: true,
                    data: null
                };
            }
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
            console.warn('[SubscriptionBillingApi] Failed to fetch plans from backend, checking fallback:', e);
        }

        try {
            const res2 = await fetch('/api/v1/billing/plans/available?audience=COMPANY');
            if (res2.ok) {
                const json2 = await res2.json();
                if (json2.data && json2.data.length > 0) {
                    return json2.data;
                }
            }
        } catch (e) {}

        return [];
    },

    /**
     * Preview organization plan change
     */
    async previewPlanChange(subscriptionId, targetPlanId, timing = 'IMMEDIATE') {
        return apiClient.post(`/api/v1/billing/subscriptions/${subscriptionId}/plan-change/preview`, {
            targetPlanId,
            timing
        });
    },

    /**
     * Confirm organization plan change
     */
    async confirmPlanChange(subscriptionId, targetPlanId, timing = 'IMMEDIATE') {
        const idempotencyKey = 'co-plan-' + Date.now() + '-' + Math.random().toString(36).substring(2, 8);
        return apiClient.post(`/api/v1/billing/subscriptions/${subscriptionId}/plan-change/confirm`, {
            targetPlanId,
            timing,
            idempotencyKey
        });
    },

    /**
     * Submit subscription cancellation request
     */
    async cancelSubscription(companyId, reason = 'Customer request', immediate = false) {
        return apiClient.post('/api/v1/billing/subscriptions/lifecycle/cancel', {
            companyId,
            reason,
            immediate
        });
    },

    /**
     * Reverse scheduled cancellation before period end
     */
    async reverseCancellation(companyId) {
        const url = companyId
            ? `/api/v1/billing/subscriptions/lifecycle/cancel/reverse?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/billing/subscriptions/lifecycle/cancel/reverse`;
        return apiClient.post(url, {});
    },

    /**
     * Retrieve subscription lifecycle audit history
     */
    async getSubscriptionHistory(companyId) {
        const url = companyId
            ? `/api/v1/billing/subscriptions/lifecycle/history?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/billing/subscriptions/lifecycle/history`;
        return apiClient.get(url);
    },

    /**
     * Module 66: List subscription plans eligible for Hirr Credits redemption for the company
     */
    async listCreditRedeemablePlans(companyId) {
        const url = companyId
            ? `/api/v1/credit-subscription-redemptions/plans?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/credit-subscription-redemptions/plans`;
        return apiClient.get(url);
    },

    /**
     * Module 66: Preview company subscription redemption using Hirr Credits
     */
    async previewCreditRedemption(companyId, planCode, operationType = 'NEW_SUBSCRIPTION') {
        return apiClient.post('/api/v1/credit-subscription-redemptions/preview', {
            companyId,
            planCode,
            operationType
        });
    },

    /**
     * Module 66: Redeem company subscription plan using Hirr Credits
     */
    async redeemPlanWithCredits(companyId, planCode, operationType = 'NEW_SUBSCRIPTION', pricingDecisionReference = null) {
        const idempotencyKey = 'co-cred-sub-' + Date.now() + '-' + Math.random().toString(36).substring(2, 9);
        return apiClient.post('/api/v1/credit-subscription-redemptions/redeem', {
            companyId,
            planCode,
            operationType,
            pricingDecisionReference,
            idempotencyKey
        });
    },

    /**
     * Module 66: Retrieve company subscription credit redemption history
     */
    async getCreditRedemptionHistory(companyId) {
        const url = companyId
            ? `/api/v1/credit-subscription-redemptions/history?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/credit-subscription-redemptions/history`;
        return apiClient.get(url);
    },

    /**
     * Module 67: List add-on plans eligible for Hirr Credits redemption for the company
     */
    async listCreditRedeemableAddons(companyId) {
        const url = companyId
            ? `/api/v1/credit-addon-redemptions/addons?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/credit-addon-redemptions/addons`;
        return apiClient.get(url);
    },

    /**
     * Module 67: Preview company add-on redemption using Hirr Credits
     */
    async previewAddonCreditRedemption(companyId, addonCode, quantity = 1) {
        return apiClient.post('/api/v1/credit-addon-redemptions/preview', {
            companyId,
            addonCode,
            quantity
        });
    },

    /**
     * Module 67: Redeem company add-on plan using Hirr Credits
     */
    async redeemAddonWithCredits(companyId, addonCode, quantity = 1, pricingDecisionReference = null) {
        const idempotencyKey = 'co-cred-addon-' + Date.now() + '-' + Math.random().toString(36).substring(2, 9);
        return apiClient.post('/api/v1/credit-addon-redemptions/redeem', {
            companyId,
            addonCode,
            quantity,
            pricingDecisionReference,
            idempotencyKey
        });
    },

    /**
     * Module 67: Retrieve company add-on credit redemption history
     */
    async getAddonCreditRedemptionHistory(companyId) {
        const url = companyId
            ? `/api/v1/credit-addon-redemptions/history?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/credit-addon-redemptions/history`;
        return apiClient.get(url);
    }
};
