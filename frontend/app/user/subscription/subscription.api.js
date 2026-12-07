/**
 * HirrApp Subscription Management & Lifecycle API Client
 * Location: src/main/resources/static/app/user/subscription/subscription.api.js
 */

import { fetchWithAuth, apiClient } from '/js/core/api.js';

export const subscriptionApi = {

    /**
     * Retrieves current authoritative subscription lifecycle summary for individual or company account.
     */
    async getCurrentSubscription(companyId = null) {
        const url = companyId
            ? `/api/v1/billing/subscriptions/lifecycle/current?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/billing/subscriptions/lifecycle/current`;
        return apiClient.get(url);
    },

    /**
     * Retrieves available billing account options for the user (personal + company).
     */
    async getBillingAccountOptions() {
        return apiClient.get('/api/v1/billing/account/options');
    },

    /**
     * Retrieves chronological lifecycle event history.
     */
    async getLifecycleHistory(companyId = null) {
        const url = companyId
            ? `/api/v1/billing/subscriptions/lifecycle/history?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/billing/subscriptions/lifecycle/history`;
        return apiClient.get(url);
    },

    /**
     * Retrieves real-time entitlement capabilities and limit status.
     */
    async getEntitlements(billingAccountId = null, companyId = null) {
        const params = new URLSearchParams();
        if (billingAccountId) params.append('billingAccountId', billingAccountId);
        if (companyId) params.append('companyId', companyId);
        const query = params.toString() ? `?${params.toString()}` : '';
        return apiClient.get(`/api/v1/billing/entitlements/summary${query}`);
    },

    /**
     * Retrieves customer invoices.
     */
    async getInvoices(companyId = null) {
        const url = companyId
            ? `/api/v1/billing/customer/invoices?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/billing/customer/invoices`;
        return apiClient.get(url);
    },

    /**
     * Retrieves eligible plan alternatives for upgrade or downgrade.
     */
    async getEligiblePlans(subscriptionId) {
        return apiClient.get(`/api/v1/billing/subscriptions/${subscriptionId}/plan-change/eligible-plans`);
    },

    /**
     * Previews plan change with server-authoritative proration, timing, and net due calculation.
     */
    async previewPlanChange(subscriptionId, targetPlanId, timing = 'IMMEDIATE') {
        return apiClient.post(`/api/v1/billing/subscriptions/${subscriptionId}/plan-change/preview`, {
            targetPlanId,
            timing
        });
    },

    /**
     * Confirms and executes an upgrade, downgrade, or scheduled plan change.
     */
    async confirmPlanChange(subscriptionId, data) {
        return apiClient.post(`/api/v1/billing/subscriptions/${subscriptionId}/plan-change/confirm`, data);
    },

    /**
     * Retrieves pending scheduled plan change if one exists.
     */
    async getPendingPlanChange(subscriptionId) {
        return apiClient.get(`/api/v1/billing/subscriptions/${subscriptionId}/plan-change/pending`);
    },

    /**
     * Cancels pending scheduled plan change before it takes effect at renewal.
     */
    async cancelPendingPlanChange(subscriptionId) {
        return apiClient.delete(`/api/v1/billing/subscriptions/${subscriptionId}/plan-change/pending`);
    },

    /**
     * Previews authoritative cancellation policy, effective date, and consequence summary.
     */
    async previewCancellation(companyId = null) {
        const url = companyId
            ? `/api/v1/billing/subscriptions/lifecycle/cancel/preview?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/billing/subscriptions/lifecycle/cancel/preview`;
        return apiClient.get(url);
    },

    /**
     * Submits an authorized subscription cancellation request.
     */
    async cancelSubscription(companyId = null, reason = 'Customer request', feedback = '', immediate = false, idempotencyKey) {
        const body = {
            immediate,
            reason,
            feedback,
            companyId,
            idempotencyKey
        };
        return apiClient.request('/api/v1/billing/subscriptions/lifecycle/cancel', {
            method: 'POST',
            body,
            idempotencyKey,
            idempotent: true,
            retries: 2
        });
    },

    /**
     * Reverses a pending end-of-period scheduled cancellation.
     */
    async reverseCancellation(companyId = null) {
        const url = companyId
            ? `/api/v1/billing/subscriptions/lifecycle/cancel/reverse?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/billing/subscriptions/lifecycle/cancel/reverse`;
        return apiClient.post(url, {});
    },

    /**
     * Resumes or reactivates a subscription based on backend state.
     */
    async resumeSubscription(companyId = null) {
        const url = companyId
            ? `/api/v1/billing/subscriptions/lifecycle/resume?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/billing/subscriptions/lifecycle/resume`;
        return apiClient.post(url, {});
    },

    /**
     * Retrieves active payment recovery case for dunning / past due subscriptions.
     */
    async getActiveRecoveryCase() {
        return apiClient.get('/api/v1/billing/recovery/cases/active');
    },

    /**
     * Retries payment recovery attempt.
     */
    async retryRecoveryCase(caseId, paymentMethodToken = null) {
        return apiClient.post(`/api/v1/billing/recovery/cases/${caseId}/retry`, {
            paymentMethodToken
        });
    },

    /**
     * Retrieves current trial status.
     */
    async getCurrentTrialStatus() {
        return apiClient.get('/api/v1/billing/trials/current');
    },

    /**
     * Converts an active trial to paid subscription.
     */
    async convertTrial(planId, billingInterval = 'MONTHLY') {
        return apiClient.post('/api/v1/billing/trials/convert', {
            planId,
            billingInterval,
            immediateActivation: true
        });
    },

    // =========================================================================
    // Module 66 — Hirr Credits Subscription Plan Redemption & Activation
    // =========================================================================

    /**
     * Lists subscription plans and active plan versions eligible for Hirr Credits redemption.
     */
    async listCreditRedeemablePlans(companyId = null) {
        const url = companyId
            ? `/api/v1/credit-subscription-redemptions/plans?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/credit-subscription-redemptions/plans`;
        return apiClient.get(url);
    },

    /**
     * Previews a subscription plan redemption using Hirr Credits without deducting credits.
     */
    async previewCreditRedemption(payload) {
        return apiClient.post('/api/v1/credit-subscription-redemptions/preview', payload);
    },

    /**
     * Submits an idempotent Hirr Credits subscription plan redemption and activates entitlements.
     */
    async redeemPlanWithCredits(payload) {
        return apiClient.post('/api/v1/credit-subscription-redemptions/redeem', payload);
    },

    /**
     * Retrieves subscription credit redemption history for the personal or company account.
     */
    async getCreditRedemptionHistory(companyId = null) {
        const url = companyId
            ? `/api/v1/credit-subscription-redemptions/history?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/credit-subscription-redemptions/history`;
        return apiClient.get(url);
    },

    /**
     * Retries or recovers an interrupted subscription credit redemption by reference.
     */
    async retryCreditRedemption(redemptionReference) {
        return apiClient.post(`/api/v1/credit-subscription-redemptions/${encodeURIComponent(redemptionReference)}/retry`, {});
    },

    /**
     * Cancels an in-progress or reserved subscription credit redemption.
     */
    async cancelCreditRedemption(redemptionReference, reason = 'Cancelled by user') {
        return apiClient.post(
            `/api/v1/credit-subscription-redemptions/${encodeURIComponent(redemptionReference)}/cancel?reason=${encodeURIComponent(reason)}`,
            {}
        );
    },

    // =========================================================================
    // Module 67 — Hirr Credits Add-On Plan Redemption & Feature Entitlements
    // =========================================================================

    /**
     * Lists active add-on plans and feature packages eligible for Hirr Credits redemption.
     */
    async listCreditRedeemableAddons(companyId = null) {
        const url = companyId
            ? `/api/v1/credit-addon-redemptions/addons?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/credit-addon-redemptions/addons`;
        return apiClient.get(url);
    },

    /**
     * Previews an add-on plan redemption using Hirr Credits without deducting credits.
     */
    async previewAddonCreditRedemption(payload) {
        return apiClient.post('/api/v1/credit-addon-redemptions/preview', payload);
    },

    /**
     * Submits an idempotent Hirr Credits add-on redemption and activates entitlements.
     */
    async redeemAddonWithCredits(payload) {
        return apiClient.post('/api/v1/credit-addon-redemptions/redeem', payload);
    },

    /**
     * Retrieves add-on credit redemption history for the personal or company account.
     */
    async getAddonCreditRedemptionHistory(companyId = null) {
        const url = companyId
            ? `/api/v1/credit-addon-redemptions/history?companyId=${encodeURIComponent(companyId)}`
            : `/api/v1/credit-addon-redemptions/history`;
        return apiClient.get(url);
    },

    /**
     * Retries or recovers an interrupted add-on credit redemption by reference.
     */
    async retryAddonCreditRedemption(redemptionReference) {
        return apiClient.post(`/api/v1/credit-addon-redemptions/${encodeURIComponent(redemptionReference)}/retry`, {});
    },

    /**
     * Cancels an in-progress or reserved add-on credit redemption.
     */
    async cancelAddonCreditRedemption(redemptionReference, reason = 'Cancelled by user') {
        return apiClient.post(
            `/api/v1/credit-addon-redemptions/${encodeURIComponent(redemptionReference)}/cancel?reason=${encodeURIComponent(reason)}`,
            {}
        );
    }
};
