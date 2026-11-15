// Support Manager Operations API Client
import { storage } from '../../js/core/storage.js';

export function getAuthHeaders(extraHeaders = {}) {
    const token = storage.getToken();
    const headers = {
        'Accept': 'application/json',
        'Content-Type': 'application/json',
        ...extraHeaders
    };
    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }
    return headers;
}

export const managerApi = {
    async getTeamWorkload(companyScope = null) {
        const params = new URLSearchParams();
        if (companyScope) params.append('companyScope', companyScope);
        const res = await fetch(`/api/v1/support/manager/workload?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch team workload (${res.status})`);
        }
        return await res.json();
    },

    async getTeamAvailability(companyScope = null) {
        const params = new URLSearchParams();
        if (companyScope) params.append('companyScope', companyScope);
        const res = await fetch(`/api/v1/support/manager/agents/availability?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch agent availabilities (${res.status})`);
        }
        return await res.json();
    },

    async updateAgentAvailability(agentId, status, reason = 'Manager operational override') {
        const res = await fetch(`/api/v1/support/manager/agents/${agentId}/availability`, {
            method: 'PUT',
            headers: getAuthHeaders(),
            body: JSON.stringify({ status, reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update agent status (${res.status})`);
        }
        return await res.json();
    },

    async updateAgentCapacity(agentId, maxCapacity, reason = 'Manager capacity adjustment') {
        const res = await fetch(`/api/v1/support/manager/agents/${agentId}/capacity`, {
            method: 'PUT',
            headers: getAuthHeaders(),
            body: JSON.stringify({ maxCapacity: Number(maxCapacity), reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update agent capacity (${res.status})`);
        }
        return await res.json();
    },

    async getBacklogTickets(criteria = {}) {
        const params = new URLSearchParams();
        params.append('page', criteria.page !== undefined ? criteria.page : 0);
        params.append('size', criteria.size !== undefined ? criteria.size : 50);
        if (criteria.status && criteria.status !== 'ALL') params.append('status', criteria.status);
        if (criteria.companyId) params.append('companyId', criteria.companyId);

        const res = await fetch(`/api/v1/support/tickets/agent?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to load backlog tickets (${res.status})`);
        }
        const data = await res.json();
        return data.items || data.content || (Array.isArray(data) ? data : []);
    },

    async getTicketDetails(reference) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to load ticket details (${res.status})`);
        }
        return await res.json();
    },

    async unassignTicket(reference, reason = 'Manager triage unassignment') {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/assignment`, {
            method: 'DELETE',
            headers: getAuthHeaders(),
            body: JSON.stringify({ reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to unassign ticket (${res.status})`);
        }
        return await res.json();
    },

    async reassignTicket(reference, { agentUserId, reason = 'Manager workload reassignment', targetTeamId = null }) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/assignment`, {
            method: 'PUT',
            headers: getAuthHeaders(),
            body: JSON.stringify({
                agentUserId: Number(agentUserId),
                targetTeamId,
                reason,
                expectedVersion: 1
            })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to reassign ticket (${res.status})`);
        }
        return await res.json();
    },

    async closeTicket(reference, reason = 'Closed by support manager') {
        const res = await fetch(`/api/v1/support/lifecycle/tickets/${encodeURIComponent(reference)}/transitions`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify({
                targetStatus: 'CLOSED',
                reason
            })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to close ticket (${res.status})`);
        }
        return await res.json();
    },

    async getOwnershipHistory(reference) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/ownership-history`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) return [];
        return await res.json();
    },

    async getInternalNotes(reference) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/internal-notes`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) return [];
        return await res.json();
    },

    async postManagerNote(reference, content) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/internal-notes`, {
            method: 'POST',
            headers: getAuthHeaders(),
            body: JSON.stringify({
                content: content.trim(),
                noteType: 'NOTE'
            })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to save manager note (${res.status})`);
        }
        return await res.json();
    }
};

export const fetchTeamWorkload = (c) => managerApi.getTeamWorkload(c);
export const fetchTeamAvailability = (c) => managerApi.getTeamAvailability(c);
export const updateAgentAvailability = (id, s, r) => managerApi.updateAgentAvailability(id, s, r);
export const updateAgentCapacity = (id, cap, r) => managerApi.updateAgentCapacity(id, cap, r);
export const getBacklogTickets = (c) => managerApi.getBacklogTickets(c);
export const getTicketDetails = (r) => managerApi.getTicketDetails(r);
export const unassignTicket = (r, re) => managerApi.unassignTicket(r, re);
export const reassignTicket = (r, p) => managerApi.reassignTicket(r, p);
export const closeTicket = (r, re) => managerApi.closeTicket(r, re);
