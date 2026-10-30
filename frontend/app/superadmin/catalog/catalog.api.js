/* Subscription Feature Catalog API Client */
const CatalogApi = {
    baseUrl: '/api/v1/superadmin/subscription/catalog',

    getHeaders() {
        const token = localStorage.getItem('token') || sessionStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    },

    async listFeatures(filters = {}) {
        const params = new URLSearchParams();
        if (filters.category) params.append('category', filters.category);
        if (filters.audience) params.append('audience', filters.audience);
        if (filters.classification) params.append('classification', filters.classification);
        if (filters.status) params.append('status', filters.status);
        if (filters.search) params.append('search', filters.search);

        const url = `${this.baseUrl}/features${params.toString() ? '?' + params.toString() : ''}`;
        const res = await fetch(url, { headers: this.getHeaders() });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to fetch features');
        return json.data || [];
    },

    async getFeature(featureKey) {
        const res = await fetch(`${this.baseUrl}/features/${encodeURIComponent(featureKey)}`, {
            headers: this.getHeaders()
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to fetch feature');
        return json.data;
    },

    async registerOrUpdateFeature(featureData) {
        const res = await fetch(`${this.baseUrl}/features`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(featureData)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to save feature');
        return json.data;
    },

    async updateStatus(featureKey, status) {
        const res = await fetch(`${this.baseUrl}/features/${encodeURIComponent(featureKey)}/status?status=${encodeURIComponent(status)}`, {
            method: 'PATCH',
            headers: this.getHeaders()
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to update status');
        return json.data;
    },

    async validateConfig(featureKey, configJson) {
        const res = await fetch(`${this.baseUrl}/validate-config`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify({ featureKey, configJson })
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Validation failed');
        return json.data;
    },

    async listMetrics() {
        const res = await fetch(`${this.baseUrl}/metrics`, { headers: this.getHeaders() });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to fetch metrics');
        return json.data || [];
    },

    async getDiagnostics() {
        const res = await fetch(`${this.baseUrl}/diagnostics`, { headers: this.getHeaders() });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to fetch diagnostics');
        return json.data;
    }
};

window.CatalogApi = CatalogApi;

