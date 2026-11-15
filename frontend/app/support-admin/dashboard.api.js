// Support Admin Dashboard API Client (Enterprise Standard - Zero Mock)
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

// Support Teams Endpoints
export async function fetchSupportTeamsSummary() {
    const res = await fetch('/api/v1/support/teams/summary', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load teams summary`);
    return await res.json();
}

export async function fetchSupportTeams(status = '', scopeType = '', companyId = '') {
    const params = new URLSearchParams();
    if (status) params.append('status', status);
    if (scopeType) params.append('scopeType', scopeType);
    if (companyId) params.append('companyId', companyId);

    const qs = params.toString() ? `?${params.toString()}` : '';
    const res = await fetch(`/api/v1/support/teams${qs}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load support teams`);
    return await res.json();
}

export async function fetchSupportTeamById(teamId) {
    const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load team ${teamId}`);
    return await res.json();
}

export async function createSupportTeam(teamPayload) {
    const res = await fetch('/api/v1/support/teams', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(teamPayload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Creation failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function updateSupportTeam(teamId, teamPayload) {
    const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(teamPayload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Update failed with HTTP ${res.status}`);
    }
    return await res.json();
}

export async function updateSupportTeamStatus(teamId, status) {
    const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}/status?status=${encodeURIComponent(status)}`, {
        method: 'PUT',
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to update team status`);
    return await res.json();
}

export async function fetchSupportTeamMembers(teamId) {
    const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}/members`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load team members`);
    return await res.json();
}

export async function addSupportTeamMember(teamId, memberPayload) {
    const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}/members`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(memberPayload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to add member: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function updateSupportTeamMemberStatus(teamId, memberId, status) {
    const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}/members/${encodeURIComponent(memberId)}/status?status=${encodeURIComponent(status)}`, {
        method: 'PUT',
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to update member status`);
    return await res.json();
}

export async function fetchSupportTeamAuditHistory(teamId) {
    const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}/audit`, {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load audit history`);
    return await res.json();
}

// Classification & Taxonomies
export async function fetchClassificationSummary() {
    const res = await fetch('/api/v1/support/classification/summary', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load classification summary`);
    return await res.json();
}

export async function fetchCategoriesAdmin() {
    const res = await fetch('/api/v1/support/classification/admin/categories', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load admin categories`);
    return await res.json();
}

export async function createCategory(categoryPayload) {
    const res = await fetch('/api/v1/support/classification/admin/categories', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(categoryPayload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to create category: HTTP ${res.status}`);
    }
    return await res.json();
}

export async function updateCategoryStatus(categoryId, active) {
    const res = await fetch(`/api/v1/support/classification/admin/categories/${encodeURIComponent(categoryId)}/status?active=${Boolean(active)}`, {
        method: 'PUT',
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to update category status`);
    return await res.json();
}

export async function fetchSubcategoriesAdmin() {
    const res = await fetch('/api/v1/support/classification/admin/subcategories', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load admin subcategories`);
    return await res.json();
}

export async function createSubcategory(subcategoryPayload) {
    const res = await fetch('/api/v1/support/classification/admin/subcategories', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(subcategoryPayload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to create subcategory: HTTP ${res.status}`);
    }
    return await res.json();
}

// Priorities & Severities
export async function fetchPrioritySummary() {
    const res = await fetch('/api/v1/support/priority-classification/summary', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load priority summary`);
    return await res.json();
}

export async function fetchPriorities() {
    const res = await fetch('/api/v1/support/priority-classification/priorities', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load priorities`);
    return await res.json();
}

export async function createPriority(priorityPayload) {
    const res = await fetch('/api/v1/support/priority-classification/admin/priorities', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(priorityPayload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to create priority: HTTP ${res.status}`);
    }
    return await res.json();
}

// Lifecycle & Statuses
export async function fetchLifecycleSummary() {
    const res = await fetch('/api/v1/support/lifecycle/summary', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load lifecycle summary`);
    return await res.json();
}

export async function fetchStatuses() {
    const res = await fetch('/api/v1/support/lifecycle/statuses', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load statuses`);
    return await res.json();
}

export async function createStatusDefinition(statusPayload) {
    const res = await fetch('/api/v1/support/lifecycle/statuses', {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(statusPayload)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || `Failed to create status: HTTP ${res.status}`);
    }
    return await res.json();
}

// Retention compatibility stubs
export async function fetchRetentionPolicies() {
    const res = await fetch('/api/v1/support/compliance/retention-policies', {
        headers: getAuthHeaders()
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to load retention policies`);
    return await res.json();
}

export async function applyAttachmentRetentionHold(attachmentId, reason) {
    const res = await fetch(`/api/v1/support/compliance/attachments/${encodeURIComponent(attachmentId)}/hold`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ reason })
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to apply hold`);
    return await res.json();
}

export async function removeAttachmentRetentionHold(attachmentId, reason) {
    const res = await fetch(`/api/v1/support/compliance/attachments/${encodeURIComponent(attachmentId)}/hold`, {
        method: 'DELETE',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ reason })
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: Failed to remove hold`);
    return await res.json();
}

export const adminApi = {
    fetchSupportTeamsSummary,
    fetchSupportTeams,
    fetchSupportTeamById,
    createSupportTeam,
    updateSupportTeam,
    updateSupportTeamStatus,
    fetchSupportTeamMembers,
    addSupportTeamMember,
    updateSupportTeamMemberStatus,
    fetchSupportTeamAuditHistory,
    fetchClassificationSummary,
    fetchCategoriesAdmin,
    createCategory,
    updateCategoryStatus,
    fetchSubcategoriesAdmin,
    createSubcategory,
    fetchPrioritySummary,
    fetchPriorities,
    createPriority,
    fetchLifecycleSummary,
    fetchStatuses,
    createStatusDefinition,
    fetchRetentionPolicies,
    applyAttachmentRetentionHold,
    removeAttachmentRetentionHold
};

export default adminApi;
