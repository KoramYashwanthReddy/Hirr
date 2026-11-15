/**
 * HirrApp — Security Incident Response & Threat Investigation API Client (Module 127)
 */
const IncidentApi = {
    baseUrl: '/api/v1/support/incidents',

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

    async listIncidents(filters = {}) {
        const params = new URLSearchParams();
        if (filters.status) params.append('status', filters.status);
        if (filters.severity) params.append('severity', filters.severity);
        if (filters.category) params.append('category', filters.category);
        if (filters.companyId) params.append('companyId', filters.companyId);
        const res = await fetch(`${this.baseUrl}?${params.toString()}`);
        const json = await res.json();
        return json.data;
    },

    async getIncident(reference) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}`);
        const json = await res.json();
        return json.data;
    },

    async createIncident(payload) {
        const res = await fetch(this.baseUrl, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async ingestEvent(payload) {
        const res = await fetch(`${this.baseUrl}/events`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async getEvents(reference) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/events`);
        const json = await res.json();
        return json.data;
    },

    async correlateEvent(reference, eventId) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/events/${encodeURIComponent(eventId)}/correlate`, {
            method: 'POST'
        });
        const json = await res.json();
        return json.data;
    },

    async transitionLifecycle(reference, targetStatus, reason) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/transition`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ targetStatus, reason })
        });
        const json = await res.json();
        return json.data;
    },

    async triageIncident(reference, payload) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/triage`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async addNote(reference, content, noteCategory = 'OBSERVATION') {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/notes`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ content, noteCategory })
        });
        const json = await res.json();
        return json.data;
    },

    async getNotes(reference) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/notes`);
        const json = await res.json();
        return json.data;
    },

    async getTimeline(reference) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/timeline`);
        const json = await res.json();
        return json.data;
    },

    async attachEvidence(reference, payload) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/evidence`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async getEvidence(reference) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/evidence`);
        const json = await res.json();
        return json.data;
    },

    async executeContainment(reference, payload) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/containment`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async reverseContainment(reference, actionId) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/containment/${encodeURIComponent(actionId)}/reverse`, {
            method: 'POST'
        });
        const json = await res.json();
        return json.data;
    },

    async getContainmentActions(reference) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/containment`);
        const json = await res.json();
        return json.data;
    },

    async createRemediationTask(reference, payload) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/remediation`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async verifyRemediationTask(reference, taskId, verificationEvidence) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/remediation/${encodeURIComponent(taskId)}/verify`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ verificationEvidence })
        });
        const json = await res.json();
        return json.data;
    },

    async getRemediationTasks(reference) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/remediation`);
        const json = await res.json();
        return json.data;
    },

    async getBreachAssessment(reference) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/breach-assessment`);
        const json = await res.json();
        return json.data;
    },

    async updateBreachAssessment(reference, payload) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/breach-assessment`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async createNotificationDecision(reference, payload) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/notifications`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async approveNotificationDecision(reference, notificationId) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/notifications/${encodeURIComponent(notificationId)}/approve`, {
            method: 'POST'
        });
        const json = await res.json();
        return json.data;
    },

    async getNotifications(reference) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/notifications`);
        const json = await res.json();
        return json.data;
    },

    async verifyRecovery(reference, checklist) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/recovery/verify`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(checklist)
        });
        const json = await res.json();
        return json.data;
    },

    async closeIncident(reference, payload) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/close`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async reopenIncident(reference, rationale) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/reopen`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ rationale })
        });
        const json = await res.json();
        return json.data;
    },

    async getPostReview(reference) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/post-review`);
        const json = await res.json();
        return json.data;
    },

    async createPostReview(reference, payload) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/post-review`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async getReport(reference) {
        const res = await fetch(`${this.baseUrl}/${encodeURIComponent(reference)}/report`);
        const json = await res.json();
        return json.data;
    }
};

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { IncidentApi };
}

