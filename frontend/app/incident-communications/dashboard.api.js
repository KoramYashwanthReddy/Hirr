/**
 * Incident Communications, Service Status & Recovery Updates API Client
 * Module 79 — HirrApp Enterprise Platform
 */

export function getAuthToken() {
    return localStorage.getItem('token') || sessionStorage.getItem('token') || '';
}

export function getAuthHeaders(extraHeaders = {}) {
    const token = getAuthToken();
    const headers = {
        'Content-Type': 'application/json',
        ...extraHeaders
    };
    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }
    return headers;
}

// =============================================================================
// Workspace & Metrics APIs
// =============================================================================

export async function fetchWorkspaceMetrics() {
    const res = await fetch('/api/v1/support/incident-communications/metrics', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to fetch workspace metrics: ${res.status}`);
    return res.json();
}

// =============================================================================
// Incident Communications APIs
// =============================================================================

export async function searchCommunications(params = {}) {
    const query = new URLSearchParams();
    if (params.incidentId) query.set('incidentId', params.incidentId);
    if (params.status) query.set('status', params.status);
    if (params.type) query.set('type', params.type);
    if (params.visibility) query.set('visibility', params.visibility);
    if (params.authorId) query.set('authorId', params.authorId);
    if (params.query) query.set('query', params.query);
    if (params.page !== undefined) query.set('page', params.page);
    if (params.size !== undefined) query.set('size', params.size);

    const res = await fetch(`/api/v1/support/incident-communications?${query.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to search communications: ${res.status}`);
    return res.json();
}

export async function fetchCommunicationById(id) {
    const res = await fetch(`/api/v1/support/incident-communications/${id}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to fetch communication #${id}: ${res.status}`);
    return res.json();
}

export async function fetchCommunicationByReference(reference) {
    const res = await fetch(`/api/v1/support/incident-communications/reference/${encodeURIComponent(reference)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to fetch communication ${reference}: ${res.status}`);
    return res.json();
}

export async function createCommunicationDraft(data) {
    const res = await fetch('/api/v1/support/incident-communications', {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to create draft: ${res.status}`);
    }
    return res.json();
}

export async function updateCommunicationDraft(id, data) {
    const res = await fetch(`/api/v1/support/incident-communications/${id}`, {
        method: 'PUT',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to update draft #${id}: ${res.status}`);
    }
    return res.json();
}

export async function submitForApproval(id, data = {}) {
    const res = await fetch(`/api/v1/support/incident-communications/${id}/submit-approval`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to submit communication #${id} for approval: ${res.status}`);
    }
    return res.json();
}

export async function reviewApproval(id, data) {
    const res = await fetch(`/api/v1/support/incident-communications/${id}/approval`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to review approval for #${id}: ${res.status}`);
    }
    return res.json();
}

export async function publishCommunication(id, data = {}) {
    const res = await fetch(`/api/v1/support/incident-communications/${id}/publication`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to publish communication #${id}: ${res.status}`);
    }
    return res.json();
}

export async function withdrawCommunication(id, data) {
    const res = await fetch(`/api/v1/support/incident-communications/${id}/withdrawal`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to withdraw communication #${id}: ${res.status}`);
    }
    return res.json();
}

export async function correctCommunication(id, data) {
    const res = await fetch(`/api/v1/support/incident-communications/${id}/correction`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to correct communication #${id}: ${res.status}`);
    }
    return res.json();
}

export async function fetchCommunicationVersions(id) {
    const res = await fetch(`/api/v1/support/incident-communications/${id}/versions`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to fetch versions for communication #${id}: ${res.status}`);
    return res.json();
}

export async function fetchCommunicationApprovals(id) {
    const res = await fetch(`/api/v1/support/incident-communications/${id}/approvals`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to fetch approvals for communication #${id}: ${res.status}`);
    return res.json();
}

export async function fetchCommunicationDeliveryRecords(id) {
    const res = await fetch(`/api/v1/support/incident-communications/${id}/delivery-records`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to fetch delivery records for communication #${id}: ${res.status}`);
    return res.json();
}

// =============================================================================
// Service Status APIs
// =============================================================================

export async function fetchServiceStatuses() {
    const res = await fetch('/api/v1/support/incident-service-statuses', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to fetch service statuses: ${res.status}`);
    return res.json();
}

export async function updateServiceStatus(data) {
    const res = await fetch('/api/v1/support/incident-service-statuses', {
        method: 'PUT',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to update service status: ${res.status}`);
    }
    return res.json();
}

// =============================================================================
// Recovery Updates APIs
// =============================================================================

export async function searchRecoveryUpdates(params = {}) {
    const query = new URLSearchParams();
    if (params.incidentId) query.set('incidentId', params.incidentId);
    if (params.stage) query.set('stage', params.stage);
    if (params.status) query.set('status', params.status);
    if (params.visibility) query.set('visibility', params.visibility);
    if (params.page !== undefined) query.set('page', params.page);
    if (params.size !== undefined) query.set('size', params.size);

    const res = await fetch(`/api/v1/support/incident-recovery-updates?${query.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`Failed to search recovery updates: ${res.status}`);
    return res.json();
}

export async function createRecoveryUpdate(data) {
    const res = await fetch('/api/v1/support/incident-recovery-updates', {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to create recovery update: ${res.status}`);
    }
    return res.json();
}

export async function updateRecoveryUpdate(id, data) {
    const res = await fetch(`/api/v1/support/incident-recovery-updates/${id}`, {
        method: 'PUT',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to update recovery update #${id}: ${res.status}`);
    }
    return res.json();
}

export async function publishRecoveryUpdate(id, data = {}) {
    const res = await fetch(`/api/v1/support/incident-recovery-updates/${id}/publication`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || `Failed to publish recovery update #${id}: ${res.status}`);
    }
    return res.json();
}

// =============================================================================
// Public Status Page APIs (No Authentication Required)
// =============================================================================

export async function fetchPublicStatusOverview() {
    const res = await fetch('/api/v1/public/status');
    if (!res.ok) throw new Error(`Failed to fetch public status overview: ${res.status}`);
    return res.json();
}

export async function fetchPublicAdvisory(reference) {
    const res = await fetch(`/api/v1/public/status/advisories/${encodeURIComponent(reference)}`);
    if (!res.ok) throw new Error(`Failed to fetch public advisory ${reference}: ${res.status}`);
    return res.json();
}

