/**
 * Referral Performance Analytics API Client (Module 89)
 * Communicates with /api/v1/superadmin/referrals/analytics
 */
(function (global) {
    'use strict';

    function getAuthToken() {
        return localStorage.getItem('hyrr_access_token') ||
            localStorage.getItem('auth_token') ||
            localStorage.getItem('token') ||
            localStorage.getItem('hyrr_token');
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

        const url = `/api/v1/superadmin/referrals/analytics${endpoint}`;
        const response = await fetch(url, {
            ...options,
            headers
        });

        if (response.status === 401) {
            window.location.replace('/auth/login/');
            throw new Error('Session expired. Please log in again.');
        }

        if (!response.ok) {
            let errorMsg = `Request failed with status ${response.status}`;
            try {
                const errData = await response.json();
                if (errData.message) errorMsg = errData.message;
            } catch (e) {
                // Ignore parse error
            }
            throw new Error(errorMsg);
        }

        if (options.responseType === 'blob') {
            const blob = await response.blob();
            const contentDisposition = response.headers.get('Content-Disposition') || '';
            let fileName = 'analytics_export.csv';
            const match = contentDisposition.match(/filename="?([^";]+)"?/);
            if (match && match[1]) {
                fileName = match[1];
            }
            return { blob, fileName };
        }

        return await response.json();
    }

    function buildQuery(params) {
        const query = new URLSearchParams();
        if (!params) return '';
        Object.keys(params).forEach(key => {
            if (params[key] !== undefined && params[key] !== null && params[key] !== '') {
                query.append(key, params[key]);
            }
        });
        const str = query.toString();
        return str ? `?${str}` : '';
    }

    const ReferralAnalyticsApi = {
        getOverview: function (params) {
            return apiRequest(`/overview${buildQuery(params)}`);
        },

        getFunnel: function (params) {
            return apiRequest(`/funnel${buildQuery(params)}`);
        },

        getDistribution: function (params) {
            return apiRequest(`/distribution${buildQuery(params)}`);
        },

        getTrends: function (params) {
            return apiRequest(`/trends${buildQuery(params)}`);
        },

        getCampaigns: function (params) {
            return apiRequest(`/campaigns${buildQuery(params)}`);
        },

        getReferrers: function (params) {
            return apiRequest(`/referrers${buildQuery(params)}`);
        },

        getCredits: function (params) {
            return apiRequest(`/credits${buildQuery(params)}`);
        },

        exportReport: function (exportRequest) {
            return apiRequest('/export', {
                method: 'POST',
                body: JSON.stringify(exportRequest),
                responseType: 'blob'
            });
        }
    };

    global.ReferralAnalyticsApi = ReferralAnalyticsApi;
})(window);

