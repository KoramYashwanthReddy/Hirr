/**
 * HYRR Super Admin - Targeting & Scope API Layer
 * File: targeting.api.js
 * Location: static/app/superadmin/targeting/
 */
window.TargetingAPI = (function() {
    const BASE_URL = '/api/super-admin';

    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        };
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        return headers;
    }

    async function handleResponse(res) {
        if (res.status === 401) {
            localStorage.removeItem('hyrr_access_token');
            localStorage.removeItem('auth_token');
            localStorage.removeItem('token');
            window.location.replace('/auth/login/');
            throw new Error('Authentication expired. Please log in again.');
        }

        const data = await res.json().catch(() => null);

        if (!res.ok) {
            let errorMsg = `Request failed (${res.status})`;
            if (data) {
                if (data.message) {
                    errorMsg = data.message;
                } else if (data.errors && typeof data.errors === 'object') {
                    errorMsg = Object.values(data.errors).join(', ');
                }
            }
            const error = new Error(errorMsg);
            error.status = res.status;
            error.data = data;
            throw error;
        }

        return data;
    }

    return {
        async fetchFeatureFlags() {
            const res = await fetch(`${BASE_URL}/features?page=0&size=100`, { method: 'GET', headers: getHeaders() });
            const result = await handleResponse(res);
            return result.data ? (result.data.content || result.data) : [];
        },

        async fetchActiveEnvironments() {
            const res = await fetch(`${BASE_URL}/environments/active`, { method: 'GET', headers: getHeaders() });
            const result = await handleResponse(res);
            return result.data || [];
        },

        async fetchTargetingRules(featureId, envId, params = {}) {
            const queryParams = new URLSearchParams();
            if (params.page !== undefined) queryParams.set('page', params.page);
            if (params.size !== undefined) queryParams.set('size', params.size);
            if (params.status && params.status !== 'ALL') queryParams.set('status', params.status);
            if (params.effect && params.effect !== 'ALL') queryParams.set('effect', params.effect);
            if (params.subjectType && params.subjectType !== 'ALL') queryParams.set('subjectType', params.subjectType);
            if (params.search) queryParams.set('search', params.search);

            const url = `${BASE_URL}/features/${featureId}/environments/${envId}/targeting-rules?${queryParams.toString()}`;
            const res = await fetch(url, { method: 'GET', headers: getHeaders() });
            const result = await handleResponse(res);
            return result.data;
        },

        async createTargetingRule(featureId, envId, ruleData) {
            const res = await fetch(`${BASE_URL}/features/${featureId}/environments/${envId}/targeting-rules`, {
                method: 'POST',
                headers: getHeaders(),
                body: JSON.stringify(ruleData)
            });
            const result = await handleResponse(res);
            return result.data;
        },

        async updateTargetingRule(ruleId, ruleData) {
            const res = await fetch(`${BASE_URL}/targeting-rules/${ruleId}`, {
                method: 'PUT',
                headers: getHeaders(),
                body: JSON.stringify(ruleData)
            });
            const result = await handleResponse(res);
            return result.data;
        },

        async updateRuleStatus(ruleId, status) {
            const res = await fetch(`${BASE_URL}/targeting-rules/${ruleId}/status`, {
                method: 'PATCH',
                headers: getHeaders(),
                body: JSON.stringify({ status })
            });
            const result = await handleResponse(res);
            return result.data;
        },

        async archiveRule(ruleId) {
            const res = await fetch(`${BASE_URL}/targeting-rules/${ruleId}/archive`, {
                method: 'POST',
                headers: getHeaders(),
                body: JSON.stringify({})
            });
            const result = await handleResponse(res);
            return result.data;
        },

        async previewTargeting(featureId, envId, previewData) {
            const res = await fetch(`${BASE_URL}/features/${featureId}/environments/${envId}/targeting-preview`, {
                method: 'POST',
                headers: getHeaders(),
                body: JSON.stringify(previewData)
            });
            const result = await handleResponse(res);
            return result.data;
        }
    };
})();
