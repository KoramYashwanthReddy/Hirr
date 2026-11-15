/**
 * API Client for Module 105:
 * Security Incident Response, Access Reviews & Compliance Evidence Management.
 */
const SecurityOperationsApi = {
    baseUrl: '/api/v1/support/security-operations',

    async getCatalog() {
        const response = await fetch(`${this.baseUrl}/catalog`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to load catalog: ${response.status}`);
        return response.json();
    },

    // Security Incidents
    async searchIncidents(params = {}) {
        const query = new URLSearchParams(params).toString();
        const url = query ? `${this.baseUrl}/incidents?${query}` : `${this.baseUrl}/incidents`;
        const response = await fetch(url, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to search incidents: ${response.status}`);
        return response.json();
    },

    async createIncident(payload) {
        const response = await fetch(`${this.baseUrl}/incidents`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`Failed to create incident: ${response.status}`);
        return response.json();
    },

    async getIncidentDetail(reference) {
        const response = await fetch(`${this.baseUrl}/incidents/${encodeURIComponent(reference)}`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to fetch incident details: ${response.status}`);
        return response.json();
    },

    async transitionIncidentStatus(reference, payload) {
        const response = await fetch(`${this.baseUrl}/incidents/${encodeURIComponent(reference)}/transition`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to transition incident status: ${response.status}`);
        }
        return response.json();
    },

    async addIncidentNote(reference, payload) {
        const response = await fetch(`${this.baseUrl}/incidents/${encodeURIComponent(reference)}/notes`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`Failed to add note: ${response.status}`);
        return response.json();
    },

    async recordIncidentAction(reference, payload) {
        const response = await fetch(`${this.baseUrl}/incidents/${encodeURIComponent(reference)}/actions`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`Failed to record action: ${response.status}`);
        return response.json();
    },

    // Access Reviews
    async listCampaigns(companyId) {
        const url = companyId ? `${this.baseUrl}/access-reviews/campaigns?companyId=${companyId}` : `${this.baseUrl}/access-reviews/campaigns`;
        const response = await fetch(url, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to list campaigns: ${response.status}`);
        return response.json();
    },

    async createCampaign(payload) {
        const response = await fetch(`${this.baseUrl}/access-reviews/campaigns`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`Failed to create campaign: ${response.status}`);
        return response.json();
    },

    async listCampaignItems(campaignId) {
        const response = await fetch(`${this.baseUrl}/access-reviews/campaigns/${encodeURIComponent(campaignId)}/items`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to list campaign items: ${response.status}`);
        return response.json();
    },

    async getCampaignProgress(campaignId) {
        const response = await fetch(`${this.baseUrl}/access-reviews/campaigns/${encodeURIComponent(campaignId)}/progress`, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to fetch campaign progress: ${response.status}`);
        return response.json();
    },

    async submitReviewDecision(itemId, payload) {
        const response = await fetch(`${this.baseUrl}/access-reviews/items/${encodeURIComponent(itemId)}/decision`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to submit review decision: ${response.status}`);
        }
        return response.json();
    },

    // Compliance Evidence
    async listEvidence(params = {}) {
        const query = new URLSearchParams(params).toString();
        const url = query ? `${this.baseUrl}/evidence?${query}` : `${this.baseUrl}/evidence`;
        const response = await fetch(url, {
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to list evidence: ${response.status}`);
        return response.json();
    },

    async registerEvidence(payload) {
        const response = await fetch(`${this.baseUrl}/evidence`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`Failed to register evidence: ${response.status}`);
        return response.json();
    },

    async verifyEvidenceIntegrity(evidenceId) {
        const response = await fetch(`${this.baseUrl}/evidence/${encodeURIComponent(evidenceId)}/verify`, {
            method: 'POST',
            headers: { 'Accept': 'application/json' }
        });
        if (!response.ok) throw new Error(`Failed to verify evidence: ${response.status}`);
        return response.json();
    },

    async reviewEvidence(evidenceId, payload) {
        const response = await fetch(`${this.baseUrl}/evidence/${encodeURIComponent(evidenceId)}/review`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify(payload)
        });
        if (!response.ok) throw new Error(`Failed to review evidence: ${response.status}`);
        return response.json();
    },

    getExportUrl(companyId) {
        return companyId ? `${this.baseUrl}/evidence/export?companyId=${companyId}` : `${this.baseUrl}/evidence/export`;
    }
};

window.SecurityOperationsApi = SecurityOperationsApi;

