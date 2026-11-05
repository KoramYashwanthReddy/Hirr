/**
 * HirrApp Super Admin - Operations & Governance API Client (Module 35)
 */
const OperationsApi = {
    getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            ...(token ? { 'Authorization': `Bearer ${token}` } : {})
        };
    },

    async fetchSummary() {
        const res = await fetch('/api/v1/admin/operations/summary', { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async fetchPrivilegedRoles() {
        const res = await fetch('/api/v1/admin/operations/privileged-access/roles', { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async toggleEmergencyControl(controlType, active, reason) {
        const res = await fetch('/api/v1/admin/operations/emergency-controls/toggle', {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ controlType, active, reason })
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    // Incidents
    async fetchIncidents(params = {}) {
        const query = new URLSearchParams(params).toString();
        const url = `/api/v1/admin/operations/incidents${query ? '?' + query : ''}`;
        const res = await fetch(url, { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async fetchIncidentDetails(incidentId) {
        const res = await fetch(`/api/v1/admin/operations/incidents/${incidentId}`, { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async createIncident(payload) {
        const res = await fetch('/api/v1/admin/operations/incidents', {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async updateIncidentStatus(incidentId, targetStatus, note, rootCause, resolutionSummary) {
        const res = await fetch(`/api/v1/admin/operations/incidents/${incidentId}/status`, {
            method: 'PUT',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ targetStatus, note, rootCause, resolutionSummary })
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async addIncidentTimelineNote(incidentId, action, note) {
        const res = await fetch(`/api/v1/admin/operations/incidents/${incidentId}/timeline`, {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ action, note })
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    // Configuration Governance
    async fetchConfigurations(params = {}) {
        const query = new URLSearchParams(params).toString();
        const url = `/api/v1/admin/operations/configurations${query ? '?' + query : ''}`;
        const res = await fetch(url, { credentials: 'include', headers: this.getHeaders() });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async proposeConfiguration(payload) {
        const res = await fetch('/api/v1/admin/operations/configurations', {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify(payload)
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async submitConfigurationForApproval(changeRef) {
        const res = await fetch(`/api/v1/admin/operations/configurations/${changeRef}/submit`, {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async approveConfiguration(changeRef, justification) {
        const res = await fetch(`/api/v1/admin/operations/configurations/${changeRef}/approve`, {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ justification })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `HTTP ${res.status}`);
        }
        return await res.json();
    },

    async rejectConfiguration(changeRef, rejectionReason) {
        const res = await fetch(`/api/v1/admin/operations/configurations/${changeRef}/reject`, {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ rejectionReason })
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async publishConfiguration(changeRef) {
        const res = await fetch(`/api/v1/admin/operations/configurations/${changeRef}/publish`, {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders()
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    },

    async rollbackConfiguration(changeRef, targetVersion, justification) {
        const res = await fetch(`/api/v1/admin/operations/configurations/${changeRef}/rollback`, {
            method: 'POST',
            credentials: 'include',
            headers: this.getHeaders(),
            body: JSON.stringify({ targetVersion, justification })
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return await res.json();
    }
};

window.OperationsApi = OperationsApi;

