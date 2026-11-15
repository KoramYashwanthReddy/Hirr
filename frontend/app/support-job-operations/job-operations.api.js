// Support Job Operations API Client
const API_BASE = '/api/v1/support/jobs';

class JobOperationsApi {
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

    static async getDashboard() {
        return this.request('/dashboard');
    }

    static async getJobs(params = {}) {
        const search = new URLSearchParams();
        if (params.jobType) search.append('jobType', params.jobType);
        if (params.status) search.append('status', params.status);
        if (params.tenantId) search.append('tenantId', params.tenantId);
        if (params.correlationId) search.append('correlationId', params.correlationId);
        if (params.page !== undefined) search.append('page', params.page);
        if (params.size !== undefined) search.append('size', params.size);
        const query = search.toString() ? `?${search.toString()}` : '';
        return this.request(query);
    }

    static async getJobById(jobId) {
        return this.request(`/${jobId}`);
    }

    static async enqueueJob(data) {
        return this.request('/enqueue', {
            method: 'POST',
            body: JSON.stringify(data)
        });
    }

    static async cancelJob(jobId, reason) {
        return this.request(`/${jobId}/cancel`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        });
    }

    static async getDeadLetterJobs(page = 0, size = 20) {
        return this.request(`/dead-letter?page=${page}&size=${size}`);
    }

    static async requeueJob(jobId, reason) {
        return this.request(`/dead-letter/${jobId}/requeue`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        });
    }

    static async getRetryPolicies() {
        return this.request('/retry-policies');
    }

    static async createRetryPolicy(data) {
        return this.request('/retry-policies', {
            method: 'POST',
            body: JSON.stringify(data)
        });
    }

    static async updateRetryPolicy(policyId, data) {
        return this.request(`/retry-policies/${policyId}`, {
            method: 'PUT',
            body: JSON.stringify(data)
        });
    }

    static async getJobTypes() {
        return this.request('/types');
    }

    static async recoverStaleLeases() {
        return this.request('/recover-stale', {
            method: 'POST'
        });
    }
}

if (typeof window !== 'undefined') {
    window.JobOperationsApi = JobOperationsApi;
}
if (typeof module !== 'undefined' && module.exports) {
    module.exports = JobOperationsApi;
}

