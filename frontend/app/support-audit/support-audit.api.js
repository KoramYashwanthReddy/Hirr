/**
 * HirrApp Module 103: Support Audit Service, Sensitive Access Monitoring & Evidence Integrity
 * API Client
 */
const BASE_URL = '/api/v1/support/audit-platform';

export const SupportAuditApi = {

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
            throw new Error(`Audit Platform API Error [${response.status}]: ${err || response.statusText}`);
        }
        return await response.json();
    },

    // Audit Events
    async recordEvent(eventData) {
        return this.fetchJson('/events', {}, {
            method: 'POST',
            body: JSON.stringify(eventData)
        });
    },

    async searchEvents(params = {}) {
        return this.fetchJson('/events', params);
    },

    async getEvent(eventId) {
        return this.fetchJson(`/events/${encodeURIComponent(eventId)}`);
    },

    // Sensitive Access Monitoring
    async getSensitiveAccessSummary(params = {}) {
        return this.fetchJson('/sensitive-access/summary', params);
    },

    // Suspicious Alerts
    async listAlerts(params = {}) {
        return this.fetchJson('/alerts', params);
    },

    async getAlert(alertId) {
        return this.fetchJson(`/alerts/${encodeURIComponent(alertId)}`);
    },

    async updateAlertStatus(alertId, updateData) {
        return this.fetchJson(`/alerts/${encodeURIComponent(alertId)}/status`, {}, {
            method: 'POST',
            body: JSON.stringify(updateData)
        });
    },

    // Integrity Verification
    async runIntegrityVerification(options = {}) {
        return this.fetchJson('/integrity/verify', {}, {
            method: 'POST',
            body: JSON.stringify(options)
        });
    },

    async listIntegrityRuns(params = {}) {
        return this.fetchJson('/integrity/runs', params);
    },

    async getIntegrityRun(runId) {
        return this.fetchJson(`/integrity/runs/${encodeURIComponent(runId)}`);
    },

    // Detection Rules
    async listDetectionRules() {
        return this.fetchJson('/rules');
    },

    async updateDetectionRule(ruleId, ruleData) {
        return this.fetchJson(`/rules/${encodeURIComponent(ruleId)}`, {}, {
            method: 'POST',
            body: JSON.stringify(ruleData)
        });
    },

    // Catalog
    async getCatalog() {
        return this.fetchJson('/catalog');
    }
};

