/**
 * HirrApp Module 97: Performance Analytics API Client
 */
const BASE_URL = '/api/v1/support/analytics';

export const PerformanceAnalyticsApi = {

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
            throw new Error(`Performance API Error [${response.status}]: ${err || response.statusText}`);
        }
        return await response.json();
    },

    async getAgents(params = {}) {
        return this.fetchJson('/agents/performance', params);
    },

    async getAgentDetail(agentId, params = {}) {
        return this.fetchJson(`/agents/${agentId}`, params);
    },

    async getTeams(params = {}) {
        return this.fetchJson('/teams/performance', params);
    },

    async getTeamDetail(teamId, params = {}) {
        return this.fetchJson(`/teams/${teamId}`, params);
    },

    async getQueues(params = {}) {
        return this.fetchJson('/queues/performance', params);
    },

    async getQueueDetail(queueId, params = {}) {
        return this.fetchJson(`/queues/${queueId}`, params);
    },

    async getDepartments(params = {}) {
        return this.fetchJson('/departments/performance', params);
    },

    async getDepartmentDetail(departmentId, params = {}) {
        return this.fetchJson(`/departments/${departmentId}`, params);
    },

    async comparePerformance(params = {}) {
        return this.fetchJson('/performance/comparison', params);
    },

    async getMetricDefinitions() {
        return this.fetchJson('/performance/metric-definitions');
    }
};

