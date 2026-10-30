/**
 * HYRR Super Admin - Feature Analytics & Monitoring API Client
 * Location: static/app/superadmin/feature-analytics/analytics.api.js
 */
const AnalyticsApi = {
    baseUrl: '/api/super-admin/feature-analytics',

    getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('token') || localStorage.getItem('hyrr_token') || localStorage.getItem('auth_token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    },

    async handleResponse(response) {
        if (response.status === 401) {
            window.location.href = '/app/superadmin/login.html';
            throw new Error('Unauthorized');
        }
        const data = await response.json();
        if (!response.ok) {
            throw new Error(data.message || data.error || `HTTP ${response.status}: Request failed`);
        }
        return data.data !== undefined ? data.data : data;
    },

    async getSummary(params = {}) {
        const qs = new URLSearchParams();
        if (params.start) qs.append('start', params.start);
        if (params.end) qs.append('end', params.end);
        if (params.environmentKey && params.environmentKey !== 'ALL') qs.append('environmentKey', params.environmentKey);
        if (params.companyId) qs.append('companyId', params.companyId);

        const res = await fetch(`${this.baseUrl}/summary?${qs.toString()}`, {
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async getTimeSeries(params = {}) {
        const qs = new URLSearchParams();
        if (params.start) qs.append('start', params.start);
        if (params.end) qs.append('end', params.end);
        if (params.granularity) qs.append('granularity', params.granularity);
        if (params.featureKey) qs.append('featureKey', params.featureKey);
        if (params.environmentKey && params.environmentKey !== 'ALL') qs.append('environmentKey', params.environmentKey);
        if (params.companyId) qs.append('companyId', params.companyId);

        const res = await fetch(`${this.baseUrl}/timeseries?${qs.toString()}`, {
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async getFeatureAnalytics(featureId, params = {}) {
        const qs = new URLSearchParams();
        if (params.start) qs.append('start', params.start);
        if (params.end) qs.append('end', params.end);
        if (params.environmentKey && params.environmentKey !== 'ALL') qs.append('environmentKey', params.environmentKey);

        const res = await fetch(`${this.baseUrl}/features/${featureId}?${qs.toString()}`, {
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async getEnvironmentAnalytics(params = {}) {
        const qs = new URLSearchParams();
        if (params.start) qs.append('start', params.start);
        if (params.end) qs.append('end', params.end);

        const res = await fetch(`${this.baseUrl}/environments?${qs.toString()}`, {
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async getRolloutAnalytics(rolloutId, params = {}) {
        const qs = new URLSearchParams();
        if (params.start) qs.append('start', params.start);
        if (params.end) qs.append('end', params.end);

        const res = await fetch(`${this.baseUrl}/rollouts/${rolloutId}?${qs.toString()}`, {
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async getDependencyAnalytics(params = {}) {
        const qs = new URLSearchParams();
        if (params.start) qs.append('start', params.start);
        if (params.end) qs.append('end', params.end);
        if (params.environmentKey && params.environmentKey !== 'ALL') qs.append('environmentKey', params.environmentKey);

        const res = await fetch(`${this.baseUrl}/dependencies?${qs.toString()}`, {
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async getErrorAnalytics(params = {}) {
        const qs = new URLSearchParams();
        if (params.start) qs.append('start', params.start);
        if (params.end) qs.append('end', params.end);
        if (params.environmentKey && params.environmentKey !== 'ALL') qs.append('environmentKey', params.environmentKey);

        const res = await fetch(`${this.baseUrl}/errors?${qs.toString()}`, {
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async getTopFeatures(params = {}) {
        const qs = new URLSearchParams();
        if (params.start) qs.append('start', params.start);
        if (params.end) qs.append('end', params.end);
        if (params.environmentKey && params.environmentKey !== 'ALL') qs.append('environmentKey', params.environmentKey);
        if (params.limit) qs.append('limit', params.limit);

        const res = await fetch(`${this.baseUrl}/top-features?${qs.toString()}`, {
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async getRecentEvents(params = {}) {
        const qs = new URLSearchParams();
        if (params.featureKey) qs.append('featureKey', params.featureKey);
        if (params.environmentKey && params.environmentKey !== 'ALL') qs.append('environmentKey', params.environmentKey);
        if (params.outcome) qs.append('outcome', params.outcome);
        if (params.limit) qs.append('limit', params.limit);

        const res = await fetch(`${this.baseUrl}/events?${qs.toString()}`, {
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async getHealth() {
        const res = await fetch(`${this.baseUrl}/health`, {
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async fetchEnvironments() {
        const res = await fetch('/api/super-admin/environments', {
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    },

    async fetchFeatures() {
        const res = await fetch('/api/super-admin/features?size=100', {
            headers: this.getHeaders()
        });
        return this.handleResponse(res);
    }
};
