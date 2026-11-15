// Enterprise Tenant Security API Client (Module 121)
const BASE_URL = '/api/v1/support/tenant-security';

function getAuthHeaders() {
    const token = localStorage.getItem('token') || sessionStorage.getItem('token');
    return {
        'Content-Type': 'application/json',
        'Authorization': token ? `Bearer ${token}` : ''
    };
}

const TenantSecurityApi = {
    async getCatalog() {
        const response = await fetch(`${BASE_URL}/catalog`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch tenant security catalog`);
        const json = await response.json();
        return json.data;
    },

    async getSummary() {
        const response = await fetch(`${BASE_URL}/summary`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch tenant security summary`);
        const json = await response.json();
        return json.data;
    },

    async getPolicies() {
        const response = await fetch(`${BASE_URL}/policies`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch tenant security policies`);
        const json = await response.json();
        return json.data;
    },

    async getActiveGrants(targetCompanyId) {
        let url = `${BASE_URL}/cross-company-grants/active`;
        if (targetCompanyId) {
            url += `?targetCompanyId=${encodeURIComponent(targetCompanyId)}`;
        }
        const response = await fetch(url, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch active cross-company grants`);
        const json = await response.json();
        return json.data;
    },

    async grantCrossCompanyAccess(payload) {
        const response = await fetch(`${BASE_URL}/cross-company-grants`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to grant cross-company access`);
        const json = await response.json();
        return json.data;
    },

    async revokeCrossCompanyAccess(authId) {
        const response = await fetch(`${BASE_URL}/cross-company-grants/${encodeURIComponent(authId)}`, {
            method: 'DELETE',
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to revoke cross-company grant`);
        const json = await response.json();
        return json.data;
    },

    async getAuditLedger() {
        const response = await fetch(`${BASE_URL}/audit-ledger`, {
            headers: getAuthHeaders()
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to fetch tenant security audit ledger`);
        const json = await response.json();
        return json.data;
    },

    async validateTenantAccess(payload) {
        const response = await fetch(`${BASE_URL}/validate`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`HTTP ${response.status}: Failed to validate tenant access`);
        const json = await response.json();
        return json.data;
    }
};

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { TenantSecurityApi };
}

