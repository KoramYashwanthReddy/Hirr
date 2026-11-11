/**
 * HirrApp Module 20: Self-Referral Detection & Identity Validation API Client
 */
(function (root, factory) {
    if (typeof define === 'function' && define.amd) {
        define([], factory);
    } else if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.referralIdentityApi = factory();
    }
}(typeof self !== 'undefined' ? self : this, function () {
    'use strict';

    const BASE_URL = '/api/v1/referrals';
    const ADMIN_URL = '/api/v1/admin/referral-identity';

    async function request(url, options = {}) {
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(options.headers || {})
        };

        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }

        const config = {
            ...options,
            headers
        };

        const response = await fetch(url, config);

        if (!response.ok) {
            let errorBody = {};
            try {
                errorBody = await response.json();
            } catch (_) {
                // non-JSON error
            }
            const message = errorBody.message || `Request failed with status ${response.status}`;
            const error = new Error(message);
            error.status = response.status;
            error.details = errorBody;
            throw error;
        }

        const json = await response.json();
        return json.data !== undefined ? json.data : json;
    }

    return {
        /**
         * Trigger identity relationship evaluation for a referral.
         */
        async evaluateIdentityRelationship(referralId, payload = {}, companyId = null) {
            let url = `${BASE_URL}/${encodeURIComponent(referralId)}/identity-evaluations`;
            if (companyId) {
                url += `?companyId=${encodeURIComponent(companyId)}`;
            }
            return request(url, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Fetch the latest identity evaluation for a referral.
         */
        async getLatestEvaluation(referralId, companyId = null) {
            let url = `${BASE_URL}/${encodeURIComponent(referralId)}/identity-evaluation`;
            if (companyId) {
                url += `?companyId=${encodeURIComponent(companyId)}`;
            }
            return request(url, { method: 'GET' });
        },

        /**
         * Fetch paginated identity findings for a referral.
         */
        async getIdentityFindings(referralId, companyId = null, page = 0, size = 10) {
            let url = `${BASE_URL}/${encodeURIComponent(referralId)}/identity-findings?page=${page}&size=${size}`;
            if (companyId) {
                url += `&companyId=${encodeURIComponent(companyId)}`;
            }
            return request(url, { method: 'GET' });
        },

        /**
         * Admin query of identity findings with optional filters.
         */
        async getAdminIdentityFindings(companyId = null, relationshipType = null, page = 0, size = 20) {
            const params = new URLSearchParams({ page: String(page), size: String(size) });
            if (companyId) params.append('companyId', String(companyId));
            if (relationshipType) params.append('relationshipType', String(relationshipType));

            return request(`${ADMIN_URL}/findings?${params.toString()}`, { method: 'GET' });
        },

        /**
         * Fetch company identity summary KPIs and relationship breakdown.
         */
        async getCompanyIdentitySummary(companyId = null) {
            let url = `${BASE_URL}/identity/summary`;
            if (companyId) {
                url += `?companyId=${encodeURIComponent(companyId)}`;
            }
            return request(url, { method: 'GET' });
        }
    };
}));

