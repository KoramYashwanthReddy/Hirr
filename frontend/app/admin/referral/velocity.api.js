/**
 * HirrApp Module 23: Referral Velocity Limiting & Automated Abuse Prevention API Client
 */
(function (root, factory) {
    if (typeof define === 'function' && define.amd) {
        define([], factory);
    } else if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.referralVelocityApi = factory();
    }
}(typeof self !== 'undefined' ? self : this, function () {
    'use strict';

    const BASE_VELOCITY_URL = '/api/v1/referrals/velocity';
    const BASE_ADMIN_URL = '/api/v1/admin/referral-velocity';

    async function request(url, options = {}) {
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(options.headers || {})
        };

        const token = (typeof localStorage !== 'undefined' && localStorage.getItem('token')) ||
                      (typeof sessionStorage !== 'undefined' && sessionStorage.getItem('token'));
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
                // Non-JSON response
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

    function buildQueryString(params = {}) {
        const query = new URLSearchParams();
        for (const [key, val] of Object.entries(params)) {
            if (val !== undefined && val !== null && val !== '') {
                query.append(key, val);
            }
        }
        const qs = query.toString();
        return qs ? `?${qs}` : '';
    }

    return {
        /**
         * Check velocity limit atomically
         */
        checkVelocity: function (payload) {
            return request(`${BASE_VELOCITY_URL}/check`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * List configured velocity policies
         */
        getPolicies: function (params) {
            return request(`${BASE_ADMIN_URL}/policies${buildQueryString(params)}`);
        },

        /**
         * Get single policy by ID
         */
        getPolicyById: function (id) {
            return request(`${BASE_ADMIN_URL}/policies/${id}`);
        },

        /**
         * Create a new velocity policy
         */
        createPolicy: function (payload) {
            return request(`${BASE_ADMIN_URL}/policies`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Update an existing velocity policy
         */
        updatePolicy: function (id, payload) {
            return request(`${BASE_ADMIN_URL}/policies/${id}`, {
                method: 'PUT',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Toggle active status of a policy
         */
        togglePolicyStatus: function (id, active) {
            return request(`${BASE_ADMIN_URL}/policies/${id}/status?active=${active}`, {
                method: 'PATCH'
            });
        },

        /**
         * Get aggregated velocity metrics
         */
        getMetrics: function (params) {
            return request(`${BASE_ADMIN_URL}/metrics${buildQueryString(params)}`);
        },

        /**
         * Get telemetry and audit events
         */
        getEvents: function (params) {
            return request(`${BASE_ADMIN_URL}/events${buildQueryString(params)}`);
        },

        /**
         * List active or historical enforcements
         */
        getEnforcements: function (params) {
            return request(`${BASE_ADMIN_URL}/enforcements${buildQueryString(params)}`);
        },

        /**
         * Release a temporary lockout block
         */
        releaseEnforcement: function (id, payload) {
            return request(`${BASE_ADMIN_URL}/enforcements/${id}/release`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        }
    };
}));

