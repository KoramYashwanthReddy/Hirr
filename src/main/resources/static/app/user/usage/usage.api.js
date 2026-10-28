/**
 * Module 50 — Subscription Usage, Entitlements & Quota Dashboard API Client
 * Enterprise-grade client communicating with /api/v1/billing/usage-dashboard and related endpoints
 */
(function(window) {
    'use strict';

    function getAuthToken() {
        return localStorage.getItem('hyrr_access_token') ||
               localStorage.getItem('auth_token') ||
               localStorage.getItem('token') || '';
    }

    async function apiRequest(endpoint, options = {}) {
        const token = getAuthToken();
        const headers = {
            'Content-Type': 'application/json',
            ...(options.headers || {})
        };

        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }

        const config = {
            ...options,
            headers
        };

        const response = await fetch(endpoint, config);

        if (response.status === 401) {
            window.location.replace('/auth/login/');
            throw new Error('Authentication expired. Please log in again.');
        }

        const data = await response.json().catch(() => null);

        if (!response.ok) {
            const errorMsg = data?.message || data?.error || `Request failed with status ${response.status}`;
            const err = new Error(errorMsg);
            err.status = response.status;
            err.data = data;
            throw err;
        }

        return data;
    }

    const usageApi = {
        /**
         * Fetch unified usage dashboard summary (subscription, quotas, features, seats, rollovers, overages, alerts)
         */
        getDashboardSummary: function(companyId, billingAccountId) {
            const params = new URLSearchParams();
            if (companyId) params.set('companyId', companyId);
            if (billingAccountId) params.set('billingAccountId', billingAccountId);
            const query = params.toString() ? `?${params.toString()}` : '';

            return apiRequest(`/api/v1/billing/usage-dashboard/summary${query}`, {
                method: 'GET'
            });
        },

        /**
         * Fetch historical usage trends across time range
         */
        getUsageTrends: function(companyId, billingAccountId, range) {
            const params = new URLSearchParams();
            if (companyId) params.set('companyId', companyId);
            if (billingAccountId) params.set('billingAccountId', billingAccountId);
            if (range) params.set('range', range);
            const query = params.toString() ? `?${params.toString()}` : '';

            return apiRequest(`/api/v1/billing/usage-dashboard/trends${query}`, {
                method: 'GET'
            });
        },

        /**
         * Fetch detailed catalog feature access list
         */
        getFeatureAccessList: function(companyId, billingAccountId) {
            const params = new URLSearchParams();
            if (companyId) params.set('companyId', companyId);
            if (billingAccountId) params.set('billingAccountId', billingAccountId);
            const query = params.toString() ? `?${params.toString()}` : '';

            return apiRequest(`/api/v1/billing/usage-dashboard/features${query}`, {
                method: 'GET'
            });
        },

        /**
         * Fetch available billing accounts for account switcher
         */
        getBillingAccountOptions: function() {
            return apiRequest('/api/v1/billing/account/options', {
                method: 'GET'
            }).catch(function() {
                return apiRequest('/api/v1/billing/accounts/options', {
                    method: 'GET'
                });
            });
        }
    };

    window.usageApi = usageApi;
})(window);
