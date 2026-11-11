/**
 * Dual-Control Governance & Privileged Action API Client (Module 90)
 * Communicates with /api/v1/superadmin/governance/dual-control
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

        const url = `/api/v1/superadmin/governance/dual-control${endpoint}`;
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

    const DualControlApi = {
        getOverview: function (params) {
            return apiRequest(`/overview${buildQuery(params)}`);
        },

        searchRequests: function (params) {
            return apiRequest(`/requests${buildQuery(params)}`);
        },

        getRequestDetail: function (requestReference) {
            return apiRequest(`/requests/${encodeURIComponent(requestReference)}`);
        },

        submitRequest: function (payload) {
            return apiRequest('/requests', {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        approveRequest: function (requestReference, decisionReason) {
            return apiRequest(`/requests/${encodeURIComponent(requestReference)}/approve`, {
                method: 'POST',
                body: JSON.stringify({ decision: 'APPROVE', decisionReason: decisionReason })
            });
        },

        rejectRequest: function (requestReference, decisionReason) {
            return apiRequest(`/requests/${encodeURIComponent(requestReference)}/reject`, {
                method: 'POST',
                body: JSON.stringify({ decision: 'REJECT', decisionReason: decisionReason })
            });
        },

        cancelRequest: function (requestReference, reason) {
            return apiRequest(`/requests/${encodeURIComponent(requestReference)}/cancel${buildQuery({ reason })}`, {
                method: 'POST'
            });
        },

        executeApprovedAction: function (requestReference) {
            return apiRequest(`/requests/${encodeURIComponent(requestReference)}/execute`, {
                method: 'POST'
            });
        }
    };

    global.DualControlApi = DualControlApi;
})(window);

