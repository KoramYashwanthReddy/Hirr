/**
 * Module 85: Referral Emergency Control & Kill-Switch API Client
 * Enterprise Super Admin API Adapter
 */
(function (root, factory) {
    if (typeof define === 'function' && define.amd) {
        define([], factory);
    } else if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.KillSwitchApi = factory();
    }
}(typeof self !== 'undefined' ? self : this, function () {
    'use strict';

    const BASE_URL_V1 = '/api/v1/superadmin/referrals/kill-switch';
    const BASE_URL_FALLBACK = '/api/superadmin/referrals/kill-switch';

    function getAuthToken() {
        return localStorage.getItem('hyrr_access_token') ||
            localStorage.getItem('auth_token') ||
            localStorage.getItem('token') ||
            localStorage.getItem('hyrr_token') || '';
    }

    async function request(endpoint, options = {}) {
        const token = getAuthToken();
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {}),
            ...(options.headers || {})
        };

        const config = {
            ...options,
            headers
        };

        let response;
        try {
            response = await fetch(`${BASE_URL_V1}${endpoint}`, config);
            if (response.status === 404 && !endpoint.includes('/controls/')) {
                // Try fallback prefix if v1 route not found
                response = await fetch(`${BASE_URL_FALLBACK}${endpoint}`, config);
            }
        } catch (netErr) {
            console.warn('[KillSwitchApi] Primary request error, trying fallback route:', netErr);
            response = await fetch(`${BASE_URL_FALLBACK}${endpoint}`, config);
        }

        if (response.status === 401 || response.status === 403) {
            console.error('[KillSwitchApi] Unauthorized or forbidden access');
            if (response.status === 401) {
                window.location.replace('/auth/login/');
            }
            throw new Error('Access denied. Super Admin privileges required.');
        }

        const data = await response.json();
        if (!response.ok || data.success === false) {
            const errorMsg = data.message || `Request failed with status ${response.status}`;
            const err = new Error(errorMsg);
            err.status = response.status;
            err.payload = data;
            throw err;
        }

        return data.data !== undefined ? data.data : data;
    }

    return {
        getControlsSummary() {
            return request('/status');
        },

        getAllControls() {
            return request('/controls');
        },

        getControlDetail(controlId) {
            return request(`/controls/${encodeURIComponent(controlId)}`);
        },

        previewImpact(controlType, scope = 'GLOBAL', targetCampaignId = null) {
            const params = new URLSearchParams({
                controlType: controlType,
                scope: scope
            });
            if (targetCampaignId) {
                params.set('targetCampaignId', targetCampaignId);
            }
            return request(`/impact?${params.toString()}`);
        },

        activateControl(payload) {
            return request('/activate', {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        deactivateControl(controlId, payload) {
            return request(`/controls/${encodeURIComponent(controlId)}/deactivate`, {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        getAuditHistory(page = 0, size = 20) {
            return request(`/history?page=${page}&size=${size}`);
        }
    };
}));

