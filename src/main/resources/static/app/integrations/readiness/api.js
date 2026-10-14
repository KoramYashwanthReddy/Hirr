/**
 * Integration Architecture & Readiness API Client (Module 01)
 */
export const IntegrationApi = {
    getBaseUrl() {
        return window.location.origin;
    },

    getAuthToken() {
        return localStorage.getItem('hyrr_access_token') ||
               localStorage.getItem('auth_token') ||
               localStorage.getItem('token') ||
               localStorage.getItem('careertrack_token') || '';
    },

    getHeaders() {
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        };
        const token = this.getAuthToken();
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        return headers;
    },

    async request(endpoint, options = {}) {
        const url = `${this.getBaseUrl()}${endpoint}`;
        const config = {
            ...options,
            headers: {
                ...this.getHeaders(),
                ...(options.headers || {})
            }
        };

        const response = await fetch(url, config);

        if (response.status === 401) {
            window.location.replace('/auth/login/');
            throw new Error('Authentication required');
        }

        const data = await response.json().catch(() => null);

        if (!response.ok) {
            const errorMsg = data?.message || `Request failed with status ${response.status}`;
            const err = new Error(errorMsg);
            err.status = response.status;
            err.data = data;
            throw err;
        }

        return data?.data ?? data;
    },

    async getOverview(companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        return this.request(`/api/v1/integrations/readiness/overview${query}`);
    },

    async getFindings(filters = {}) {
        const params = new URLSearchParams();
        if (filters.companyId) params.append('companyId', filters.companyId);
        if (filters.severity) params.append('severity', filters.severity);
        if (filters.category) params.append('category', filters.category);
        if (filters.scope) params.append('scope', filters.scope);
        const query = params.toString() ? `?${params.toString()}` : '';
        return this.request(`/api/v1/integrations/readiness/findings${query}`);
    },

    async getMatrix() {
        return this.request('/api/v1/integrations/readiness/matrix');
    },

    async getRoadmap() {
        return this.request('/api/v1/integrations/readiness/roadmap');
    },

    async executeAudit(companyId) {
        const query = companyId ? `?companyId=${encodeURIComponent(companyId)}` : '';
        return this.request(`/api/v1/integrations/readiness/audit${query}`, {
            method: 'POST'
        });
    }
};
