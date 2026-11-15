/**
 * HirrApp Module 100: Executive Dashboards, Company-Level Reports & Auditable Data Exports
 * API Client
 */
const BASE_URL = '/api/v1/support/analytics/executive';

export const SupportExecutiveApi = {

    async fetchJson(endpoint, params = {}, options = {}) {
        const query = new URLSearchParams();
        Object.entries(params).forEach(([key, val]) => {
            if (val !== undefined && val !== null && val !== '') {
                if (Array.isArray(val)) {
                    val.forEach(item => query.append(key, item));
                } else {
                    query.append(key, val);
                }
            }
        });
        const url = `${BASE_URL}${endpoint}${query.toString() ? '?' + query.toString() : ''}`;
        const response = await fetch(url, {
            ...options,
            headers: {
                'Accept': 'application/json',
                'Content-Type': 'application/json',
                'X-Requested-With': 'XMLHttpRequest',
                ...(options.headers || {})
            }
        });
        if (!response.ok) {
            const err = await response.text();
            throw new Error(`Executive API Error [${response.status}]: ${err || response.statusText}`);
        }
        return await response.json();
    },

    async getOverview(params = {}) {
        return this.fetchJson('/overview', params);
    },

    async getCompanyHealth(params = {}) {
        return this.fetchJson('/company-health', params);
    },

    async getReports(params = {}) {
        return this.fetchJson('/reports', params);
    },

    async createExport(exportRequest) {
        return this.fetchJson('/exports', {}, {
            method: 'POST',
            body: JSON.stringify(exportRequest)
        });
    },

    async listExports() {
        return this.fetchJson('/exports');
    },

    async getExportStatus(exportId) {
        return this.fetchJson(`/exports/${encodeURIComponent(exportId)}`);
    },

    async downloadExport(exportId) {
        const url = `${BASE_URL}/exports/${encodeURIComponent(exportId)}/download`;
        const response = await fetch(url, {
            headers: {
                'X-Requested-With': 'XMLHttpRequest'
            }
        });
        if (!response.ok) {
            const err = await response.text();
            throw new Error(`Export Download Error [${response.status}]: ${err || response.statusText}`);
        }
        const blob = await response.blob();
        const contentDisposition = response.headers.get('content-disposition');
        let filename = `export-${exportId}.csv`;
        if (contentDisposition) {
            const match = contentDisposition.match(/filename="?([^";]+)"?/);
            if (match && match[1]) {
                filename = match[1];
            }
        }
        const sha256 = response.headers.get('x-checksum-sha256') || '';
        return { blob, filename, sha256 };
    },

    async getAuditLogs(params = {}) {
        return this.fetchJson('/exports/audit', params);
    },

    async getMetricDefinitions() {
        return this.fetchJson('/metric-definitions');
    }
};

