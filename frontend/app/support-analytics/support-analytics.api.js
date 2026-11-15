/**
 * HirrApp Module 96: Support Analytics & Operational Reporting API Client
 */
const BASE_URL = '/api/v1/support/analytics';

export const SupportAnalyticsApi = {

    async fetchJson(endpoint, params = {}) {
        const query = new URLSearchParams();
        Object.entries(params).forEach(([key, val]) => {
            if (val !== undefined && val !== null && val !== '') {
                query.append(key, val);
            }
        });
        const url = `${BASE_URL}${endpoint}${query.toString() ? '?' + query.toString() : ''}`;
        const response = await fetch(url, {
            headers: {
                'Accept': 'application/json',
                'X-Requested-With': 'XMLHttpRequest'
            }
        });
        if (!response.ok) {
            const errBody = await response.text();
            throw new Error(`API Error [${response.status}]: ${errBody || response.statusText}`);
        }
        return await response.json();
    },

    async getOverview(params = {}) {
        return this.fetchJson('/overview', params);
    },

    async getTicketTrends(params = {}) {
        return this.fetchJson('/ticket-trends', params);
    },

    async getBacklog(params = {}) {
        return this.fetchJson('/backlog', params);
    },

    async getResolution(params = {}) {
        return this.fetchJson('/resolution', params);
    },

    async getDistributions(params = {}) {
        return this.fetchJson('/distributions', params);
    },

    async getReports(params = {}) {
        return this.fetchJson('/reports/tickets', params);
    },

    async getMetricDefinitions() {
        return this.fetchJson('/metric-definitions');
    },

    async getMetadata(params = {}) {
        return this.fetchJson('/metadata', params);
    },

    async exportCsv(params = {}) {
        const query = new URLSearchParams();
        Object.entries(params).forEach(([key, val]) => {
            if (val !== undefined && val !== null && val !== '') {
                query.append(key, val);
            }
        });
        const url = `${BASE_URL}/export/csv${query.toString() ? '?' + query.toString() : ''}`;
        const response = await fetch(url, {
            headers: {
                'Accept': 'text/csv'
            }
        });
        if (!response.ok) {
            throw new Error(`Export CSV failed with status ${response.status}`);
        }
        const blob = await response.blob();
        const downloadUrl = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = downloadUrl;
        a.download = `support-operational-report-${new Date().toISOString().slice(0, 10)}.csv`;
        document.body.appendChild(a);
        a.click();
        window.URL.revokeObjectURL(downloadUrl);
        a.remove();
    }
};

