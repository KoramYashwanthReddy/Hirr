/**
 * Referral Domain Model & Business Rules API Client (Module 02)
 * Connects to /api/v1/referrals/domain for domain concepts, 24-rule catalogue,
 * policy boundaries, and live invariant validation.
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
        throw new Error('Access denied. Administrator or Recruiter privileges required.');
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

export const referralDomainApi = {
    async getDomainOverview() {
        const res = await fetch('/api/v1/referrals/domain/overview', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getDomainConcepts() {
        const res = await fetch('/api/v1/referrals/domain/concepts', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getBusinessRules(category = null, layer = null) {
        const params = new URLSearchParams();
        if (category && category !== 'ALL') params.append('category', category);
        if (layer && layer !== 'ALL') params.append('layer', layer);
        const url = '/api/v1/referrals/domain/rules' + (params.toString() ? `?${params.toString()}` : '');
        const res = await fetch(url, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getBusinessRuleById(ruleId) {
        const res = await fetch(`/api/v1/referrals/domain/rules/${encodeURIComponent(ruleId)}`, {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getPolicyBoundaries() {
        const res = await fetch('/api/v1/referrals/domain/policies', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async validatePayload(payload) {
        const res = await fetch('/api/v1/referrals/domain/validate', {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return handleResponse(res);
    }
};

