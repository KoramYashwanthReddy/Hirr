/**
 * HirrApp Module 99: Demand Forecasting, Capacity Planning & Recurring Problems API Client
 */
const BASE_URL = '/api/v1/support/analytics';

export const SupportForecastingApi = {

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
            throw new Error(`Forecasting API Error [${response.status}]: ${err || response.statusText}`);
        }
        return await response.json();
    },

    async getDemandForecast(params = {}) {
        return this.fetchJson('/forecast/demand', params);
    },

    async getForecastEvaluation(params = {}) {
        return this.fetchJson('/forecast/evaluation', params);
    },

    async getCapacityOverview(params = {}) {
        return this.fetchJson('/capacity/overview', params);
    },

    async simulateCapacityScenario(scenarioRequest) {
        return this.fetchJson('/capacity/scenarios', {}, {
            method: 'POST',
            body: JSON.stringify(scenarioRequest)
        });
    },

    async getWorkloadImbalance(params = {}) {
        return this.fetchJson('/capacity/imbalance', params);
    },

    async getRecurringIssues(params = {}) {
        return this.fetchJson('/recurring-issues', params);
    },

    async getCandidateIssueGroups(params = {}) {
        return this.fetchJson('/recurring-issues/candidates', params);
    },

    async reviewCandidateGroup(reviewRequest) {
        return this.fetchJson('/recurring-issues/candidates/review', {}, {
            method: 'POST',
            body: JSON.stringify(reviewRequest)
        });
    },

    async getMetricDefinitions() {
        return this.fetchJson('/forecast/metric-definitions');
    }
};

