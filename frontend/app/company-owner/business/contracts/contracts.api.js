/**
 * Enterprise Contracts Customer API Client
 */
export const ContractsApi = {
    getAuthToken() {
        return localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
    },

    getHeaders() {
        const token = this.getAuthToken();
        return {
            'Content-Type': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        };
    },

    async getCurrentUser() {
        const res = await fetch('/api/v1/auth/me', { headers: this.getHeaders() });
        if (!res.ok) throw new Error('Failed to fetch authenticated user profile');
        return res.json();
    },

    async getOrganizationContract(organizationId) {
        const res = await fetch(`/api/v1/organizations/${organizationId}/enterprise-contract`, {
            headers: this.getHeaders()
        });
        if (res.status === 204) return null;
        if (!res.ok) throw new Error(`Failed to fetch enterprise contract (HTTP ${res.status})`);
        return res.json();
    },

    async getContractVersions(contractId) {
        const res = await fetch(`/api/v1/enterprise-contracts/${contractId}/versions`, {
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`Failed to fetch contract versions (HTTP ${res.status})`);
        return res.json();
    },

    async getContractPricingTerms(contractId, seatCount = null) {
        const url = seatCount ? `/api/v1/enterprise-contracts/${contractId}/pricing-terms?seatCount=${seatCount}` : `/api/v1/enterprise-contracts/${contractId}/pricing-terms`;
        const res = await fetch(url, { headers: this.getHeaders() });
        if (!res.ok) throw new Error(`Failed to fetch pricing terms (HTTP ${res.status})`);
        return res.json();
    },

    async previewPricing(contractId, seatCount) {
        const res = await fetch(`/api/v1/enterprise-contracts/${contractId}/pricing-preview`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify({ seatCount })
        });
        if (!res.ok) throw new Error(`Failed to preview pricing (HTTP ${res.status})`);
        return res.json();
    },

    async getContractDocuments(contractId) {
        const res = await fetch(`/api/v1/enterprise-contracts/${contractId}/documents`, {
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`Failed to fetch contract documents (HTTP ${res.status})`);
        return res.json();
    }
};
