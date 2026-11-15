// Customer Success Service API Client — Module 86 (Zero-Mock Real Spring Boot Backend)
import { storage } from '../../js/core/storage.js';

export function getAuthToken() {
    return storage.getToken() ||
           localStorage.getItem('hyrr_access_token') ||
           localStorage.getItem('hyrr_auth_token') ||
           localStorage.getItem('auth_token') ||
           localStorage.getItem('token') ||
           sessionStorage.getItem('token') || '';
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

// 1. Dashboard Metrics
export async function getDashboard() {
    const res = await fetch('/api/v1/customer-success/dashboard', {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        throw new Error(`HTTP ${res.status}: Failed to fetch customer success dashboard metrics`);
    }
    return await res.json();
}

// 2. Company Relationships Directory
export async function searchRelationships(params = {}) {
    const query = new URLSearchParams();
    if (params.query) query.set('query', params.query);
    if (params.status && params.status !== 'ALL') query.set('status', params.status);
    if (params.segment && params.segment !== 'ALL') query.set('segment', params.segment);
    if (params.health && params.health !== 'ALL') query.set('health', params.health);
    if (params.priority && params.priority !== 'ALL') query.set('priority', params.priority);
    if (params.ownerId) query.set('ownerId', params.ownerId);
    if (params.page !== undefined) query.set('page', params.page);
    if (params.size !== undefined) query.set('size', params.size);

    const res = await fetch(`/api/v1/customer-success/relationships?${query.toString()}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        throw new Error(`HTTP ${res.status}: Failed to search relationships`);
    }
    return await res.json();
}

export async function getRelationship(id) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(id)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        throw new Error(`HTTP ${res.status}: Failed to load relationship details`);
    }
    return await res.json();
}

export async function createRelationship(data) {
    const res = await fetch('/api/v1/customer-success/relationships', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to create relationship: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function updateRelationship(id, data) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(id)}`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to update relationship: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function assignRelationshipOwner(id, data) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(id)}/assign-owner`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to assign relationship owner: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function getOwnershipHistory(id) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(id)}/ownership-history`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

// 3. Customer Objectives
export async function getObjectives(relationshipId) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(relationshipId)}/objectives`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function createObjective(relationshipId, data) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(relationshipId)}/objectives`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to create customer objective: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function updateObjective(objectiveId, data) {
    const res = await fetch(`/api/v1/customer-success/objectives/${encodeURIComponent(objectiveId)}`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to update objective: HTTP ${res.status}`);
    }
    return await res.json();
}

// 4. Customer Interactions Timeline
export async function getInteractions(relationshipId, page = 0, size = 20) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(relationshipId)}/interactions?page=${page}&size=${size}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return { content: [] };
    return await res.json();
}

export async function recordInteraction(relationshipId, data) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(relationshipId)}/interactions`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to record interaction: HTTP ${res.status}`);
    }
    return await res.json();
}

// 5. Relationship Health Assessments
export async function getHealthAssessments(relationshipId) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(relationshipId)}/health-assessments`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function getLatestHealthAssessment(relationshipId) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(relationshipId)}/health-assessments/latest`, {
        headers: getAuthHeaders()
    });
    if (res.status === 204 || !res.ok) return null;
    return await res.json();
}

export async function createHealthAssessment(relationshipId, data) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(relationshipId)}/health-assessments`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to record health assessment: HTTP ${res.status}`);
    }
    return await res.json();
}

// 6. Relationship Risks
export async function getRisks(relationshipId) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(relationshipId)}/risks`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function createRisk(relationshipId, data) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(relationshipId)}/risks`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to create risk: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function updateRisk(riskId, data) {
    const res = await fetch(`/api/v1/customer-success/risks/${encodeURIComponent(riskId)}`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to update risk: HTTP ${res.status}`);
    }
    return await res.json();
}

// 7. Follow-Up Activities
export async function getFollowUps(relationshipId) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(relationshipId)}/follow-ups`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function getOverdueFollowUps() {
    const res = await fetch('/api/v1/customer-success/follow-ups/overdue', {
        headers: getAuthHeaders()
    });
    if (!res.ok) return [];
    return await res.json();
}

export async function createFollowUp(relationshipId, data) {
    const res = await fetch(`/api/v1/customer-success/relationships/${encodeURIComponent(relationshipId)}/follow-ups`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to create follow-up activity: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function updateFollowUp(activityId, data) {
    const res = await fetch(`/api/v1/customer-success/follow-ups/${encodeURIComponent(activityId)}`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to update follow-up activity: HTTP ${res.status}`);
    }
    return await res.json();
}

// Backward-compatible export
export const customerSuccessApi = {
    getDashboard,
    searchRelationships,
    getRelationship,
    createRelationship,
    updateRelationship,
    assignRelationshipOwner,
    getOwnershipHistory,
    getObjectives,
    createObjective,
    updateObjective,
    getInteractions,
    recordInteraction,
    getHealthAssessments,
    getLatestHealthAssessment,
    createHealthAssessment,
    getRisks,
    createRisk,
    updateRisk,
    getFollowUps,
    getOverdueFollowUps,
    createFollowUp,
    updateFollowUp
};

export default customerSuccessApi;
