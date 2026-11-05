/**
 * HirrApp Super Admin - Observability API Client (Module 34)
 */
const ObservabilityApi = {
    getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        };
    },

    async fetchHealthSummary() {
        const res = await fetch('/api/v1/observability/health', { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async fetchMetricsSummary() {
        const res = await fetch('/api/v1/observability/metrics/summary', { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async fetchRecentTraces(params = {}) {
        const query = new URLSearchParams(params).toString();
        const url = `/api/v1/observability/traces/recent${query ? '?' + query : ''}`;
        const res = await fetch(url, { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async fetchActiveAlerts() {
        const res = await fetch('/api/v1/observability/alerts/active', { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async fetchAlertHistory() {
        const res = await fetch('/api/v1/observability/alerts/history', { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async testRedaction(text) {
        const res = await fetch('/api/v1/observability/redaction/test', {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ text })
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async evaluateMetric(metricName, value) {
        const res = await fetch('/api/v1/observability/alerts/evaluate', {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ metricName, value })
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    }
};

window.ObservabilityApi = ObservabilityApi;

