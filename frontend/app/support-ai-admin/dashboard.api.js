/**
 * HirrApp AI Support Administration REST Client
 * Module 81: AI Support Service, Model Integration & Privacy Controls
 */
class AiAdminApiClient {
    constructor() {
        this.baseUrl = '/api/v1/support/ai';
    }

    getHeaders() {
        const token = localStorage.getItem('token') || sessionStorage.getItem('token') || '';
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    async getWorkspaceMetrics() {
        const res = await fetch(`${this.baseUrl}/admin/metrics`, { headers: this.getHeaders() });
        if (!res.ok) throw new Error(`Failed to load metrics: ${res.statusText}`);
        return res.json();
    }

    async getProviderConfigs() {
        const res = await fetch(`${this.baseUrl}/admin/providers`, { headers: this.getHeaders() });
        if (!res.ok) throw new Error(`Failed to load providers: ${res.statusText}`);
        return res.json();
    }

    async updateProviderConfig(providerId, payload) {
        const res = await fetch(`${this.baseUrl}/admin/providers/${encodeURIComponent(providerId)}`, {
            method: 'PUT',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        if (!res.ok) throw new Error(`Failed to update provider: ${res.statusText}`);
        return res.json();
    }

    async triggerDiagnostic(providerId) {
        const res = await fetch(`${this.baseUrl}/admin/providers/${encodeURIComponent(providerId)}/diagnostic`, {
            method: 'POST',
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`Diagnostic failed: ${res.statusText}`);
        return res.json();
    }

    async getPrivacyPolicies() {
        const res = await fetch(`${this.baseUrl}/admin/privacy-policies`, { headers: this.getHeaders() });
        if (!res.ok) throw new Error(`Failed to load policies: ${res.statusText}`);
        return res.json();
    }

    async updatePrivacyPolicy(policyCode, payload) {
        const res = await fetch(`${this.baseUrl}/admin/privacy-policies/${encodeURIComponent(policyCode)}`, {
            method: 'PUT',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        if (!res.ok) throw new Error(`Failed to update policy: ${res.statusText}`);
        return res.json();
    }

    async getUsageRecords(status = '', operationType = '', page = 0, size = 20) {
        let url = `${this.baseUrl}/admin/usage?page=${page}&size=${size}`;
        if (status) url += `&status=${encodeURIComponent(status)}`;
        if (operationType) url += `&operationType=${encodeURIComponent(operationType)}`;
        const res = await fetch(url, { headers: this.getHeaders() });
        if (!res.ok) throw new Error(`Failed to load usage: ${res.statusText}`);
        return res.json();
    }

    async executeAiOperation(payload) {
        const res = await fetch(`${this.baseUrl}/execute`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        if (!res.ok) throw new Error(`AI execution failed: ${res.statusText}`);
        return res.json();
    }
}

window.aiAdminApi = new AiAdminApiClient();

