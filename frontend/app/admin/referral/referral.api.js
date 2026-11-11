/**
 * Enterprise Referral Architecture & Integration Readiness API Client (Module 01)
 * Enforces role-based authorization for administrative inspection of existing-system integration,
 * 89-module dependency roadmap, audit findings management, and diagnostic operational health.
 */

function getAuthHeaders() {
    const token = (typeof localStorage !== 'undefined' ? (
        localStorage.getItem('hyrr_access_token') ||
        localStorage.getItem('auth_token') ||
        localStorage.getItem('token') ||
        localStorage.getItem('jwt')
    ) : '') || '';

    return {
        'Content-Type': 'application/json',
        'Authorization': token ? (token.startsWith('Bearer ') ? token : `Bearer ${token}`) : ''
    };
}

async function handleResponse(res) {
    if (res.status === 401) {
        if (typeof window !== 'undefined' && window.location) {
            window.location.replace('/auth/login/');
        }
        throw new Error('Unauthorized session. Please log in again.');
    }
    if (res.status === 403) {
        throw new Error('Access denied. Administrator privileges (ROLE_ADMIN or ROLE_SUPER_ADMIN) required.');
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

export const referralApi = {
    async getReadinessSummary() {
        const res = await fetch('/api/v1/admin/referral/readiness', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getComponentInventory() {
        const res = await fetch('/api/v1/admin/referral/components', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getComponentById(id) {
        const res = await fetch(`/api/v1/admin/referral/components/${encodeURIComponent(id)}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getModuleRoadmap() {
        const res = await fetch('/api/v1/admin/referral/modules', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getIntegrationRisks() {
        const res = await fetch('/api/v1/admin/referral/risks', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getDiagnostics() {
        const res = await fetch('/api/v1/admin/referral/diagnostics', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async verifyArchitectureReadiness() {
        const res = await fetch('/api/v1/admin/referral/verify', {
            method: 'POST',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getFindings(status = null, severity = null) {
        const params = new URLSearchParams();
        if (status && status !== 'ALL') params.append('status', status);
        if (severity && severity !== 'ALL') params.append('severity', severity);
        const url = '/api/v1/admin/referral/findings' + (params.toString() ? `?${params.toString()}` : '');
        const res = await fetch(url, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getFindingById(id) {
        const res = await fetch(`/api/v1/admin/referral/findings/${id}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async createFinding(payload) {
        const res = await fetch('/api/v1/admin/referral/findings', {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    },

    async updateFinding(id, payload) {
        const res = await fetch(`/api/v1/admin/referral/findings/${id}`, {
            method: 'PUT',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    },

    async remediateFinding(id, payload) {
        const res = await fetch(`/api/v1/admin/referral/findings/${id}/remediate`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    },

    async verifyFinding(id, payload) {
        const res = await fetch(`/api/v1/admin/referral/findings/${id}/verify`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    }
};

