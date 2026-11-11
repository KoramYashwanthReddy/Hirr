/**
 * Referral Database Schema & Migration Framework API Client (Module 03)
 * Connects to /api/v1/referrals/schema for schema readiness, table inventories,
 * versioned migration history, and live integrity validation sweeps.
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
        throw new Error('Access denied. Administrator privileges required.');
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

export const referralSchemaApi = {
    async getSchemaStatus() {
        const res = await fetch('/api/v1/referrals/schema/status', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getManagedTables() {
        const res = await fetch('/api/v1/referrals/schema/tables', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async getMigrationHistory() {
        const res = await fetch('/api/v1/referrals/schema/migrations', {
            method: 'GET',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    },

    async triggerValidationSweep() {
        const res = await fetch('/api/v1/referrals/schema/validate', {
            method: 'POST',
            headers: getAuthHeaders()
        });
        return handleResponse(res);
    }
};

if (typeof window !== 'undefined') {
    window.referralSchemaApi = referralSchemaApi;
}

