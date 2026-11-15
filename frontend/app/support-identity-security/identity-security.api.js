// Advanced Identity Security API Client (Module 122)
const BASE_URL = '/api/v1/support/iam-security';

function getAuthHeaders() {
    const token = localStorage.getItem('token') || sessionStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

const IdentitySecurityApi = {
    async getCatalog() {
        const response = await fetch(`${BASE_URL}/catalog`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch IAM catalog`);
        const json = await response.json();
        return json.data;
    },

    async getSummary() {
        const response = await fetch(`${BASE_URL}/summary`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch IAM summary`);
        const json = await response.json();
        return json.data;
    },

    async getPolicies() {
        const response = await fetch(`${BASE_URL}/policies`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch IAM policies`);
        const json = await response.json();
        return json.data;
    },

    async initiateStepUp(operationScope) {
        const response = await fetch(`${BASE_URL}/step-up/initiate`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify({ operationScope })
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to initiate step-up challenge`);
        const json = await response.json();
        return json.data;
    },

    async verifyStepUp(operationScope, credential) {
        const response = await fetch(`${BASE_URL}/step-up/verify`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify({ operationScope, credential })
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to verify step-up challenge`);
        const json = await response.json();
        return json.data;
    },

    async requestPrivilegedAccess(payload) {
        const response = await fetch(`${BASE_URL}/privileged-access/request`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to submit privileged access request`);
        const json = await response.json();
        return json.data;
    },

    async approvePrivilegedAccess(requestId) {
        const response = await fetch(`${BASE_URL}/privileged-access/approve/${encodeURIComponent(requestId)}`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to approve privileged access request`);
        const json = await response.json();
        return json.data;
    },

    async assignPrivilegedRole(payload) {
        const response = await fetch(`${BASE_URL}/roles/assign-privileged`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to assign privileged role`);
        const json = await response.json();
        return json.data;
    },

    async getAuditLedger() {
        const response = await fetch(`${BASE_URL}/audit-ledger`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch IAM audit ledger`);
        const json = await response.json();
        return json.data;
    },

    async getUserProfile(userId) {
        const response = await fetch(`${BASE_URL}/user-profile/${encodeURIComponent(userId)}`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch user profile`);
        const json = await response.json();
        return json.data;
    }
};

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { IdentitySecurityApi };
}

