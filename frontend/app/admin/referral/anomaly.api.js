/**
 * HirrApp Module 24: Device, Network & Behavioral Anomaly Detection API Client
 */
(function (root, factory) {
    if (typeof define === 'function' && define.amd) {
        define([], factory);
    } else if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.referralAnomalyApi = factory();
    }
}(typeof self !== 'undefined' ? self : this, function () {
    'use strict';

    const BASE_ANOMALY_URL = '/api/v1/referrals/anomalies';
    const BASE_ADMIN_URL = '/api/v1/admin/referral-anomalies';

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
         * Evaluate anomaly signals for a referral context
         */
        evaluateAnomaly: function (payload) {
            return request(`${BASE_ANOMALY_URL}/evaluate`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * List configured anomaly rules
         */
        getRules: function (params) {
            return request(`${BASE_ADMIN_URL}/rules${buildQueryString(params)}`);
        },

        /**
         * Get single anomaly rule by ID
         */
        getRuleById: function (id) {
            return request(`${BASE_ADMIN_URL}/rules/${id}`);
        },

        /**
         * Create a new anomaly rule
         */
        createRule: function (payload) {
            return request(`${BASE_ADMIN_URL}/rules`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Update an existing anomaly rule
         */
        updateRule: function (id, payload) {
            return request(`${BASE_ADMIN_URL}/rules/${id}`, {
                method: 'PUT',
                body: JSON.stringify(payload)
            });
        },

        /**
         * Toggle active status of an anomaly rule
         */
        toggleRuleStatus: function (id, enabled) {
            return request(`${BASE_ADMIN_URL}/rules/${id}/status?enabled=${enabled}`, {
                method: 'PATCH'
            });
        },

        /**
         * List explainable anomaly findings
         */
        getFindings: function (params) {
            return request(`${BASE_ADMIN_URL}/findings${buildQueryString(params)}`);
        },

        /**
         * Get single finding by ID
         */
        getFindingById: function (id) {
            return request(`${BASE_ADMIN_URL}/findings/${id}`);
        },

        /**
         * Mark an anomaly finding as reviewed
         */
        markFindingReviewed: function (id) {
            return request(`${BASE_ADMIN_URL}/findings/${id}/review`, {
                method: 'POST'
            });
        },

        /**
         * List context observations
         */
        getObservations: function (params) {
            return request(`${BASE_ADMIN_URL}/observations${buildQueryString(params)}`);
        },

        /**
         * Get aggregated anomaly metrics
         */
        getMetrics: function (params) {
            return request(`${BASE_ADMIN_URL}/metrics${buildQueryString(params)}`);
        }
    };
}));

