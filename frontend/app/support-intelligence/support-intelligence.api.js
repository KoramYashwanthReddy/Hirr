/**
 * HirrApp Module 98: SLA, Resolution, Escalation & Customer Experience Intelligence API Client
 */
const BASE_URL = '/api/v1/support/analytics';

export const SupportIntelligenceApi = {

    async fetchJson(endpoint, params = {}) {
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
            headers: {
                'Accept': 'application/json',
                'X-Requested-With': 'XMLHttpRequest'
            }
        });
        if (!response.ok) {
            const err = await response.text();
            throw new Error(`Intelligence API Error [${response.status}]: ${err || response.statusText}`);
        }
        return await response.json();
    },

    async getSlaOverview(params = {}) {
        return this.fetchJson('/sla/overview', params);
    },

    async getSlaTrends(params = {}) {
        return this.fetchJson('/sla/trends', params);
    },

    async getSlaBreakdown(params = {}) {
        return this.fetchJson('/sla/breakdown', params);
    },

    async getResolutionIntelligence(params = {}) {
        return this.fetchJson('/resolution/intelligence', params);
    },

    async getEscalationIntelligence(params = {}) {
        return this.fetchJson('/escalations', params);
    },

    async getCustomerExperienceOverview(params = {}) {
        return this.fetchJson('/customer-experience/overview', params);
    },

    async getCustomerExperienceTrends(params = {}) {
        return this.fetchJson('/customer-experience/trends', params);
    },

    async getCrossDomainAnalysis(params = {}) {
        return this.fetchJson('/experience-resolution', params);
    },

    async getMetricDefinitions() {
        return this.fetchJson('/intelligence/metric-definitions');
    }
};

