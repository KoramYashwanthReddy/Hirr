/**
 * Module 49 — Payment Failure, Retry & Recovery Experience API Client
 * Enterprise-grade client communicating with /api/v1/billing/recovery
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

    const recoveryApi = {
        /**
         * Fetch active recovery summary for authenticated account
         */
        getActiveRecoverySummary: function(companyId) {
            const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
            return apiRequest(`/api/v1/billing/recovery/cases/active${query}`, {
                method: 'GET'
            });
        },

        /**
         * Fetch specific recovery case by ID
         */
        getCaseDetails: function(caseId) {
            return apiRequest(`/api/v1/billing/recovery/cases/${encodeURIComponent(caseId)}`, {
                method: 'GET'
            });
        },

        /**
         * Fetch chronological attempt history for recovery case
         */
        getRecoveryAttempts: function(caseId) {
            return apiRequest(`/api/v1/billing/recovery/cases/${encodeURIComponent(caseId)}/history`, {
                method: 'GET'
            });
        },

        /**
         * Execute customer-initiated retry for recovery case
         */
        retryPayment: function(caseId, payload) {
            return apiRequest(`/api/v1/billing/recovery/cases/${encodeURIComponent(caseId)}/retry`, {
                method: 'POST',
                body: payload ? JSON.stringify(payload) : undefined
            });
        },

        /**
         * Update payment method and retry recovery case
         */
        updatePaymentMethodAndRetry: function(caseId, payload) {
            return apiRequest(`/api/v1/billing/recovery/cases/${encodeURIComponent(caseId)}/payment-method`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Check authoritative status from payment provider without duplicate charge
         */
        checkRecoveryStatus: function(caseId) {
            return apiRequest(`/api/v1/billing/recovery/cases/${encodeURIComponent(caseId)}/check-status`, {
                method: 'POST'
            });
        },

        /**
         * Fetch available billing accounts for the authenticated user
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

    window.recoveryApi = recoveryApi;
})(window);
