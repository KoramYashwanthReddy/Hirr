/**
 * HirrApp Super Admin - Message Broker Reliability, DLQ, Replay & Reconciliation API Client (Module 36)
 */
const MessagingApi = {
    getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        };
    },

    async fetchSummary() {
        const res = await fetch('/api/v1/admin/messaging/summary', { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    // DLQ Management
    async fetchDeadLetters(params = {}) {
        const query = new URLSearchParams(params).toString();
        const url = `/api/v1/admin/messaging/dlq${query ? '?' + query : ''}`;
        const res = await fetch(url, { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async fetchDeadLetterDetails(id) {
        const res = await fetch(`/api/v1/admin/messaging/dlq/${id}`, { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async quarantineMessage(id, reason) {
        const res = await fetch(`/api/v1/admin/messaging/dlq/${id}/quarantine`, {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ reason })
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async discardMessage(id, reason) {
        const res = await fetch(`/api/v1/admin/messaging/dlq/${id}/discard`, {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ reason })
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    // Safe Replay
    async previewReplay(id) {
        const res = await fetch(`/api/v1/admin/messaging/dlq/${id}/preview-replay`, {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async replaySingle(id, reason, dryRun = false) {
        const res = await fetch(`/api/v1/admin/messaging/dlq/${id}/replay`, {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ reason, dryRun, mode: 'SINGLE_EVENT' })
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async replayBatch(targetDlqIds, reason, dryRun = false) {
        const res = await fetch(`/api/v1/admin/messaging/dlq/batch-replay`, {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ targetDlqIds, reason, dryRun, mode: 'FILTERED_BATCH' })
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    // Backpressure
    async fetchBackpressureStatus() {
        const res = await fetch('/api/v1/admin/messaging/backpressure', { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async pauseConsumer(consumerGroup, reason) {
        const res = await fetch('/api/v1/admin/messaging/backpressure/pause', {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ consumerGroup, reason })
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async resumeConsumer(consumerGroup) {
        const res = await fetch('/api/v1/admin/messaging/backpressure/resume', {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ consumerGroup })
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    // Event Reconciliation
    async triggerReconciliation(scope, lookbackMinutes, autoRepair, justification) {
        const res = await fetch('/api/v1/admin/messaging/reconciliation/trigger', {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ scope, lookbackMinutes, autoRepair, justification })
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async fetchReconciliationRuns(params = {}) {
        const query = new URLSearchParams(params).toString();
        const url = `/api/v1/admin/messaging/reconciliation/runs${query ? '?' + query : ''}`;
        const res = await fetch(url, { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async fetchRunItems(runId) {
        const res = await fetch(`/api/v1/admin/messaging/reconciliation/runs/${runId}/items`, { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async repairReconciliationItem(itemId) {
        const res = await fetch(`/api/v1/admin/messaging/reconciliation/items/${itemId}/repair`, {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    }
};

window.MessagingApi = MessagingApi;

