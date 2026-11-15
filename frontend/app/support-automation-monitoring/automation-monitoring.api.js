// HirrApp Module 95: Automation Monitoring, Execution History & Failure Investigation API Client
const API_BASE = '/api/v1/support/monitoring';

class AutomationMonitoringApi {
    static async request(path, options = {}) {
        const headers = {
            'Content-Type': 'application/json',
            'Accept': 'application/json',
            ...(options.headers || {})
        };
        const response = await fetch(`${API_BASE}${path}`, {
            ...options,
            headers
        });
        if (!response.ok) {
            let errorMsg = `HTTP Error ${response.status}`;
            try {
                const errData = await response.json();
                errorMsg = errData.message || errData.error || errorMsg;
            } catch (e) {}
            throw new Error(errorMsg);
        }
        if (response.status === 204) return null;
        return response.json();
    }

    static async getDashboard(params = {}) {
        const search = new URLSearchParams();
        if (params.source) search.append('source', params.source);
        if (params.tenantId) search.append('tenantId', params.tenantId);
        const query = search.toString() ? `?${search.toString()}` : '';
        return this.request(`/dashboard${query}`);
    }

    static async getExecutions(params = {}) {
        const search = new URLSearchParams();
        if (params.source) search.append('source', params.source);
        if (params.status) search.append('status', params.status);
        if (params.failureCategory) search.append('failureCategory', params.failureCategory);
        if (params.correlationId) search.append('correlationId', params.correlationId);
        if (params.tenantId) search.append('tenantId', params.tenantId);
        if (params.size) search.append('size', params.size);
        const query = search.toString() ? `?${search.toString()}` : '';
        return this.request(`/executions${query}`);
    }

    static async getExecutionById(source, id) {
        return this.request(`/executions/${source}/${id}`);
    }

    static async getTimeline(params = {}) {
        const search = new URLSearchParams();
        if (params.correlationId) search.append('correlationId', params.correlationId);
        if (params.source) search.append('source', params.source);
        if (params.recordId) search.append('recordId', params.recordId);
        const query = search.toString() ? `?${search.toString()}` : '';
        return this.request(`/timeline${query}`);
    }

    static async getInvestigations(params = {}) {
        const search = new URLSearchParams();
        if (params.status) search.append('status', params.status);
        if (params.failureCategory) search.append('failureCategory', params.failureCategory);
        if (params.tenantId) search.append('tenantId', params.tenantId);
        if (params.page !== undefined) search.append('page', params.page);
        if (params.size !== undefined) search.append('size', params.size);
        const query = search.toString() ? `?${search.toString()}` : '';
        return this.request(`/investigations${query}`);
    }

    static async getInvestigationById(id) {
        return this.request(`/investigations/${id}`);
    }

    static async createInvestigation(data) {
        return this.request('/investigations', {
            method: 'POST',
            body: JSON.stringify(data)
        });
    }

    static async updateInvestigation(id, data) {
        return this.request(`/investigations/${id}`, {
            method: 'PUT',
            body: JSON.stringify(data)
        });
    }

    static async addNote(id, data) {
        return this.request(`/investigations/${id}/notes`, {
            method: 'POST',
            body: JSON.stringify(data)
        });
    }

    static async resolveInvestigation(id, data) {
        return this.request(`/investigations/${id}/resolve`, {
            method: 'POST',
            body: JSON.stringify(data)
        });
    }

    static async reopenInvestigation(id, reason) {
        const query = reason ? `?reason=${encodeURIComponent(reason)}` : '';
        return this.request(`/investigations/${id}/reopen${query}`, {
            method: 'POST'
        });
    }

    static async executeRecovery(data) {
        return this.request('/recovery', {
            method: 'POST',
            body: JSON.stringify(data)
        });
    }
}

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { AutomationMonitoringApi };
}

