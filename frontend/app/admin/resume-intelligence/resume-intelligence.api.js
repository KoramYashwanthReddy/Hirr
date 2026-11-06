/**
 * Resume Intelligence Architecture & Readiness API Client (Module 01)
 * Enforces role-based authorization for administrative inspection of existing-system integration,
 * 25-module dependency roadmap, and diagnostic operational health.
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

export const resumeIntelligenceApi = {
    async getReadinessSummary() {
        const res = await fetch('/api/v1/admin/resume-intelligence/readiness', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getComponentInventory() {
        const res = await fetch('/api/v1/admin/resume-intelligence/components', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getModuleDependencyStatus() {
        const res = await fetch('/api/v1/admin/resume-intelligence/modules', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getIntegrationRisks() {
        const res = await fetch('/api/v1/admin/resume-intelligence/risks', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getDiagnostics() {
        const res = await fetch('/api/v1/admin/resume-intelligence/diagnostics', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async verifyArchitectureReadiness() {
        const res = await fetch('/api/v1/admin/resume-intelligence/verify', {
            method: 'POST',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    }
};

