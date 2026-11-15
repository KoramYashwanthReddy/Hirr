/**
 * HirrApp — Reliable Event Processing & Background Job Recovery API Client (Module 129)
 */
const ProcessingApi = {
    baseUrl: '/api/v1/support/processing',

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

    async listJobs(filters = {}) {
        const params = new URLSearchParams();
        if (filters.status) params.append('status', filters.status);
        if (filters.tenantId) params.append('tenantId', filters.tenantId);
        const res = await fetch(`${this.baseUrl}/jobs?${params.toString()}`);
        const json = await res.json();
        return json.data;
    },

    async getJob(jobId) {
        const res = await fetch(`${this.baseUrl}/jobs/${encodeURIComponent(jobId)}`);
        const json = await res.json();
        return json.data;
    },

    async enqueueJob(payload) {
        const res = await fetch(`${this.baseUrl}/jobs/enqueue`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async claimJob(payload) {
        const res = await fetch(`${this.baseUrl}/jobs/claim`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async completeJob(jobId, payload) {
        const res = await fetch(`${this.baseUrl}/jobs/${encodeURIComponent(jobId)}/complete`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async failJob(jobId, payload) {
        const res = await fetch(`${this.baseUrl}/jobs/${encodeURIComponent(jobId)}/fail`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async cancelJob(jobId, reason) {
        const params = new URLSearchParams();
        if (reason) params.append('reason', reason);
        const res = await fetch(`${this.baseUrl}/jobs/${encodeURIComponent(jobId)}/cancel?${params.toString()}`, {
            method: 'POST'
        });
        const json = await res.json();
        return json.data;
    },

    async getJobAttempts(jobId) {
        const res = await fetch(`${this.baseUrl}/jobs/${encodeURIComponent(jobId)}/attempts`);
        const json = await res.json();
        return json.data;
    },

    async publishOutboxEvent(payload) {
        const res = await fetch(`${this.baseUrl}/outbox/publish`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async listOutboxEvents(status) {
        let url = `${this.baseUrl}/outbox`;
        if (status) url += `?status=${encodeURIComponent(status)}`;
        const res = await fetch(url);
        const json = await res.json();
        return json.data;
    },

    async listScheduledLocks() {
        const res = await fetch(`${this.baseUrl}/locks`);
        const json = await res.json();
        return json.data;
    },

    async listDeadLetters(replayStatus) {
        let url = `${this.baseUrl}/dead-letter`;
        if (replayStatus) url += `?replayStatus=${encodeURIComponent(replayStatus)}`;
        const res = await fetch(url);
        const json = await res.json();
        return json.data;
    },

    async replayDeadLetter(dlqId, payload) {
        const res = await fetch(`${this.baseUrl}/dead-letter/${encodeURIComponent(dlqId)}/replay`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });
        const json = await res.json();
        return json.data;
    },

    async getAuditLedger(entityId) {
        const res = await fetch(`${this.baseUrl}/audit-ledger/${encodeURIComponent(entityId)}`);
        const json = await res.json();
        return json.data;
    }
};

if (typeof module !== 'undefined' && module.exports) {
    module.exports = { ProcessingApi };
}

