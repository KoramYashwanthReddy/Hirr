/**
 * Admin Job Operations API Client (Module 15)
 * Communicates with /api/admin/jobs endpoints with strict JWT authorization.
 */

function getAuthHeaders() {
    const token = localStorage.getItem('hyrr_access_token') ||
                  localStorage.getItem('auth_token') ||
                  localStorage.getItem('token') ||
                  localStorage.getItem('jwt');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? (token.startsWith('Bearer ') ? token : `Bearer ${token}`) : ''
    };
}

async function handleResponse(res) {
    if (res.status === 401) {
        window.location.replace('/auth/login/');
        throw new Error('Unauthorized');
    }
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
        const errorMsg = data.message || data.error || (data.errors ? JSON.stringify(data.errors) : `HTTP ${res.status}`);
        const err = new Error(errorMsg);
        err.status = res.status;
        err.response = data;
        throw err;
    }
    return data.data !== undefined ? data.data : data;
}

export const adminJobApi = {
    async getDashboard(companyId) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        const url = `/api/admin/jobs/dashboard${params.toString() ? '?' + params.toString() : ''}`;
        const res = await fetch(url, { headers: getAuthHeaders() });
        return handleResponse(res);
    },

    async getAuthorizedCompanies() {
        const res = await fetch('/api/admin/jobs/companies', { headers: getAuthHeaders() });
        return handleResponse(res);
    },

    async listJobs(filters = {}) {
        const params = new URLSearchParams();
        if (filters.companyId) params.append('companyId', filters.companyId);
        if (filters.query) params.append('query', filters.query);
        if (filters.status && filters.status !== 'ALL') params.append('status', filters.status);
        if (filters.department && filters.department !== 'ALL') params.append('department', filters.department);
        if (filters.location && filters.location !== 'ALL') params.append('location', filters.location);
        if (filters.jobType && filters.jobType !== 'ALL') params.append('jobType', filters.jobType);
        params.append('page', filters.page || 0);
        params.append('size', filters.size || 15);
        params.append('sort', filters.sort || 'updatedAt,desc');

        const res = await fetch(`/api/admin/jobs?${params.toString()}`, { headers: getAuthHeaders() });
        return handleResponse(res);
    },

    async getJobDetail(jobId) {
        const res = await fetch(`/api/admin/jobs/${jobId}`, { headers: getAuthHeaders() });
        return handleResponse(res);
    },

    async executeAction(jobId, action, reason, notes, version) {
        const res = await fetch(`/api/admin/jobs/${jobId}/action`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify({ action, reason, notes, version })
        });
        return handleResponse(res);
    },

    async getJobReports(jobId) {
        const res = await fetch(`/api/admin/jobs/${jobId}/reports`, { headers: getAuthHeaders() });
        return handleResponse(res);
    },

    async getJobAudit(jobId, page = 0, size = 20) {
        const res = await fetch(`/api/admin/jobs/${jobId}/audit?page=${page}&size=${size}`, { headers: getAuthHeaders() });
        return handleResponse(res);
    },

    async getModerationQueue(filters = {}) {
        const params = new URLSearchParams();
        if (filters.companyId) params.append('companyId', filters.companyId);
        if (filters.status && filters.status !== 'ALL') params.append('status', filters.status);
        if (filters.query) params.append('query', filters.query);
        params.append('page', filters.page || 0);
        params.append('size', filters.size || 15);

        const res = await fetch(`/api/admin/jobs/moderation?${params.toString()}`, { headers: getAuthHeaders() });
        return handleResponse(res);
    },

    async takeModerationDecision(reportId, decision, reason, notes) {
        const res = await fetch(`/api/admin/jobs/moderation/${reportId}/decision`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify({ decision, reason, notes })
        });
        return handleResponse(res);
    }
};
