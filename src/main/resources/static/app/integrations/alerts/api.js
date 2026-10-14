/**
 * HirrApp — Enterprise Integration Platform
 * Module 26: Integration Alerts & Notifications API Client
 */
(() => {
    'use strict';

    const getAuthToken = () => {
        return localStorage.getItem('hyrr_access_token') ||
            localStorage.getItem('auth_token') ||
            localStorage.getItem('token') ||
            localStorage.getItem('careertrack_token');
    };

    const BASE_URL = '/api/v1/integrations/alerts';

    async function request(path, options = {}) {
        const headers = {
            'Content-Type': 'application/json',
            ...(options.headers || {})
        };
        const token = getAuthToken();
        if (token) {
            headers.Authorization = `Bearer ${token}`;
        }

        const response = await fetch(`${BASE_URL}${path}`, {
            ...options,
            headers
        });

        if (response.status === 401 || response.status === 403) {
            throw new Error('Authentication required or permission denied. Please log in.');
        }

        if (!response.ok) {
            const errorBody = await response.json().catch(() => ({}));
            throw new Error(errorBody.message || `Request failed with HTTP ${response.status}`);
        }

        const body = await response.json().catch(() => ({}));
        return body.data !== undefined ? body.data : body;
    }

    window.AlertsApi = {
        async getMetrics() {
            return request('/metrics');
        },

        async searchAlerts({ status = '', severity = '', componentType = '', from = '', to = '', page = 0, size = 20 } = {}) {
            const params = new URLSearchParams();
            if (status) params.append('status', status);
            if (severity) params.append('severity', severity);
            if (componentType) params.append('componentType', componentType);
            if (from) params.append('from', from);
            if (to) params.append('to', to);
            params.append('page', page);
            params.append('size', size);

            return request(`?${params.toString()}`);
        },

        async getAlertDetail(id) {
            return request(`/${id}`);
        },

        async acknowledgeAlert(id, notes) {
            return request(`/${id}/acknowledge`, {
                method: 'POST',
                body: JSON.stringify({ notes })
            });
        },

        async resolveAlert(id, resolutionNotes) {
            return request(`/${id}/resolve`, {
                method: 'POST',
                body: JSON.stringify({ resolutionNotes })
            });
        },

        async getRules() {
            return request('/rules');
        },

        async createRule(payload) {
            return request('/rules', {
                method: 'POST',
                body: JSON.stringify(payload)
            });
        },

        async updateRule(ruleId, payload) {
            return request(`/rules/${ruleId}`, {
                method: 'PUT',
                body: JSON.stringify(payload)
            });
        },

        async toggleRule(ruleId) {
            return request(`/rules/${ruleId}/toggle`, {
                method: 'PATCH'
            });
        },

        async deleteRule(ruleId) {
            return request(`/rules/${ruleId}`, {
                method: 'DELETE'
            });
        },

        async triggerEvaluation() {
            return request('/evaluate', {
                method: 'POST'
            });
        },

        async getNotificationLogs({ page = 0, size = 20 } = {}) {
            const params = new URLSearchParams();
            params.append('page', page);
            params.append('size', size);
            return request(`/notifications?${params.toString()}`);
        }
    };
})();
