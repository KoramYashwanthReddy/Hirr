/**
 * HirrApp — Enterprise Data Privacy, Retention & Deletion API Client (Module 125)
 */
const PrivacyApi = {
    baseUrl: '/api/v1/support/privacy',

    async getCatalog() {
        const res = await fetch(`${this.baseUrl}/catalog`);
        const json = await res.json();
        return json.data;
    },

    async getSummary() {
        const res = await fetch(`${this.baseUrl}/summary`);
        const json = await res.json();
        return json.data;
    },

    async getDataCategories() {
        const res = await fetch(`${this.baseUrl}/categories`);
        const json = await res.json();
        return json.data;
    },

    async getRetentionPolicies() {
        const res = await fetch(`${this.baseUrl}/policies`);
        const json = await res.json();
        return json.data;
    },

    async createRetentionPolicy(payload) {
        const res = await fetch(`${this.baseUrl}/policies`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to create retention policy');
        return json.data;
    },

    async getPrivacyRequests(requestType = '', status = '') {
        const params = new URLSearchParams();
        if (requestType) params.append('requestType', requestType);
        if (status) params.append('status', status);
        const res = await fetch(`${this.baseUrl}/requests?${params.toString()}`);
        const json = await res.json();
        return json.data;
    },

    async submitPrivacyRequest(payload) {
        const res = await fetch(`${this.baseUrl}/requests`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to submit privacy request');
        return json.data;
    },

    async getDeletionPlans() {
        const res = await fetch(`${this.baseUrl}/deletion-plans`);
        const json = await res.json();
        return json.data;
    },

    async generateDeletionPreview(targetSubjectIdentifier, actionType = 'HARD_DELETE') {
        const res = await fetch(`${this.baseUrl}/deletion-preview`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ targetSubjectIdentifier, actionType })
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to generate deletion preview');
        return json.data;
    },

    async executeDeletion(planId) {
        const res = await fetch(`${this.baseUrl}/deletion-execute/${encodeURIComponent(planId)}`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' }
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to execute deletion/anonymization');
        return json.data;
    },

    async getRetentionHolds(status = '') {
        const params = new URLSearchParams();
        if (status) params.append('status', status);
        const res = await fetch(`${this.baseUrl}/holds?${params.toString()}`);
        const json = await res.json();
        return json.data;
    },

    async createRetentionHold(payload) {
        const res = await fetch(`${this.baseUrl}/holds`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to create retention hold');
        return json.data;
    },

    async releaseRetentionHold(holdId, releaseNotes = '') {
        const res = await fetch(`${this.baseUrl}/holds/${encodeURIComponent(holdId)}/release`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ releaseNotes })
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.message || 'Failed to release retention hold');
        return json.data;
    },

    async getAuditLedger() {
        const res = await fetch(`${this.baseUrl}/audit-ledger`);
        const json = await res.json();
        return json.data;
    }
};

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { PrivacyApi };
}

