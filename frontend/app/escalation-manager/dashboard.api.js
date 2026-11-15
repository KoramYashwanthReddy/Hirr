// Escalation Manager API Client (Module 78 — Real Spring Boot Backend)

export function getAuthToken() {
    try {
        return localStorage.getItem('hyrr_access_token') ||
               localStorage.getItem('hyrr_auth_token') ||
               localStorage.getItem('auth_token') ||
               localStorage.getItem('token') ||
               localStorage.getItem('jwt_token') ||
               sessionStorage.getItem('token') || '';
    } catch (_) {
        return '';
    }
}

export function getAuthHeaders(extraHeaders = {}) {
    const token = getAuthToken();
    const headers = {
        'Accept': 'application/json',
        ...extraHeaders
    };
    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }
    return headers;
}

// ============================================================================
// Workspace & Metrics APIs
// ============================================================================

export async function fetchWorkspaceMetrics() {
    const res = await fetch('/api/v1/support/escalation-workspace/metrics', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load escalation workspace metrics`);
    return await res.json();
}

export async function fetchWorkspaceOverview() {
    const res = await fetch('/api/v1/support/escalation-workspace/overview', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load escalation workspace overview`);
    return await res.json();
}

// ============================================================================
// Support Escalations APIs
// ============================================================================

export async function searchEscalations(params = {}) {
    const q = new URLSearchParams();
    if (params.status) q.append('status', params.status);
    if (params.priority) q.append('priority', params.priority);
    if (params.category) q.append('category', params.category);
    if (params.ownerId) q.append('ownerId', params.ownerId);
    if (params.isBreached !== undefined && params.isBreached !== null) q.append('isBreached', params.isBreached);
    if (params.incidentLinked !== undefined && params.incidentLinked !== null) q.append('incidentLinked', params.incidentLinked);
    if (params.query) q.append('query', params.query);
    if (params.page !== undefined) q.append('page', params.page);
    if (params.size !== undefined) q.append('size', params.size);

    const res = await fetch(`/api/v1/support/escalations?${q.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to search escalations`);
    return await res.json();
}

export async function fetchEscalationById(id) {
    const res = await fetch(`/api/v1/support/escalations/${id}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch escalation details for ID ${id}`);
    return await res.json();
}

export async function fetchEscalationByReference(reference) {
    const res = await fetch(`/api/v1/support/escalations/reference/${encodeURIComponent(reference)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch escalation details for ${reference}`);
    return await res.json();
}

export async function createEscalation(data) {
    const res = await fetch('/api/v1/support/escalations', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Creation failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function updateEscalation(id, data) {
    const res = await fetch(`/api/v1/support/escalations/${id}`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Update failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function acceptOrRejectEscalation(id, data) {
    const res = await fetch(`/api/v1/support/escalations/${id}/acceptance`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Accept/Reject action failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function assignEscalationOwner(id, data) {
    const res = await fetch(`/api/v1/support/escalations/${id}/assignment`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Owner assignment failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function acknowledgeEscalation(id, data = {}) {
    const res = await fetch(`/api/v1/support/escalations/${id}/acknowledgement`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Acknowledgement failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function transferEscalationOwner(id, data) {
    const res = await fetch(`/api/v1/support/escalations/${id}/transfer`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Transfer failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function updateEscalationPriority(id, data) {
    const res = await fetch(`/api/v1/support/escalations/${id}/priority`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Priority update failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function pauseOrResumeSla(id, data) {
    const res = await fetch(`/api/v1/support/escalations/${id}/sla-pause`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `SLA pause/resume failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function resolveEscalation(id, data) {
    const res = await fetch(`/api/v1/support/escalations/${id}/resolution`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Resolution failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function closeEscalation(id, data) {
    const res = await fetch(`/api/v1/support/escalations/${id}/closure`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Closure failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function reopenEscalation(id, data) {
    const res = await fetch(`/api/v1/support/escalations/${id}/reopen`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Reopening failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function addEscalationNote(id, data) {
    const res = await fetch(`/api/v1/support/escalations/${id}/notes`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Adding note failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function fetchEscalationNotes(id) {
    const res = await fetch(`/api/v1/support/escalations/${id}/notes`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch notes`);
    return await res.json();
}

export async function fetchEscalationOwnershipHistory(id) {
    const res = await fetch(`/api/v1/support/escalations/${id}/ownership-history`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch ownership history`);
    return await res.json();
}

export async function fetchEscalationTimeline(id) {
    const res = await fetch(`/api/v1/support/escalations/${id}/timeline`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch timeline`);
    return await res.json();
}

// ============================================================================
// Executive Complaints APIs
// ============================================================================

export async function searchComplaints(params = {}) {
    const q = new URLSearchParams();
    if (params.status) q.append('status', params.status);
    if (params.category) q.append('category', params.category);
    if (params.confidentiality) q.append('confidentiality', params.confidentiality);
    if (params.query) q.append('query', params.query);
    if (params.page !== undefined) q.append('page', params.page);
    if (params.size !== undefined) q.append('size', params.size);

    const res = await fetch(`/api/v1/support/executive-complaints?${q.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to search executive complaints`);
    return await res.json();
}

export async function fetchComplaintById(id) {
    const res = await fetch(`/api/v1/support/executive-complaints/${id}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch complaint details for ID ${id}`);
    return await res.json();
}

export async function createComplaint(data) {
    const res = await fetch('/api/v1/support/executive-complaints', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Complaint creation failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function updateComplaint(id, data) {
    const res = await fetch(`/api/v1/support/executive-complaints/${id}`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Complaint update failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function recordComplaintOutcome(id, data) {
    const res = await fetch(`/api/v1/support/executive-complaints/${id}/outcome`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Recording outcome failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function addComplaintNote(id, data) {
    const res = await fetch(`/api/v1/support/executive-complaints/${id}/notes`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Adding complaint note failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function fetchComplaintNotes(id) {
    const res = await fetch(`/api/v1/support/executive-complaints/${id}/notes`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch complaint notes`);
    return await res.json();
}

// ============================================================================
// Managerial Decisions APIs
// ============================================================================

export async function recordManagerialDecision(data) {
    const res = await fetch('/api/v1/support/escalation-decisions', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Recording decision failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function fetchDecisionById(id) {
    const res = await fetch(`/api/v1/support/escalation-decisions/${id}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch decision`);
    return await res.json();
}

export async function fetchDecisionsByEscalation(escalationId) {
    const res = await fetch(`/api/v1/support/escalation-decisions/escalation/${escalationId}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch decisions for escalation`);
    return await res.json();
}

export async function fetchDecisionsByComplaint(complaintId) {
    const res = await fetch(`/api/v1/support/escalation-decisions/complaint/${complaintId}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to fetch decisions for complaint`);
    return await res.json();
}

// Aliases for compatibility
export const getWorkspaceMetrics = fetchWorkspaceMetrics;
export const getWorkspaceOverview = fetchWorkspaceOverview;
export const getEscalationById = fetchEscalationById;
export const getEscalationByReference = fetchEscalationByReference;
export const getComplaintById = fetchComplaintById;
export const recordDecision = recordManagerialDecision;
