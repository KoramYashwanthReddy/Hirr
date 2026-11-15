// Support Team Lead Dashboard API Client
import { storage } from '../../js/core/storage.js';

export function getHeaders(extraHeaders = {}) {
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

export const teamLeadApi = {
    async getTeamQueues(companyId = null) {
        const params = new URLSearchParams();
        if (companyId) params.append('companyId', companyId);
        const res = await fetch(`/api/v1/support/queues?${params.toString()}`, {
            headers: getHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch team queues (${res.status})`);
        }
        return await res.json();
    },

    async getTeamTickets(criteria = {}) {
        const params = new URLSearchParams();
        params.append('page', criteria.page !== undefined ? criteria.page : 0);
        params.append('size', criteria.size !== undefined ? criteria.size : 100);
        if (criteria.status && criteria.status !== 'ALL') params.append('status', criteria.status);
        if (criteria.companyId) params.append('companyId', criteria.companyId);

        const res = await fetch(`/api/v1/support/tickets/agent?${params.toString()}`, {
            headers: getHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch team tickets (${res.status})`);
        }
        const data = await res.json();
        return data.items || data.content || (Array.isArray(data) ? data : []);
    },

    async getTicketDetails(ticketReference) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(ticketReference)}`, {
            headers: getHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch ticket ${ticketReference} (${res.status})`);
        }
        return await res.json();
    },

    async reassignTicket(ticketReference, { agentUserId, targetTeamId = null, reason = 'Team lead operational reassignment', expectedVersion = 1 }) {
        if (!agentUserId) throw new Error('Target agent userId is required for reassignment');
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(ticketReference)}/assignment`, {
            method: 'PUT',
            headers: getHeaders(),
            body: JSON.stringify({
                agentUserId: Number(agentUserId),
                targetTeamId,
                reason,
                expectedVersion: expectedVersion || 1
            })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Reassignment failed (${res.status})`);
        }
        return await res.json();
    },

    async getTeamAvailability(companyScope = null) {
        const params = new URLSearchParams();
        if (companyScope) params.append('companyScope', companyScope);
        const res = await fetch(`/api/v1/support/manager/agents/availability?${params.toString()}`, {
            headers: getHeaders()
        });
        if (!res.ok) {
            return [];
        }
        return await res.json();
    },

    async getTeamWorkload(companyScope = null) {
        const params = new URLSearchParams();
        if (companyScope) params.append('companyScope', companyScope);
        const res = await fetch(`/api/v1/support/manager/workload?${params.toString()}`, {
            headers: getHeaders()
        });
        if (!res.ok) {
            return { totalAgents: 0, activeTickets: 0, overloadedAgents: 0 };
        }
        return await res.json();
    },

    async getAssignmentRecommendations(ticketReference) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(ticketReference)}/assignment-recommendations`, {
            headers: getHeaders()
        });
        if (!res.ok) {
            return null;
        }
        return await res.json();
    },

    async getTicketOwnershipHistory(ticketReference) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(ticketReference)}/ownership-history`, {
            headers: getHeaders()
        });
        if (!res.ok) {
            return [];
        }
        return await res.json();
    },

    async getConversationMessages(ticketReference) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(ticketReference)}/conversation/messages?page=0&size=50`, {
            headers: getHeaders()
        });
        if (!res.ok) {
            return [];
        }
        const data = await res.json();
        return data.items || data.content || [];
    },

    async getInternalNotes(ticketReference) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(ticketReference)}/internal-notes`, {
            headers: getHeaders()
        });
        if (!res.ok) {
            return [];
        }
        return await res.json();
    },

    async postInternalNote(ticketReference, content) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(ticketReference)}/internal-notes`, {
            method: 'POST',
            headers: getHeaders(),
            body: JSON.stringify({ content: content.trim(), noteType: 'NOTE' })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to post internal note (${res.status})`);
        }
        return await res.json();
    }
};

export const getTeamQueues = () => teamLeadApi.getTeamQueues();
export const getTeamTickets = (c) => teamLeadApi.getTeamTickets(c);
export const reassignTicket = (r, p) => teamLeadApi.reassignTicket(r, p);
export const getTeamAvailability = (s) => teamLeadApi.getTeamAvailability(s);
export const getTeamWorkload = (s) => teamLeadApi.getTeamWorkload(s);
