/**
 * HirrApp Module 135: Production Operations Governance, Incident Runbooks & Operational Readiness
 * Production Operations API Client
 */
const BASE_URL = '/api/v1/operations';

export const OperationsApi = {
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
            throw new Error(`Operations API Error [${response.status}]: ${err || response.statusText}`);
        }
        return await response.json();
    },

    // Catalog & Metrics
    async getCatalog() {
        return this.fetchJson('/catalog');
    },

    async getSummary() {
        return this.fetchJson('/summary');
    },

    // Checklist
    async getChecklist(params = {}) {
        return this.fetchJson('/checklist', params);
    },

    async getChecklistItem(id) {
        return this.fetchJson(`/checklist/${id}`);
    },

    // Readiness Assessments
    async listAssessments(status) {
        return this.fetchJson('/assessments', status ? { lifecycleStatus: status } : {});
    },

    async getAssessment(id) {
        return this.fetchJson(`/assessments/${id}`);
    },

    async createAssessment(data) {
        return this.fetchJson('/assessments', {}, {
            method: 'POST',
            body: JSON.stringify(data)
        });
    },

    async evaluateAssessment(id) {
        return this.fetchJson(`/assessments/${id}/evaluate`, {}, {
            method: 'POST'
        });
    },

    async getAssessmentItems(id) {
        return this.fetchJson(`/assessments/${id}/items`);
    },

    async submitItemResult(assessmentId, itemId, data) {
        return this.fetchJson(`/assessments/${assessmentId}/items/${itemId}`, {}, {
            method: 'PUT',
            body: JSON.stringify(data)
        });
    },

    async approveAssessment(id, data) {
        return this.fetchJson(`/assessments/${id}/approve`, {}, {
            method: 'POST',
            body: JSON.stringify(data)
        });
    },

    // Runbooks
    async listRunbooks(params = {}) {
        return this.fetchJson('/runbooks', params);
    },

    async getRunbook(id) {
        return this.fetchJson(`/runbooks/${id}`);
    },

    async createRunbook(data) {
        return this.fetchJson('/runbooks', {}, {
            method: 'POST',
            body: JSON.stringify(data)
        });
    },

    async updateRunbook(id, data) {
        return this.fetchJson(`/runbooks/${id}`, {}, {
            method: 'PUT',
            body: JSON.stringify(data)
        });
    },

    async approveRunbook(id) {
        return this.fetchJson(`/runbooks/${id}/approve`, {}, {
            method: 'POST'
        });
    },

    // Drills
    async listDrills(params = {}) {
        return this.fetchJson('/drills', params);
    },

    async getDrill(id) {
        return this.fetchJson(`/drills/${id}`);
    },

    async executeDrill(data) {
        return this.fetchJson('/drills', {}, {
            method: 'POST',
            body: JSON.stringify(data)
        });
    },

    // Exceptions
    async listExceptions(params = {}) {
        return this.fetchJson('/exceptions', params);
    },

    async createException(data) {
        return this.fetchJson('/exceptions', {}, {
            method: 'POST',
            body: JSON.stringify(data)
        });
    },

    async revokeException(id) {
        return this.fetchJson(`/exceptions/${id}`, {}, {
            method: 'DELETE'
        });
    },

    // Risks
    async listRisks(params = {}) {
        return this.fetchJson('/risks', params);
    },

    async createRisk(data) {
        return this.fetchJson('/risks', {}, {
            method: 'POST',
            body: JSON.stringify(data)
        });
    },

    async updateRiskStatus(id, status) {
        return this.fetchJson(`/risks/${id}/status`, { status }, {
            method: 'PUT'
        });
    }
};

export default OperationsApi;

