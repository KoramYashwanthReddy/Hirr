/**
 * HirrApp Subscriptions, Payments & Entitlements Adapter
 * Module 34 — Frontend API Migration and Compatibility Layer
 *
 * Preserves:
 * - Free (₹1.00), Premium (₹5.00), and Pro (₹15.00) plan tiers
 * - Authoritative lifecycle endpoints (/api/v1/subscriptions/...)
 * - Strict non-idempotent mutation handling (no automatic retries on payment or plan changes)
 */

import { httpClient } from '../http-client.js';

export const billingAdapter = {
    /**
     * Preserved commercial plan definitions as reference constants.
     * Enforceable tier details are loaded authoritatively from the backend.
     */
    PLAN_TIERS: {
        FREE: { id: 1, name: 'Free Plan', priceInr: 1.00 },
        PREMIUM: { id: 2, name: 'Premium Plan', priceInr: 5.00 },
        PRO: { id: 3, name: 'Pro Plan', priceInr: 15.00 }
    },

    /**
     * Current active subscription overview
     * Route: GET /api/v1/subscriptions/current
     */
    async getCurrentSubscription(companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.get('/api/v1/subscriptions/current', { params });
    },

    /**
     * Complete lifecycle history
     * Route: GET /api/v1/subscriptions/history
     */
    async getSubscriptionHistory(companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.get('/api/v1/subscriptions/history', { params });
    },

    /**
     * Current quota usage summary
     * Route: GET /api/v1/subscriptions/usage
     */
    async getSubscriptionUsage(companyId = null) {
        const params = companyId ? { companyId } : {};
        return await httpClient.get('/api/v1/subscriptions/usage', { params });
    },

    /**
     * Authoritative available commercial plans
     */
    async getAvailablePlans() {
        try {
            return await httpClient.get('/api/v1/subscriptions/plans');
        } catch {
            return await httpClient.get('/api/super-admin/billing/plans');
        }
    },

    /**
     * Upgrade subscription plan.
     * CRITICAL: Not idempotent — no automatic retries allowed on failure.
     */
    async upgradePlan(payload = {}) {
        return await httpClient.post('/api/v1/subscriptions/upgrade', payload, {
            idempotent: false,
            retries: 0
        });
    },

    /**
     * Downgrade subscription plan.
     * CRITICAL: Not idempotent — no automatic retries allowed on failure.
     */
    async downgradePlan(payload = {}) {
        return await httpClient.post('/api/v1/subscriptions/downgrade', payload, {
            idempotent: false,
            retries: 0
        });
    },

    /**
     * Cancel subscription.
     * CRITICAL: Not idempotent — no automatic retries allowed on failure.
     */
    async cancelSubscription(payload = {}) {
        return await httpClient.post('/api/v1/subscriptions/cancel', payload, {
            idempotent: false,
            retries: 0
        });
    },

    /**
     * Invoices and transaction history
     */
    async getInvoices(companyId = null, page = 0, size = 20) {
        const params = { page, size };
        if (companyId) params.companyId = companyId;
        return await httpClient.get('/api/super-admin/billing/invoices', { params });
    }
};
