/**
 * HirrApp Intelligent Ticket Triage REST API Client
 * Module 82: Intelligent Ticket Classification, Duplicate Detection & Routing Recommendations
 */
class TicketTriageApiClient {
    constructor() {
        this.baseUrl = '/api/v1/support/triage';
    }

    getHeaders() {
        const token = localStorage.getItem('token') || sessionStorage.getItem('token') || '';
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    async getTriageOverview(ticketRef) {
        const res = await fetch(`${this.baseUrl}/tickets/${encodeURIComponent(ticketRef)}/overview`, {
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`Failed to load triage overview: ${res.statusText}`);
        return res.json();
    }

    async runFullTriage(ticketRef) {
        const res = await fetch(`${this.baseUrl}/tickets/${encodeURIComponent(ticketRef)}/run-full`, {
            method: 'POST',
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`Full triage pipeline failed: ${res.statusText}`);
        return res.json();
    }

    // Classification
    async requestClassification(ticketRef) {
        const res = await fetch(`${this.baseUrl}/tickets/${encodeURIComponent(ticketRef)}/classification`, {
            method: 'POST',
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`Classification request failed: ${res.statusText}`);
        return res.json();
    }

    async getLatestClassification(ticketRef) {
        const res = await fetch(`${this.baseUrl}/tickets/${encodeURIComponent(ticketRef)}/classification`, {
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`Failed to load classification: ${res.statusText}`);
        return res.json();
    }

    async reviewClassification(ticketRef, classificationId, payload) {
        const res = await fetch(`${this.baseUrl}/tickets/${encodeURIComponent(ticketRef)}/classification/${classificationId}/review`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        if (!res.ok) throw new Error(`Classification review failed: ${res.statusText}`);
        return res.json();
    }

    // Duplicate Detection
    async detectDuplicates(ticketRef) {
        const res = await fetch(`${this.baseUrl}/tickets/${encodeURIComponent(ticketRef)}/duplicates/detect`, {
            method: 'POST',
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`Duplicate detection failed: ${res.statusText}`);
        return res.json();
    }

    async getDuplicates(ticketRef) {
        const res = await fetch(`${this.baseUrl}/tickets/${encodeURIComponent(ticketRef)}/duplicates`, {
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`Failed to load duplicates: ${res.statusText}`);
        return res.json();
    }

    async reviewDuplicate(ticketRef, candidateId, payload) {
        const res = await fetch(`${this.baseUrl}/tickets/${encodeURIComponent(ticketRef)}/duplicates/${candidateId}/review`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        if (!res.ok) throw new Error(`Duplicate candidate review failed: ${res.statusText}`);
        return res.json();
    }

    // Routing Recommendations
    async generateRouting(ticketRef) {
        const res = await fetch(`${this.baseUrl}/tickets/${encodeURIComponent(ticketRef)}/routing-recommendations`, {
            method: 'POST',
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`Routing generation failed: ${res.statusText}`);
        return res.json();
    }

    async getRouting(ticketRef) {
        const res = await fetch(`${this.baseUrl}/tickets/${encodeURIComponent(ticketRef)}/routing-recommendations`, {
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`Failed to load routing recommendations: ${res.statusText}`);
        return res.json();
    }

    async decideRouting(ticketRef, recommendationId, payload) {
        const res = await fetch(`${this.baseUrl}/tickets/${encodeURIComponent(ticketRef)}/routing-recommendations/${recommendationId}/decision`, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        if (!res.ok) throw new Error(`Routing decision failed: ${res.statusText}`);
        return res.json();
    }

    async getWorkspaceMetrics() {
        const res = await fetch(`${this.baseUrl}/metrics`, { headers: this.getHeaders() });
        if (!res.ok) throw new Error(`Failed to load workspace metrics: ${res.statusText}`);
        return res.json();
    }
}

window.ticketTriageApi = new TicketTriageApiClient();

