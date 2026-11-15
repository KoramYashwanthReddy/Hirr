// Support Agent Workspace API Client
import { storage } from '../../js/core/storage.js';

export function getAuthHeaders(extraHeaders = {}) {
    const token = storage.getToken();
    const headers = {
        'Accept': 'application/json',
        ...extraHeaders
    };
    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }
    return headers;
}

export const agentApi = {
    async getAgentInbox(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.page !== undefined) params.append('page', criteria.page);
        if (criteria.size !== undefined) params.append('size', criteria.size);
        if (criteria.status && criteria.status !== 'ALL') params.append('status', criteria.status);
        if (criteria.companyId) params.append('companyId', criteria.companyId);
        if (criteria.agentScope) params.append('agentScope', criteria.agentScope);

        const res = await fetch(`/api/v1/support/tickets/agent?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch agent inbox (${res.status})`);
        }
        return await res.json();
    },

    async getAgentInboxCounts() {
        try {
            const res = await fetch('/api/v1/support/tickets/agent?page=0&size=100', {
                headers: getAuthHeaders()
            });
            if (res.ok) {
                const data = await res.json();
                const items = data.items || data.content || [];
                const assignedToMe = items.filter(t => t.assignedAgentId || t.assignedToMe).length;
                const unassigned = items.filter(t => !t.assignedAgentId && !t.assignedAgent).length;
                const waitingCustomer = items.filter(t => t.status === 'AWAITING_CUSTOMER' || t.status === 'WAITING_ON_CUSTOMER').length;
                const highPriority = items.filter(t => t.priority === 'HIGH' || t.priority === 'CRITICAL').length;
                return {
                    total: data.totalElements || items.length,
                    assignedToMe,
                    unassigned,
                    waitingCustomer,
                    highPriority
                };
            }
        } catch (_) {}
        return { total: 0, assignedToMe: 0, unassigned: 0, waitingCustomer: 0, highPriority: 0 };
    },

    async getTicketDetails(reference) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to load ticket ${reference} (${res.status})`);
        }
        return await res.json();
    },

    async getAvailableTransitions(reference) {
        const res = await fetch(`/api/v1/support/lifecycle/tickets/${encodeURIComponent(reference)}/available-transitions`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to load available transitions (${res.status})`);
        }
        return await res.json();
    },

    async transitionTicketStatus(reference, targetStatus, reason = '') {
        const res = await fetch(`/api/v1/support/lifecycle/tickets/${encodeURIComponent(reference)}/transitions`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ targetStatus, reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to transition status (${res.status})`);
        }
        return await res.json();
    },

    async getConversationMessages(reference, page = 0, size = 50) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/conversation/messages?page=${page}&size=${size}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to load messages (${res.status})`);
        }
        return await res.json();
    },

    async postConversationMessage(reference, content) {
        if (!content || !content.trim()) throw new Error('Message content is required');
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/conversation/messages`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({
                content: content.trim(),
                clientIdempotencyKey: `msg_${Date.now()}_${Math.random().toString(36).substring(2, 9)}`
            })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to post customer message (${res.status})`);
        }
        return await res.json();
    },

    async getInternalNotes(reference) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/internal-notes`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to load internal notes (${res.status})`);
        }
        return await res.json();
    },

    async postInternalNote(reference, content, noteType = 'NOTE') {
        if (!content || !content.trim()) throw new Error('Note content is required');
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/internal-notes`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({
                content: content.trim(),
                noteType
            })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to save internal note (${res.status})`);
        }
        return await res.json();
    },

    async getAttachments(reference) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/attachments`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to load attachments (${res.status})`);
        }
        return await res.json();
    },

    async uploadAttachment(reference, file, visibility = 'PUBLIC', messageId = null, noteId = null) {
        const formData = new FormData();
        formData.append('file', file);
        formData.append('visibility', visibility);
        if (messageId) formData.append('messageId', messageId);
        if (noteId) formData.append('noteId', noteId);

        const token = storage.getToken();
        const headers = { 'Accept': 'application/json' };
        if (token) headers['Authorization'] = `Bearer ${token}`;

        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/attachments`, {
            method: 'POST',
            headers,
            body: formData
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to upload attachment (${res.status})`);
        }
        return await res.json();
    },

    async getSavedReplies(category = null) {
        const params = new URLSearchParams({ page: 0, size: 50 });
        if (category) params.append('category', category);
        const res = await fetch(`/api/v1/support/saved-replies?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            return { items: [] };
        }
        return await res.json();
    },

    async getMyAvailability() {
        const res = await fetch('/api/v1/support/agent/me/availability', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            return { status: 'AVAILABLE', activeTickets: 0, maxCapacity: 5 };
        }
        return await res.json();
    },

    async updateMyAvailability(status) {
        const res = await fetch('/api/v1/support/agent/me/availability', {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ status })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update status (${res.status})`);
        }
        return await res.json();
    },

    async getMyWorkload() {
        const res = await fetch('/api/v1/support/agent/me/workload', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            return { activeTicketsCount: 0, maxCapacity: 5, capacityPercentage: 0 };
        }
        return await res.json();
    },

    async getQueues() {
        const res = await fetch('/api/v1/support/queues?enabledOnly=true', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            return [];
        }
        return await res.json();
    },

    async transferTicket(reference, targetQueueId, reason = '') {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/transfer`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({
                targetTeamId: targetQueueId,
                transferReason: reason
            })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to transfer ticket (${res.status})`);
        }
        return await res.json();
    },

    async updateTicketClassification(reference, classificationData) {
        const res = await fetch(`/api/v1/support/priority-classification/tickets/${encodeURIComponent(reference)}`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(classificationData)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update classification (${res.status})`);
        }
        return await res.json();
    },

    async manualRerouteTicket(ticketReference, targetQueueId, reason = '') {
        const destinationQueueId = typeof targetQueueId === 'object' && targetQueueId !== null
            ? (targetQueueId.destinationQueueId || targetQueueId.targetQueueId)
            : targetQueueId;
        const finalReason = typeof targetQueueId === 'object' && targetQueueId !== null
            ? targetQueueId.reason
            : reason;

        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(ticketReference)}/reroute`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({
                targetQueueId: destinationQueueId,
                reason: finalReason
            })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to reroute ticket (${res.status})`);
        }
        return await res.json();
    },

    async fetchTicketAttachmentsEvidence(ticketReference, companyScope = null) {
        const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
        const res = await fetch(`/api/v1/support/evidence/tickets/${encodeURIComponent(ticketReference)}/attachments/evidence${query}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            return [];
        }
        return await res.json();
    },

    async getOwnershipHistory(reference) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/ownership-history`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            return [];
        }
        return await res.json();
    },

    // Module 42: Email-to-Ticket & Outbound Delivery API
    async getTicketEmailDeliveries(reference) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/email-deliveries`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            return [];
        }
        return await res.json();
    },

    async retryTicketEmailDelivery(reference, deliveryId) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/email-deliveries/${encodeURIComponent(deliveryId)}/retry`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to retry email delivery (${res.status})`);
        }
        return await res.json();
    },

    async getTicketEmailCorrelation(reference) {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/email-correlation`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            return {
                ticketReference: reference,
                tokenizedAddress: `support+${reference}@hirrapp.com`,
                messageIdHistory: []
            };
        }
        return await res.json();
    },

    async ingestInboundEmail(payload) {
        const res = await fetch('/api/v1/support/email/inbound', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Inbound email processing failed (${res.status})`);
        }
        return await res.json();
    },

    // Module 43: Live Chat Service & Chat-to-Ticket Conversion API
    async getLiveChatQueue(queueId = null) {
        const params = new URLSearchParams();
        if (queueId) params.append('queueId', queueId);
        const res = await fetch(`/api/v1/support/chat/queue?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) return [];
        return await res.json();
    },

    async getAgentActiveChats() {
        const res = await fetch('/api/v1/support/chat/agent/active', {
            headers: getAuthHeaders()
        });
        if (!res.ok) return [];
        return await res.json();
    },

    async acceptChatSession(sessionId) {
        const res = await fetch(`/api/v1/support/chat/sessions/${encodeURIComponent(sessionId)}/accept`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to accept chat (${res.status})`);
        }
        return await res.json();
    },

    async getChatSession(sessionId) {
        const res = await fetch(`/api/v1/support/chat/sessions/${encodeURIComponent(sessionId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to get chat session (${res.status})`);
        }
        return await res.json();
    },

    async getChatMessages(sessionId, page = 0, size = 50) {
        const res = await fetch(`/api/v1/support/chat/sessions/${encodeURIComponent(sessionId)}/messages?page=${page}&size=${size}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) return [];
        return await res.json();
    },

    async postChatMessage(sessionId, content) {
        if (!content || !content.trim()) throw new Error('Message content is required');
        const res = await fetch(`/api/v1/support/chat/sessions/${encodeURIComponent(sessionId)}/messages`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({
                content: content.trim(),
                clientIdempotencyKey: `cmsg_${Date.now()}_${Math.random().toString(36).substring(2, 9)}`
            })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to send chat message (${res.status})`);
        }
        return await res.json();
    },

    async convertChatToTicket(sessionId, options = {}) {
        const res = await fetch(`/api/v1/support/chat/sessions/${encodeURIComponent(sessionId)}/convert-to-ticket`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({
                priority: options.priority || 'NORMAL',
                categoryId: options.categoryId || null,
                subcategoryId: options.subcategoryId || null,
                additionalNotes: options.additionalNotes || '',
                clientIdempotencyKey: `conv_${sessionId}_${Date.now()}`
            })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to convert chat to ticket (${res.status})`);
        }
        return await res.json();
    },

    async endChatSession(sessionId, reason = 'AGENT_ENDED') {
        const res = await fetch(`/api/v1/support/chat/sessions/${encodeURIComponent(sessionId)}/end`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to end chat session (${res.status})`);
        }
        return await res.json();
    },

    async getChatAvailability() {
        const res = await fetch('/api/v1/support/chat/availability', {
            headers: getAuthHeaders()
        });
        if (!res.ok) return { available: true, onlineAgentsCount: 1, queuedSessionsCount: 0 };
        return await res.json();
    },

    // -------------------------------------------------------------------------
    // Module 44: Cross-Channel Identity Resolution & Unified Conversation Continuity
    // -------------------------------------------------------------------------
    async getCustomerIdentities(customerId) {
        const res = await fetch(`/api/v1/support/identity-resolution/customers/${encodeURIComponent(customerId)}/identities`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch customer channel identities (${res.status})`);
        }
        return await res.json();
    },

    async linkCustomerIdentity(customerId, data) {
        const res = await fetch(`/api/v1/support/identity-resolution/customers/${encodeURIComponent(customerId)}/identities/link`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to link channel identity (${res.status})`);
        }
        return await res.json();
    },

    async verifyCustomerIdentity(identityId, data) {
        const res = await fetch(`/api/v1/support/identity-resolution/identities/${encodeURIComponent(identityId)}/verify`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to verify channel identity (${res.status})`);
        }
        return await res.json();
    },

    async revokeCustomerIdentity(identityId, reason = 'Unlinked by staff') {
        const res = await fetch(`/api/v1/support/identity-resolution/identities/${encodeURIComponent(identityId)}/revoke?reason=${encodeURIComponent(reason)}`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to revoke channel identity (${res.status})`);
        }
        return await res.json();
    },

    async getCustomerContinuitySummary(customerId) {
        const res = await fetch(`/api/v1/support/identity-resolution/customers/${encodeURIComponent(customerId)}/continuity`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch customer continuity summary (${res.status})`);
        }
        return await res.json();
    },

    async getIdentityConflicts() {
        const res = await fetch('/api/v1/support/identity-resolution/conflicts', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch identity conflicts (${res.status})`);
        }
        return await res.json();
    },

    async resolveIdentityConflict(conflictId, data) {
        const res = await fetch(`/api/v1/support/identity-resolution/conflicts/${encodeURIComponent(conflictId)}/resolve`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to resolve identity conflict (${res.status})`);
        }
        return await res.json();
    },

    async associateInteractionToTicket(data) {
        const res = await fetch('/api/v1/support/identity-resolution/conversations/associate', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to associate interaction to ticket (${res.status})`);
        }
        return true;
    },

    async lookupCustomerByIdentifier(channelType, identifier) {
        const res = await fetch(`/api/v1/support/identity-resolution/lookup?channelType=${encodeURIComponent(channelType)}&identifier=${encodeURIComponent(identifier)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Customer lookup failed (${res.status})`);
        }
        return await res.json();
    },

    // =========================================================================
    // Module 45: Communication Delivery Tracking, Retry Policies & Failure Recovery
    // =========================================================================
    async getCommunicationDeliverySummary() {
        const res = await fetch('/api/v1/support/communication-delivery/summary', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch delivery summary (${res.status})`);
        }
        return await res.json();
    },

    async getCommunicationDeliveries(params = {}) {
        const query = new URLSearchParams();
        if (params.channel) query.append('channel', params.channel);
        if (params.status) query.append('status', params.status);
        if (params.ticketReference) query.append('ticketReference', params.ticketReference);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);

        const res = await fetch(`/api/v1/support/communication-delivery/records?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch delivery records (${res.status})`);
        }
        return await res.json();
    },

    async getCommunicationDelivery(deliveryId) {
        const res = await fetch(`/api/v1/support/communication-delivery/records/${encodeURIComponent(deliveryId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch delivery details (${res.status})`);
        }
        return await res.json();
    },

    async retryCommunicationDelivery(deliveryId, reason = 'Manual retry from dashboard') {
        const res = await fetch(`/api/v1/support/communication-delivery/records/${encodeURIComponent(deliveryId)}/retry`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({ reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to retry delivery (${res.status})`);
        }
        return await res.json();
    },

    async cancelCommunicationDelivery(deliveryId, reason = 'Cancelled from dashboard') {
        const res = await fetch(`/api/v1/support/communication-delivery/records/${encodeURIComponent(deliveryId)}/cancel`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({ reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to cancel delivery (${res.status})`);
        }
        return await res.json();
    },

    async getCommunicationDeliveryPolicies() {
        const res = await fetch('/api/v1/support/communication-delivery/policies', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch retry policies (${res.status})`);
        }
        return await res.json();
    },

    // =========================================================================
    // Module 46: Service-Level Agreement Policy Service & Configurable SLA Rules
    // =========================================================================
    async getSlaPolicies(params = {}) {
        const query = new URLSearchParams();
        if (params.status) query.append('status', params.status);
        if (params.scope) query.append('scope', params.scope);
        if (params.tenantId) query.append('tenantId', params.tenantId);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);

        const res = await fetch(`/api/v1/support/sla/policies?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch SLA policies (${res.status})`);
        }
        return await res.json();
    },

    async getSlaPolicy(policyId) {
        const res = await fetch(`/api/v1/support/sla/policies/${encodeURIComponent(policyId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch SLA policy (${res.status})`);
        }
        return await res.json();
    },

    async createSlaPolicy(data) {
        const res = await fetch('/api/v1/support/sla/policies', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create SLA policy (${res.status})`);
        }
        return await res.json();
    },

    async updateSlaPolicy(policyId, data) {
        const res = await fetch(`/api/v1/support/sla/policies/${encodeURIComponent(policyId)}`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update SLA policy (${res.status})`);
        }
        return await res.json();
    },

    async validateSlaPolicy(policyId) {
        const res = await fetch(`/api/v1/support/sla/policies/${encodeURIComponent(policyId)}/validate`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to validate SLA policy (${res.status})`);
        }
        return await res.json();
    },

    async activateSlaPolicy(policyId) {
        const res = await fetch(`/api/v1/support/sla/policies/${encodeURIComponent(policyId)}/activate`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to activate SLA policy (${res.status})`);
        }
        return await res.json();
    },

    async deactivateSlaPolicy(policyId) {
        const res = await fetch(`/api/v1/support/sla/policies/${encodeURIComponent(policyId)}/deactivate`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to deactivate SLA policy (${res.status})`);
        }
        return await res.json();
    },

    async getSlaPolicyVersions(policyId) {
        const res = await fetch(`/api/v1/support/sla/policies/${encodeURIComponent(policyId)}/versions`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch policy versions (${res.status})`);
        }
        return await res.json();
    },

    async resolveTicketSla(context) {
        const res = await fetch('/api/v1/support/sla/resolve', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(context)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to resolve SLA policy (${res.status})`);
        }
        return await res.json();
    },

    async getTicketSlaAssignment(ticketReference) {
        const res = await fetch(`/api/v1/support/sla/tickets/${encodeURIComponent(ticketReference)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            if (res.status === 404) return null;
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch ticket SLA (${res.status})`);
        }
        return await res.json();
    },

    // Module 47: Business Hours, Holiday Calendars & SLA Clock Management
    async getBusinessSchedules(tenantId = null) {
        const query = tenantId ? `?tenantId=${encodeURIComponent(tenantId)}` : '';
        const res = await fetch(`/api/v1/support/business-hours/schedules${query}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch business schedules (${res.status})`);
        }
        return await res.json();
    },

    async getBusinessSchedule(scheduleId) {
        const res = await fetch(`/api/v1/support/business-hours/schedules/${encodeURIComponent(scheduleId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch schedule (${res.status})`);
        }
        return await res.json();
    },

    async createBusinessSchedule(data) {
        const res = await fetch('/api/v1/support/business-hours/schedules', {
            method: 'POST',
            headers: { ...getAuthHeaders(), 'Content-Type': 'application/json' },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create schedule (${res.status})`);
        }
        return await res.json();
    },

    async updateBusinessSchedule(id, data) {
        const res = await fetch(`/api/v1/support/business-hours/schedules/${encodeURIComponent(id)}`, {
            method: 'PUT',
            headers: { ...getAuthHeaders(), 'Content-Type': 'application/json' },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update schedule (${res.status})`);
        }
        return await res.json();
    },

    async activateBusinessSchedule(id) {
        const res = await fetch(`/api/v1/support/business-hours/schedules/${encodeURIComponent(id)}/activate`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to activate schedule (${res.status})`);
        }
        return await res.json();
    },

    async deactivateBusinessSchedule(id) {
        const res = await fetch(`/api/v1/support/business-hours/schedules/${encodeURIComponent(id)}/deactivate`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to deactivate schedule (${res.status})`);
        }
        return await res.json();
    },

    async getHolidayCalendars(tenantId = null) {
        const query = tenantId ? `?tenantId=${encodeURIComponent(tenantId)}` : '';
        const res = await fetch(`/api/v1/support/business-hours/calendars${query}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch holiday calendars (${res.status})`);
        }
        return await res.json();
    },

    async getHolidayCalendar(calendarId) {
        const res = await fetch(`/api/v1/support/business-hours/calendars/${encodeURIComponent(calendarId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch calendar (${res.status})`);
        }
        return await res.json();
    },

    async createHolidayCalendar(data) {
        const res = await fetch('/api/v1/support/business-hours/calendars', {
            method: 'POST',
            headers: { ...getAuthHeaders(), 'Content-Type': 'application/json' },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create calendar (${res.status})`);
        }
        return await res.json();
    },

    async updateHolidayCalendar(id, data) {
        const res = await fetch(`/api/v1/support/business-hours/calendars/${encodeURIComponent(id)}`, {
            method: 'PUT',
            headers: { ...getAuthHeaders(), 'Content-Type': 'application/json' },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update calendar (${res.status})`);
        }
        return await res.json();
    },

    async addHoliday(calendarId, data) {
        const res = await fetch(`/api/v1/support/business-hours/calendars/${encodeURIComponent(calendarId)}/holidays`, {
            method: 'POST',
            headers: { ...getAuthHeaders(), 'Content-Type': 'application/json' },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to add holiday (${res.status})`);
        }
        return await res.json();
    },

    async removeHoliday(calendarId, holidayId) {
        const res = await fetch(`/api/v1/support/business-hours/calendars/${encodeURIComponent(calendarId)}/holidays/${encodeURIComponent(holidayId)}`, {
            method: 'DELETE',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to remove holiday (${res.status})`);
        }
        return await res.json();
    },

    async previewBusinessTime(data) {
        const res = await fetch('/api/v1/support/business-hours/calculate/preview', {
            method: 'POST',
            headers: { ...getAuthHeaders(), 'Content-Type': 'application/json' },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to preview business time (${res.status})`);
        }
        return await res.json();
    },

    async getTicketSlaClocks(ticketReference) {
        const res = await fetch(`/api/v1/support/sla/clocks/tickets/${encodeURIComponent(ticketReference)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch ticket SLA clocks (${res.status})`);
        }
        return await res.json();
    },

    async getSlaClock(clockId) {
        const res = await fetch(`/api/v1/support/sla/clocks/${encodeURIComponent(clockId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch clock (${res.status})`);
        }
        return await res.json();
    },

    async transitionSlaClock(clockId, targetState, reason = '') {
        const res = await fetch(`/api/v1/support/sla/clocks/${encodeURIComponent(clockId)}/transition`, {
            method: 'POST',
            headers: { ...getAuthHeaders(), 'Content-Type': 'application/json' },
            body: JSON.stringify({ targetState, reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to transition SLA clock (${res.status})`);
        }
        return await res.json();
    },

    async initializeTicketSlaClocks(ticketReference) {
        const res = await fetch(`/api/v1/support/sla/clocks/initialize/${encodeURIComponent(ticketReference)}`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to initialize SLA clocks (${res.status})`);
        }
        return await res.json();
    },

    async getSlaClockTransitions(clockId) {
        const res = await fetch(`/api/v1/support/sla/clocks/${encodeURIComponent(clockId)}/transitions`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch clock transitions (${res.status})`);
        }
        return await res.json();
    },

    // Module 48: First-Response, Resolution Deadline & SLA Breach Detection
    async getTicketSlaDeadlines(ticketReference) {
        const res = await fetch(`/api/v1/support/sla/deadlines/${encodeURIComponent(ticketReference)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch ticket SLA deadlines (${res.status})`);
        }
        return await res.json();
    },

    async listSlaDeadlines(params = {}) {
        const q = new URLSearchParams(params).toString();
        const res = await fetch(`/api/v1/support/sla/deadlines${q ? '?' + q : ''}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to list SLA deadlines (${res.status})`);
        }
        return await res.json();
    },

    async recalculateSlaDeadlines(ticketReference, reason = 'MANUAL_RECALCULATION') {
        const res = await fetch(`/api/v1/support/sla/deadlines/${encodeURIComponent(ticketReference)}/recalculate`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to recalculate SLA deadlines (${res.status})`);
        }
        return await res.json();
    },

    async getSlaDeadlineHistory(ticketReference) {
        const res = await fetch(`/api/v1/support/sla/deadlines/${encodeURIComponent(ticketReference)}/history`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch SLA deadline history (${res.status})`);
        }
        return await res.json();
    },

    async getSlaBreaches(params = {}) {
        const q = new URLSearchParams(params).toString();
        const res = await fetch(`/api/v1/support/sla/breaches${q ? '?' + q : ''}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to list SLA breaches (${res.status})`);
        }
        return await res.json();
    },

    async getSlaBreach(breachId) {
        const res = await fetch(`/api/v1/support/sla/breaches/${encodeURIComponent(breachId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch SLA breach (${res.status})`);
        }
        return await res.json();
    },

    async evaluateSlaBreaches(asOfTime = null) {
        const q = asOfTime ? `?asOfTime=${encodeURIComponent(asOfTime)}` : '';
        const res = await fetch(`/api/v1/support/sla/breaches/evaluate${q}`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to evaluate SLA breaches (${res.status})`);
        }
        return await res.json();
    },

    async evaluateTicketSlaBreaches(ticketReference, asOfTime = null) {
        const q = asOfTime ? `?asOfTime=${encodeURIComponent(asOfTime)}` : '';
        const res = await fetch(`/api/v1/support/sla/breaches/evaluate/${encodeURIComponent(ticketReference)}${q}`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to evaluate ticket SLA breaches (${res.status})`);
        }
        return await res.json();
    },

    // Module 49: Escalation Service, Multi-Level Routing & Ownership Transfer
    async getEscalationPolicies(params = {}) {
        const q = new URLSearchParams(params).toString();
        const res = await fetch(`/api/v1/support/escalations/policies${q ? '?' + q : ''}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch escalation policies (${res.status})`);
        }
        return await res.json();
    },

    async getEscalationPolicy(policyId) {
        const res = await fetch(`/api/v1/support/escalations/policies/${encodeURIComponent(policyId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch escalation policy (${res.status})`);
        }
        return await res.json();
    },

    async createEscalationPolicy(payload) {
        const res = await fetch(`/api/v1/support/escalations/policies`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create escalation policy (${res.status})`);
        }
        return await res.json();
    },

    async validateEscalationPolicy(policyId) {
        const res = await fetch(`/api/v1/support/escalations/policies/${encodeURIComponent(policyId)}/validate`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to validate escalation policy (${res.status})`);
        }
        return await res.json();
    },

    async activateEscalationPolicy(policyId) {
        const res = await fetch(`/api/v1/support/escalations/policies/${encodeURIComponent(policyId)}/activate`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to activate escalation policy (${res.status})`);
        }
        return await res.json();
    },

    async deactivateEscalationPolicy(policyId) {
        const res = await fetch(`/api/v1/support/escalations/policies/${encodeURIComponent(policyId)}/deactivate`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to deactivate escalation policy (${res.status})`);
        }
        return await res.json();
    },

    async getTicketEscalations(ticketReference) {
        const res = await fetch(`/api/v1/support/escalations/tickets/${encodeURIComponent(ticketReference)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch ticket escalations (${res.status})`);
        }
        return await res.json();
    },

    async getEscalationHistory(escalationId) {
        const res = await fetch(`/api/v1/support/escalations/${encodeURIComponent(escalationId)}/history`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch escalation history (${res.status})`);
        }
        return await res.json();
    },

    async triggerEscalation(payload) {
        const res = await fetch(`/api/v1/support/escalations/trigger`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to trigger escalation (${res.status})`);
        }
        return await res.json();
    },

    async acknowledgeEscalation(escalationId, reason = null) {
        const res = await fetch(`/api/v1/support/escalations/${encodeURIComponent(escalationId)}/acknowledge`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to acknowledge escalation (${res.status})`);
        }
        return await res.json();
    },

    async advanceEscalation(escalationId, reason = null) {
        const res = await fetch(`/api/v1/support/escalations/${encodeURIComponent(escalationId)}/advance`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to advance escalation (${res.status})`);
        }
        return await res.json();
    },

    async cancelEscalation(escalationId, reason = null) {
        const res = await fetch(`/api/v1/support/escalations/${encodeURIComponent(escalationId)}/cancel`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to cancel escalation (${res.status})`);
        }
        return await res.json();
    },

    // Module 50: SLA Compliance Analytics, Breach Investigation & Corrective Actions
    async getSlaComplianceOverview(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.period) params.append('period', criteria.period);
        if (criteria.fromTime) params.append('fromTime', criteria.fromTime);
        if (criteria.toTime) params.append('toTime', criteria.toTime);
        if (criteria.companyId) params.append('companyId', criteria.companyId);

        const res = await fetch(`/api/v1/support/sla/compliance/overview?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch SLA compliance overview (${res.status})`);
        }
        return await res.json();
    },

    async getSlaBreachReport(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.period) params.append('period', criteria.period);
        if (criteria.fromTime) params.append('fromTime', criteria.fromTime);
        if (criteria.toTime) params.append('toTime', criteria.toTime);
        if (criteria.companyId) params.append('companyId', criteria.companyId);
        if (criteria.queueId) params.append('queueId', criteria.queueId);
        if (criteria.priority) params.append('priority', criteria.priority);
        if (criteria.page !== undefined) params.append('page', criteria.page);
        if (criteria.size !== undefined) params.append('size', criteria.size);

        const res = await fetch(`/api/v1/support/sla/compliance/breaches?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch SLA breach report (${res.status})`);
        }
        return await res.json();
    },

    async exportSlaComplianceReport(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.period) params.append('period', criteria.period);
        if (criteria.fromTime) params.append('fromTime', criteria.fromTime);
        if (criteria.toTime) params.append('toTime', criteria.toTime);
        if (criteria.companyId) params.append('companyId', criteria.companyId);
        if (criteria.format) params.append('format', criteria.format);

        const res = await fetch(`/api/v1/support/sla/compliance/export?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to export SLA compliance report (${res.status})`);
        }
        return await res.json();
    },

    async getBreachInvestigations(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.status) params.append('status', criteria.status);
        if (criteria.cause) params.append('cause', criteria.cause);
        if (criteria.ticketReference) params.append('ticketReference', criteria.ticketReference);
        if (criteria.companyId) params.append('companyId', criteria.companyId);
        if (criteria.page !== undefined) params.append('page', criteria.page);
        if (criteria.size !== undefined) params.append('size', criteria.size);

        const res = await fetch(`/api/v1/support/sla/investigations?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch breach investigations (${res.status})`);
        }
        return await res.json();
    },

    async getBreachInvestigation(id) {
        const res = await fetch(`/api/v1/support/sla/investigations/${encodeURIComponent(id)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch investigation (${res.status})`);
        }
        return await res.json();
    },

    async getBreachInvestigationByBreach(breachId) {
        const res = await fetch(`/api/v1/support/sla/investigations/by-breach/${encodeURIComponent(breachId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            if (res.status === 404) return null;
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch investigation for breach (${res.status})`);
        }
        return await res.json();
    },

    async createBreachInvestigation(payload) {
        const res = await fetch('/api/v1/support/sla/investigations', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create breach investigation (${res.status})`);
        }
        return await res.json();
    },

    async updateBreachInvestigation(id, payload) {
        const res = await fetch(`/api/v1/support/sla/investigations/${encodeURIComponent(id)}`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update breach investigation (${res.status})`);
        }
        return await res.json();
    },

    async assignInvestigator(id, payload) {
        const res = await fetch(`/api/v1/support/sla/investigations/${encodeURIComponent(id)}/assign`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to assign investigator (${res.status})`);
        }
        return await res.json();
    },

    async reviewBreachInvestigation(id, payload) {
        const res = await fetch(`/api/v1/support/sla/investigations/${encodeURIComponent(id)}/review`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to review breach investigation (${res.status})`);
        }
        return await res.json();
    },

    async completeBreachInvestigation(id, notes = 'Completed') {
        const res = await fetch(`/api/v1/support/sla/investigations/${encodeURIComponent(id)}/complete`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ notes })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to complete breach investigation (${res.status})`);
        }
        return await res.json();
    },

    async cancelBreachInvestigation(id, reason = 'Cancelled') {
        const res = await fetch(`/api/v1/support/sla/investigations/${encodeURIComponent(id)}/cancel`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to cancel breach investigation (${res.status})`);
        }
        return await res.json();
    },

    async getBreachInvestigationHistory(id) {
        const res = await fetch(`/api/v1/support/sla/investigations/${encodeURIComponent(id)}/history`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch investigation history (${res.status})`);
        }
        return await res.json();
    },

    async getCorrectiveActions(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.status) params.append('status', criteria.status);
        if (criteria.priority) params.append('priority', criteria.priority);
        if (criteria.category) params.append('category', criteria.category);
        if (criteria.ownerUserId) params.append('ownerUserId', criteria.ownerUserId);
        if (criteria.investigationId) params.append('investigationId', criteria.investigationId);
        if (criteria.overdueOnly !== undefined) params.append('overdueOnly', criteria.overdueOnly);
        if (criteria.companyId) params.append('companyId', criteria.companyId);
        if (criteria.page !== undefined) params.append('page', criteria.page);
        if (criteria.size !== undefined) params.append('size', criteria.size);

        const res = await fetch(`/api/v1/support/sla/corrective-actions?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch corrective actions (${res.status})`);
        }
        return await res.json();
    },

    async getCorrectiveAction(id) {
        const res = await fetch(`/api/v1/support/sla/corrective-actions/${encodeURIComponent(id)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch corrective action (${res.status})`);
        }
        return await res.json();
    },

    async getCorrectiveActionsForInvestigation(investigationId) {
        const res = await fetch(`/api/v1/support/sla/corrective-actions/by-investigation/${encodeURIComponent(investigationId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch actions for investigation (${res.status})`);
        }
        return await res.json();
    },

    async createCorrectiveAction(payload) {
        const res = await fetch('/api/v1/support/sla/corrective-actions', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create corrective action (${res.status})`);
        }
        return await res.json();
    },

    async updateCorrectiveAction(id, payload) {
        const res = await fetch(`/api/v1/support/sla/corrective-actions/${encodeURIComponent(id)}`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update corrective action (${res.status})`);
        }
        return await res.json();
    },

    async updateCorrectiveActionProgress(id, payload) {
        const res = await fetch(`/api/v1/support/sla/corrective-actions/${encodeURIComponent(id)}/progress`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update corrective action progress (${res.status})`);
        }
        return await res.json();
    },

    async completeCorrectiveAction(id, payload) {
        const res = await fetch(`/api/v1/support/sla/corrective-actions/${encodeURIComponent(id)}/complete`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to complete corrective action (${res.status})`);
        }
        return await res.json();
    },

    async verifyCorrectiveAction(id, payload) {
        const res = await fetch(`/api/v1/support/sla/corrective-actions/${encodeURIComponent(id)}/verify`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to verify corrective action (${res.status})`);
        }
        return await res.json();
    },

    async reopenCorrectiveAction(id, reason = 'Reopened') {
        const res = await fetch(`/api/v1/support/sla/corrective-actions/${encodeURIComponent(id)}/reopen`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to reopen corrective action (${res.status})`);
        }
        return await res.json();
    },

    async cancelCorrectiveAction(id, reason = 'Cancelled') {
        const res = await fetch(`/api/v1/support/sla/corrective-actions/${encodeURIComponent(id)}/cancel`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ reason })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to cancel corrective action (${res.status})`);
        }
        return await res.json();
    },

    async getCorrectiveActionHistory(id) {
        const res = await fetch(`/api/v1/support/sla/corrective-actions/${encodeURIComponent(id)}/history`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch corrective action history (${res.status})`);
        }
        return await res.json();
    },

    // Module 51: Support Administration Service & Centralized Configuration Governance
    async getSupportAdminOverview() {
        const res = await fetch('/api/v1/support/admin/config/overview', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch support administration overview (${res.status})`);
        }
        return await res.json();
    },

    async getSupportAdminDomains() {
        const res = await fetch('/api/v1/support/admin/config/domains', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch support configuration domains (${res.status})`);
        }
        return await res.json();
    },

    async getSupportAdminDomain(domainCode) {
        const res = await fetch(`/api/v1/support/admin/config/domains/${encodeURIComponent(domainCode)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch domain metadata (${res.status})`);
        }
        return await res.json();
    },

    async validateSupportConfig(payload) {
        const res = await fetch('/api/v1/support/admin/config/validate', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to validate configuration (${res.status})`);
        }
        return await res.json();
    },

    async executeSupportAdminOperation(payload) {
        const res = await fetch('/api/v1/support/admin/config/operations', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to execute administrative operation (${res.status})`);
        }
        return await res.json();
    },

    async getSupportAdminAudit(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.domain) params.append('domain', criteria.domain);
        if (criteria.scopeId) params.append('scopeId', criteria.scopeId);
        if (criteria.page !== undefined) params.append('page', criteria.page);
        if (criteria.size !== undefined) params.append('size', criteria.size);

        const res = await fetch(`/api/v1/support/admin/config/audit?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch administrative audit logs (${res.status})`);
        }
        return await res.json();
    },

    // =========================================================================
    // Module 52: Support Team, Department & Specialist Queue Management
    // =========================================================================
    async getSupportDepartments(params = {}) {
        const query = new URLSearchParams();
        if (params.status) query.append('status', params.status);
        if (params.scopeType) query.append('scopeType', params.scopeType);
        if (params.search) query.append('search', params.search);

        const res = await fetch(`/api/v1/support/departments?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch support departments (${res.status})`);
        }
        return await res.json();
    },

    async getSupportDepartment(departmentId) {
        const res = await fetch(`/api/v1/support/departments/${encodeURIComponent(departmentId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch department (${res.status})`);
        }
        return await res.json();
    },

    async getSupportDepartmentSummary() {
        const res = await fetch('/api/v1/support/departments/summary', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch department summary (${res.status})`);
        }
        return await res.json();
    },

    async createSupportDepartment(payload) {
        const res = await fetch('/api/v1/support/departments', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create department (${res.status})`);
        }
        return await res.json();
    },

    async updateSupportDepartment(departmentId, payload) {
        const res = await fetch(`/api/v1/support/departments/${encodeURIComponent(departmentId)}`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update department (${res.status})`);
        }
        return await res.json();
    },

    async updateSupportDepartmentStatus(departmentId, payload) {
        const res = await fetch(`/api/v1/support/departments/${encodeURIComponent(departmentId)}/status`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update department status (${res.status})`);
        }
        return await res.json();
    },

    async getDepartmentTeams(departmentId) {
        const res = await fetch(`/api/v1/support/departments/${encodeURIComponent(departmentId)}/teams`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch department teams (${res.status})`);
        }
        return await res.json();
    },

    async getDepartmentQueues(departmentId) {
        const res = await fetch(`/api/v1/support/departments/${encodeURIComponent(departmentId)}/queues`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch department queues (${res.status})`);
        }
        return await res.json();
    },

    async getSupportTeams(params = {}) {
        const query = new URLSearchParams();
        if (params.status) query.append('status', params.status);
        if (params.scopeType) query.append('scopeType', params.scopeType);
        if (params.department) query.append('department', params.department);

        const res = await fetch(`/api/v1/support/teams?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch support teams (${res.status})`);
        }
        return await res.json();
    },

    async getSupportTeam(teamId) {
        const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch team (${res.status})`);
        }
        return await res.json();
    },

    async getSupportTeamSummary() {
        const res = await fetch('/api/v1/support/teams/summary', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch team summary (${res.status})`);
        }
        return await res.json();
    },

    async createSupportTeam(payload) {
        const res = await fetch('/api/v1/support/teams', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create team (${res.status})`);
        }
        return await res.json();
    },

    async updateSupportTeam(teamId, payload) {
        const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update team (${res.status})`);
        }
        return await res.json();
    },

    async updateSupportTeamStatus(teamId, payload) {
        const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}/status`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update team status (${res.status})`);
        }
        return await res.json();
    },

    async getSupportTeamMembers(teamId, status = null) {
        const query = status ? `?status=${encodeURIComponent(status)}` : '';
        const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}/members${query}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch team members (${res.status})`);
        }
        return await res.json();
    },

    async addSupportTeamMember(teamId, payload) {
        const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}/members`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to add team member (${res.status})`);
        }
        return await res.json();
    },

    async updateSupportTeamMemberStatus(teamId, membershipId, payload) {
        const res = await fetch(`/api/v1/support/teams/${encodeURIComponent(teamId)}/members/${encodeURIComponent(membershipId)}/status`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update member status (${res.status})`);
        }
        return await res.json();
    },

    async getSupportQueues(params = {}) {
        const query = new URLSearchParams();
        if (params.companyId) query.append('companyId', params.companyId);
        if (params.enabledOnly !== undefined) query.append('enabledOnly', params.enabledOnly);

        const res = await fetch(`/api/v1/support/queues?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch queues (${res.status})`);
        }
        return await res.json();
    },

    async getSupportQueue(queueId) {
        const res = await fetch(`/api/v1/support/queues/${encodeURIComponent(queueId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch queue (${res.status})`);
        }
        return await res.json();
    },

    async createSupportQueue(payload) {
        const res = await fetch('/api/v1/support/queues', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create queue (${res.status})`);
        }
        return await res.json();
    },

    async updateSupportQueue(queueId, payload) {
        const res = await fetch(`/api/v1/support/queues/${encodeURIComponent(queueId)}`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update queue (${res.status})`);
        }
        return await res.json();
    },

    async disableSupportQueue(queueId) {
        const res = await fetch(`/api/v1/support/queues/${encodeURIComponent(queueId)}`, {
            method: 'DELETE',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to disable queue (${res.status})`);
        }
        return true;
    },

    async getSupportQueueMembers(queueId) {
        const res = await fetch(`/api/v1/support/queues/${encodeURIComponent(queueId)}/members`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch queue members (${res.status})`);
        }
        return await res.json();
    },

    async addSupportQueueMember(queueId, payload) {
        const res = await fetch(`/api/v1/support/queues/${encodeURIComponent(queueId)}/members`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to add queue member (${res.status})`);
        }
        return await res.json();
    },

    async removeSupportQueueMember(queueId, userId) {
        const res = await fetch(`/api/v1/support/queues/${encodeURIComponent(queueId)}/members/${encodeURIComponent(userId)}`, {
            method: 'DELETE',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to remove queue member (${res.status})`);
        }
        return true;
    },

    // Module 53: Support Manager Workspace & Operational Control
    async getManagerDashboardSummary(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.companyScope) params.append('companyScope', criteria.companyScope);
        const res = await fetch(`/api/v1/support/manager/dashboard/summary?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch manager dashboard summary (${res.status})`);
        }
        return await res.json();
    },

    async getManagerTeamsOverview(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.departmentId) params.append('departmentId', criteria.departmentId);
        if (criteria.companyScope) params.append('companyScope', criteria.companyScope);
        const res = await fetch(`/api/v1/support/manager/teams/overview?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch manager teams overview (${res.status})`);
        }
        return await res.json();
    },

    async getManagerQueuesOverview(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.departmentId) params.append('departmentId', criteria.departmentId);
        if (criteria.companyScope) params.append('companyScope', criteria.companyScope);
        const res = await fetch(`/api/v1/support/manager/queues/overview?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch manager queues overview (${res.status})`);
        }
        return await res.json();
    },

    async getManagerAttentionItems(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.departmentId) params.append('departmentId', criteria.departmentId);
        if (criteria.priority) params.append('priority', criteria.priority);
        if (criteria.itemType) params.append('itemType', criteria.itemType);
        if (criteria.companyScope) params.append('companyScope', criteria.companyScope);
        const res = await fetch(`/api/v1/support/manager/attention?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch manager attention items (${res.status})`);
        }
        return await res.json();
    },

    async getManagerActivity(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.limit !== undefined) params.append('limit', criteria.limit);
        if (criteria.companyScope) params.append('companyScope', criteria.companyScope);
        const res = await fetch(`/api/v1/support/manager/activity?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch manager activity feed (${res.status})`);
        }
        return await res.json();
    },

    async getManagerThresholds(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.scopeType) params.append('scopeType', criteria.scopeType);
        if (criteria.scopeId) params.append('scopeId', criteria.scopeId);
        const res = await fetch(`/api/v1/support/manager/thresholds?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch manager thresholds (${res.status})`);
        }
        return await res.json();
    },

    async updateManagerThresholds(data, criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.scopeType) params.append('scopeType', criteria.scopeType);
        if (criteria.scopeId) params.append('scopeId', criteria.scopeId);
        const res = await fetch(`/api/v1/support/manager/thresholds?${params.toString()}`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update manager thresholds (${res.status})`);
        }
        return await res.json();
    },

    async getManagerSavedViews() {
        const res = await fetch('/api/v1/support/manager/views', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch manager saved views (${res.status})`);
        }
        return await res.json();
    },

    async createManagerSavedView(data) {
        const res = await fetch('/api/v1/support/manager/views', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create manager saved view (${res.status})`);
        }
        return await res.json();
    },

    async deleteManagerSavedView(viewId) {
        const res = await fetch(`/api/v1/support/manager/views/${encodeURIComponent(viewId)}`, {
            method: 'DELETE',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to delete manager saved view (${res.status})`);
        }
        return true;
    },

    // Module 54: Workload Balancing, Skill-Based Routing & Capacity Planning
    async getCapacityOverview(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.teamId) params.append('teamId', criteria.teamId);
        if (criteria.queueId) params.append('queueId', criteria.queueId);
        const res = await fetch(`/api/v1/support/capacity/overview?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch capacity overview (${res.status})`);
        }
        return await res.json();
    },

    async getAgentCapacities(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.teamId) params.append('teamId', criteria.teamId);
        if (criteria.queueId) params.append('queueId', criteria.queueId);
        if (criteria.status) params.append('status', criteria.status);
        const res = await fetch(`/api/v1/support/capacity/agents?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch agent capacities (${res.status})`);
        }
        return await res.json();
    },

    async getTeamCapacities(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.departmentId) params.append('departmentId', criteria.departmentId);
        const res = await fetch(`/api/v1/support/capacity/teams?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch team capacities (${res.status})`);
        }
        return await res.json();
    },

    async getQueueCapacities(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.departmentId) params.append('departmentId', criteria.departmentId);
        const res = await fetch(`/api/v1/support/capacity/queues?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch queue capacities (${res.status})`);
        }
        return await res.json();
    },

    async getCapacityShortages(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.queueId) params.append('queueId', criteria.queueId);
        const res = await fetch(`/api/v1/support/capacity/shortages?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch capacity shortages (${res.status})`);
        }
        return await res.json();
    },

    async getRoutingPolicies(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.activeOnly !== undefined) params.append('activeOnly', criteria.activeOnly);
        const res = await fetch(`/api/v1/support/routing/policies?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch routing policies (${res.status})`);
        }
        return await res.json();
    },

    async getRoutingPolicy(id) {
        const res = await fetch(`/api/v1/support/routing/policies/${encodeURIComponent(id)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch routing policy (${res.status})`);
        }
        return await res.json();
    },

    async createRoutingPolicy(data) {
        const res = await fetch('/api/v1/support/routing/policies', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create routing policy (${res.status})`);
        }
        return await res.json();
    },

    async updateRoutingPolicy(id, data) {
        const res = await fetch(`/api/v1/support/routing/policies/${encodeURIComponent(id)}`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update routing policy (${res.status})`);
        }
        return await res.json();
    },

    async updateRoutingPolicyStatus(id, active) {
        const res = await fetch(`/api/v1/support/routing/policies/${encodeURIComponent(id)}/status`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ active })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update routing policy status (${res.status})`);
        }
        return await res.json();
    },

    async getSkillCoverage(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.teamId) params.append('teamId', criteria.teamId);
        const res = await fetch(`/api/v1/support/routing/skill-coverage?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch skill coverage (${res.status})`);
        }
        return await res.json();
    },

    async previewTicketRouting(data, criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.policyCode) params.append('policyCode', criteria.policyCode);
        const res = await fetch(`/api/v1/support/routing/preview?${params.toString()}`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to preview ticket routing (${res.status})`);
        }
        return await res.json();
    },

    async executeTicketRouting(ticketRef, criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.policyCode) params.append('policyCode', criteria.policyCode);
        if (criteria.assigneeAgentId) params.append('assigneeAgentId', criteria.assigneeAgentId);
        const res = await fetch(`/api/v1/support/routing/tickets/${encodeURIComponent(ticketRef)}/route?${params.toString()}`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to execute ticket routing (${res.status})`);
        }
        return await res.json();
    },

    async getRoutingDecisions(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.ticketReference) params.append('ticketReference', criteria.ticketReference);
        if (criteria.agentId) params.append('agentId', criteria.agentId);
        if (criteria.limit) params.append('limit', criteria.limit);
        const res = await fetch(`/api/v1/support/routing/decisions?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch routing decisions (${res.status})`);
        }
        return await res.json();
    },

    // Module 55: Workflow Configuration, Configuration Versioning & Administrative Audit
    async getWorkflowConfigurationsOverview(companyScope) {
        const params = new URLSearchParams();
        if (companyScope) params.append('companyScope', companyScope);
        const res = await fetch(`/api/v1/support/admin/configurations/overview?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch workflow configurations overview (${res.status})`);
        }
        return await res.json();
    },

    async getWorkflowConfigurations(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.configType) params.append('configType', criteria.configType);
        if (criteria.lifecycleState) params.append('lifecycleState', criteria.lifecycleState);
        if (criteria.companyScope) params.append('companyScope', criteria.companyScope);
        const res = await fetch(`/api/v1/support/admin/configurations?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch workflow configurations (${res.status})`);
        }
        return await res.json();
    },

    async getWorkflowConfiguration(configId) {
        const res = await fetch(`/api/v1/support/admin/configurations/${encodeURIComponent(configId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch configuration (${res.status})`);
        }
        return await res.json();
    },

    async createWorkflowConfiguration(data) {
        const res = await fetch('/api/v1/support/admin/configurations', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create configuration (${res.status})`);
        }
        return await res.json();
    },

    async updateWorkflowDraft(configId, data) {
        const res = await fetch(`/api/v1/support/admin/configurations/${encodeURIComponent(configId)}/draft`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update draft (${res.status})`);
        }
        return await res.json();
    },

    async validateWorkflowDraft(configId, data = {}) {
        const res = await fetch(`/api/v1/support/admin/configurations/${encodeURIComponent(configId)}/validate`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to validate draft (${res.status})`);
        }
        return await res.json();
    },

    async publishWorkflowConfiguration(configId, data) {
        const res = await fetch(`/api/v1/support/admin/configurations/${encodeURIComponent(configId)}/publish`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to publish configuration (${res.status})`);
        }
        return await res.json();
    },

    async getWorkflowVersions(configId) {
        const res = await fetch(`/api/v1/support/admin/configurations/${encodeURIComponent(configId)}/versions`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch versions (${res.status})`);
        }
        return await res.json();
    },

    async getWorkflowVersionDetail(configId, versionNumber) {
        const res = await fetch(`/api/v1/support/admin/configurations/${encodeURIComponent(configId)}/versions/${versionNumber}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch version detail (${res.status})`);
        }
        return await res.json();
    },

    async compareWorkflowVersions(configId, sourceVersion, targetVersion) {
        const params = new URLSearchParams();
        params.append('sourceVersion', sourceVersion);
        if (targetVersion !== undefined && targetVersion !== null) params.append('targetVersion', targetVersion);
        const res = await fetch(`/api/v1/support/admin/configurations/${encodeURIComponent(configId)}/compare?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to compare versions (${res.status})`);
        }
        return await res.json();
    },

    async restoreWorkflowVersion(configId, versionNumber, data) {
        const res = await fetch(`/api/v1/support/admin/configurations/${encodeURIComponent(configId)}/versions/${versionNumber}/restore`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to restore version (${res.status})`);
        }
        return await res.json();
    },

    async archiveWorkflowConfiguration(configId) {
        const res = await fetch(`/api/v1/support/admin/configurations/${encodeURIComponent(configId)}/archive`, {
            method: 'PUT',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to archive configuration (${res.status})`);
        }
        return await res.json();
    },

    async getWorkflowAuditLogs(criteria = {}) {
        const params = new URLSearchParams();
        if (criteria.configId) params.append('configId', criteria.configId);
        if (criteria.action) params.append('action', criteria.action);
        if (criteria.actor) params.append('actor', criteria.actor);
        if (criteria.page !== undefined) params.append('page', criteria.page);
        if (criteria.size !== undefined) params.append('size', criteria.size);
        if (criteria.companyScope) params.append('companyScope', criteria.companyScope);
        const res = await fetch(`/api/v1/support/admin/configuration-audit?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch configuration audit logs (${res.status})`);
        }
        return await res.json();
    },

    // Module 56: Knowledge Base Service & Article Lifecycle Management
    async getKnowledgeBaseOverview(companyScope) {
        const params = new URLSearchParams();
        if (companyScope) params.append('companyScope', companyScope);
        const res = await fetch(`/api/v1/support/admin/knowledge/articles/overview?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch knowledge base overview (${res.status})`);
        }
        return await res.json();
    },

    async getPublishedKnowledgeArticles(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.query) queryParams.append('query', params.query);
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        const res = await fetch(`/api/v1/support/knowledge/articles?${queryParams.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch published articles (${res.status})`);
        }
        return await res.json();
    },

    async getPublishedKnowledgeArticle(identifier) {
        const res = await fetch(`/api/v1/support/knowledge/articles/${encodeURIComponent(identifier)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch published article (${res.status})`);
        }
        return await res.json();
    },

    async getManagementKnowledgeArticles(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.query) queryParams.append('query', params.query);
        if (params.lifecycleState) queryParams.append('lifecycleState', params.lifecycleState);
        if (params.visibilityScope) queryParams.append('visibilityScope', params.visibilityScope);
        if (params.articleType) queryParams.append('articleType', params.articleType);
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        const res = await fetch(`/api/v1/support/admin/knowledge/articles?${queryParams.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch management articles (${res.status})`);
        }
        return await res.json();
    },

    async getManagementKnowledgeArticle(articleId) {
        const res = await fetch(`/api/v1/support/admin/knowledge/articles/${encodeURIComponent(articleId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch management article (${res.status})`);
        }
        return await res.json();
    },

    async createKnowledgeArticle(data) {
        const res = await fetch('/api/v1/support/admin/knowledge/articles', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create knowledge article (${res.status})`);
        }
        return await res.json();
    },

    async updateKnowledgeArticle(articleId, data) {
        const res = await fetch(`/api/v1/support/admin/knowledge/articles/${encodeURIComponent(articleId)}`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update knowledge article (${res.status})`);
        }
        return await res.json();
    },

    async previewKnowledgeArticle(articleId) {
        const res = await fetch(`/api/v1/support/admin/knowledge/articles/${encodeURIComponent(articleId)}/preview`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to preview knowledge article (${res.status})`);
        }
        return await res.json();
    },

    async publishKnowledgeArticle(articleId) {
        const res = await fetch(`/api/v1/support/admin/knowledge/articles/${encodeURIComponent(articleId)}/publish`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to publish knowledge article (${res.status})`);
        }
        return await res.json();
    },

    async unpublishKnowledgeArticle(articleId) {
        const res = await fetch(`/api/v1/support/admin/knowledge/articles/${encodeURIComponent(articleId)}/unpublish`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to unpublish knowledge article (${res.status})`);
        }
        return await res.json();
    },

    async archiveKnowledgeArticle(articleId) {
        const res = await fetch(`/api/v1/support/admin/knowledge/articles/${encodeURIComponent(articleId)}/archive`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to archive knowledge article (${res.status})`);
        }
        return await res.json();
    },

    // Module 57: Knowledge Categories, Article Versioning & Publishing Approval
    async getReaderKnowledgeCategories() {
        const res = await fetch('/api/v1/support/knowledge/categories', {
            headers: getAuthHeaders()
        });
        if (!res.ok) return [];
        return await res.json();
    },

    async getAdminKnowledgeCategories(flat = false) {
        const res = await fetch(`/api/v1/support/admin/knowledge/categories?flat=${flat}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) return [];
        return await res.json();
    },

    async getKnowledgeCategoryDetail(categoryId) {
        const res = await fetch(`/api/v1/support/admin/knowledge/categories/${encodeURIComponent(categoryId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch category detail (${res.status})`);
        }
        return await res.json();
    },

    async createKnowledgeCategory(data) {
        const res = await fetch('/api/v1/support/admin/knowledge/categories', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create category (${res.status})`);
        }
        return await res.json();
    },

    async updateKnowledgeCategory(categoryId, data) {
        const res = await fetch(`/api/v1/support/admin/knowledge/categories/${encodeURIComponent(categoryId)}`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update category (${res.status})`);
        }
        return await res.json();
    },

    async getArticleRevisions(articleId, page = 0, size = 15) {
        const res = await fetch(`/api/v1/support/admin/knowledge/articles/${encodeURIComponent(articleId)}/versions?page=${page}&size=${size}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) return { content: [] };
        return await res.json();
    },

    async getArticleRevisionDetail(articleId, revNumber) {
        const res = await fetch(`/api/v1/support/admin/knowledge/articles/${encodeURIComponent(articleId)}/versions/${encodeURIComponent(revNumber)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch revision detail (${res.status})`);
        }
        return await res.json();
    },

    async compareArticleRevisions(articleId, sourceRev, targetRev) {
        const res = await fetch(`/api/v1/support/admin/knowledge/articles/${encodeURIComponent(articleId)}/versions/compare?sourceRevision=${sourceRev}&targetRevision=${targetRev}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to compare revisions (${res.status})`);
        }
        return await res.json();
    },

    async restoreArticleRevision(articleId, revNumber) {
        const res = await fetch(`/api/v1/support/admin/knowledge/articles/${encodeURIComponent(articleId)}/versions/${encodeURIComponent(revNumber)}/restore`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to restore revision (${res.status})`);
        }
        return await res.json();
    },

    async submitArticleApproval(articleId, data) {
        const res = await fetch(`/api/v1/support/admin/knowledge/articles/${encodeURIComponent(articleId)}/approval-requests`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to submit approval request (${res.status})`);
        }
        return await res.json();
    },

    async getArticleApprovalRequests(state = null, page = 0, size = 15) {
        let url = `/api/v1/support/admin/knowledge/approval-requests?page=${page}&size=${size}`;
        if (state) url += `&state=${encodeURIComponent(state)}`;
        const res = await fetch(url, {
            headers: getAuthHeaders()
        });
        if (!res.ok) return { content: [] };
        return await res.json();
    },

    async getArticleApprovalRequestDetail(requestId) {
        const res = await fetch(`/api/v1/support/admin/knowledge/approval-requests/${encodeURIComponent(requestId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch approval request detail (${res.status})`);
        }
        return await res.json();
    },

    async approveArticleRequest(requestId, decision = {}) {
        const res = await fetch(`/api/v1/support/admin/knowledge/approval-requests/${encodeURIComponent(requestId)}/approve`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(decision)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to approve request (${res.status})`);
        }
        return await res.json();
    },

    async rejectArticleRequest(requestId, decision = {}) {
        const res = await fetch(`/api/v1/support/admin/knowledge/approval-requests/${encodeURIComponent(requestId)}/reject`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(decision)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to reject request (${res.status})`);
        }
        return await res.json();
    },

    async withdrawArticleRequest(requestId) {
        const res = await fetch(`/api/v1/support/admin/knowledge/approval-requests/${encodeURIComponent(requestId)}/withdraw`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to withdraw request (${res.status})`);
        }
        return await res.json();
    },

    // Module 58: Role-Specific Help Center & Contextual Knowledge Discovery
    async getHelpCenterLanding() {
        const res = await fetch('/api/v1/support/knowledge/help-center', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch Help Center landing (${res.status})`);
        }
        return await res.json();
    },

    async getContextualArticles(contextId, topic = null, categoryId = null, limit = 5) {
        let url = `/api/v1/support/knowledge/contextual?context=${encodeURIComponent(contextId)}&limit=${limit}`;
        if (topic) url += `&topic=${encodeURIComponent(topic)}`;
        if (categoryId) url += `&categoryId=${encodeURIComponent(categoryId)}`;
        const res = await fetch(url, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to discover contextual articles (${res.status})`);
        }
        return await res.json();
    },

    async getRoleRelevantArticles(role = null, limit = 10, page = 0) {
        let url = `/api/v1/support/knowledge/role-relevant?page=${page}&size=${limit}`;
        if (role) url += `&role=${encodeURIComponent(role)}`;
        const res = await fetch(url, {
            headers: getAuthHeaders()
        });
        if (!res.ok) return { content: [] };
        return await res.json();
    },

    async searchHelpArticles(query = '', categoryId = null, page = 0, size = 10) {
        let url = `/api/v1/support/knowledge/help-search?page=${page}&size=${size}`;
        if (query) url += `&query=${encodeURIComponent(query)}`;
        if (categoryId) url += `&categoryId=${encodeURIComponent(categoryId)}`;
        const res = await fetch(url, {
            headers: getAuthHeaders()
        });
        if (!res.ok) return { content: [] };
        return await res.json();
    },

    async getSupportedHelpContexts() {
        const res = await fetch('/api/v1/support/knowledge/contexts', {
            headers: getAuthHeaders()
        });
        if (!res.ok) return [];
        return await res.json();
    },

    async getContextMappings(contextId = null, activeOnly = null) {
        let url = '/api/v1/support/admin/knowledge/context-mappings';
        const params = new URLSearchParams();
        if (contextId) params.append('contextId', contextId);
        if (activeOnly !== null) params.append('activeOnly', activeOnly);
        if (params.toString()) url += `?${params.toString()}`;
        const res = await fetch(url, {
            headers: getAuthHeaders()
        });
        if (!res.ok) return [];
        return await res.json();
    },

    async getContextMappingDetail(mappingId) {
        const res = await fetch(`/api/v1/support/admin/knowledge/context-mappings/${encodeURIComponent(mappingId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch context mapping detail (${res.status})`);
        }
        return await res.json();
    },

    async createContextMapping(data) {
        const res = await fetch('/api/v1/support/admin/knowledge/context-mappings', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create context mapping (${res.status})`);
        }
        return await res.json();
    },

    async updateContextMapping(mappingId, data) {
        const res = await fetch(`/api/v1/support/admin/knowledge/context-mappings/${encodeURIComponent(mappingId)}`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update context mapping (${res.status})`);
        }
        return await res.json();
    },

    async updateContextMappingStatus(mappingId, active) {
        const res = await fetch(`/api/v1/support/admin/knowledge/context-mappings/${encodeURIComponent(mappingId)}/status`, {
            method: 'PATCH',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ active })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update context mapping status (${res.status})`);
        }
        return await res.json();
    },

    async deleteContextMapping(mappingId) {
        const res = await fetch(`/api/v1/support/admin/knowledge/context-mappings/${encodeURIComponent(mappingId)}`, {
            method: 'DELETE',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to delete context mapping (${res.status})`);
        }
        return await res.json();
    },

    // Module 59: Guided Troubleshooting, Self-Service Resolution & Support Deflection
    async getTroubleshootingFlows(context = null, issueType = null) {
        let url = '/api/v1/support/self-service/flows';
        const params = [];
        if (context) params.push(`context=${encodeURIComponent(context)}`);
        if (issueType) params.push(`issueType=${encodeURIComponent(issueType)}`);
        if (params.length > 0) url += `?${params.join('&')}`;

        const res = await fetch(url, { headers: getAuthHeaders() });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch troubleshooting flows (${res.status})`);
        }
        return await res.json();
    },

    async getTroubleshootingFlowDetail(flowId) {
        const res = await fetch(`/api/v1/support/self-service/flows/${encodeURIComponent(flowId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch flow detail (${res.status})`);
        }
        return await res.json();
    },

    async startTroubleshootingSession(flowId, companyId = null) {
        const res = await fetch('/api/v1/support/self-service/sessions', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ flowId, companyId })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to start troubleshooting session (${res.status})`);
        }
        return await res.json();
    },

    async getTroubleshootingSession(sessionId) {
        const res = await fetch(`/api/v1/support/self-service/sessions/${encodeURIComponent(sessionId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch session (${res.status})`);
        }
        return await res.json();
    },

    async submitTroubleshootingAnswer(sessionId, optionKey, notes = null) {
        const res = await fetch(`/api/v1/support/self-service/sessions/${encodeURIComponent(sessionId)}/answers`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ optionKey, notes })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to submit answer (${res.status})`);
        }
        return await res.json();
    },

    async resumeTroubleshootingSession(sessionId) {
        const res = await fetch(`/api/v1/support/self-service/sessions/${encodeURIComponent(sessionId)}/resume`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to resume session (${res.status})`);
        }
        return await res.json();
    },

    async completeTroubleshootingSession(sessionId) {
        const res = await fetch(`/api/v1/support/self-service/sessions/${encodeURIComponent(sessionId)}/complete`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to complete session (${res.status})`);
        }
        return await res.json();
    },

    async recordTroubleshootingResolution(sessionId, resolved, feedbackNotes = null) {
        const res = await fetch(`/api/v1/support/self-service/sessions/${encodeURIComponent(sessionId)}/resolution`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify({ resolved, feedbackNotes })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to record resolution (${res.status})`);
        }
        return await res.json();
    },

    async escalateTroubleshootingSession(sessionId, payload = {}) {
        const res = await fetch(`/api/v1/support/self-service/sessions/${encodeURIComponent(sessionId)}/escalate`, {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(payload)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to escalate session (${res.status})`);
        }
        return await res.json();
    },

    async getAdminTroubleshootingFlows({ query = '', lifecycleState = '', context = '', page = 0, size = 20 } = {}) {
        let url = `/api/v1/support/admin/self-service/flows?page=${page}&size=${size}`;
        if (query) url += `&query=${encodeURIComponent(query)}`;
        if (lifecycleState) url += `&lifecycleState=${encodeURIComponent(lifecycleState)}`;
        if (context) url += `&context=${encodeURIComponent(context)}`;

        const res = await fetch(url, { headers: getAuthHeaders() });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch admin troubleshooting flows (${res.status})`);
        }
        return await res.json();
    },

    async getAdminTroubleshootingFlow(flowId) {
        const res = await fetch(`/api/v1/support/admin/self-service/flows/${encodeURIComponent(flowId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch admin flow (${res.status})`);
        }
        return await res.json();
    },

    async createTroubleshootingFlow(data) {
        const res = await fetch('/api/v1/support/admin/self-service/flows', {
            method: 'POST',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create troubleshooting flow (${res.status})`);
        }
        return await res.json();
    },

    async updateTroubleshootingFlow(flowId, data) {
        const res = await fetch(`/api/v1/support/admin/self-service/flows/${encodeURIComponent(flowId)}`, {
            method: 'PUT',
            headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update troubleshooting flow (${res.status})`);
        }
        return await res.json();
    },

    async validateTroubleshootingFlow(flowId) {
        const res = await fetch(`/api/v1/support/admin/self-service/flows/${encodeURIComponent(flowId)}/validate`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to validate troubleshooting flow (${res.status})`);
        }
        return await res.json();
    },

    async publishTroubleshootingFlow(flowId) {
        const res = await fetch(`/api/v1/support/admin/self-service/flows/${encodeURIComponent(flowId)}/publish`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to publish troubleshooting flow (${res.status})`);
        }
        return await res.json();
    },

    async archiveTroubleshootingFlow(flowId) {
        const res = await fetch(`/api/v1/support/admin/self-service/flows/${encodeURIComponent(flowId)}/archive`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to archive troubleshooting flow (${res.status})`);
        }
        return await res.json();
    },

    async getSupportDeflectionMetrics() {
        const res = await fetch('/api/v1/support/admin/self-service/metrics/deflection', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch deflection metrics (${res.status})`);
        }
        return await res.json();
    },

    // Module 60: Knowledge Quality Auditing, Feedback & Content Effectiveness Analytics
    async submitArticleFeedback(articleId, data) {
        const res = await fetch(`/api/v1/support/knowledge/articles/${encodeURIComponent(articleId)}/feedback`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to submit feedback (${res.status})`);
        }
        return await res.json();
    },

    async getArticleFeedbackSummary(articleId) {
        const res = await fetch(`/api/v1/support/knowledge/articles/${encodeURIComponent(articleId)}/feedback/summary`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch feedback summary (${res.status})`);
        }
        return await res.json();
    },

    async getQualityDashboardOverview() {
        const res = await fetch('/api/v1/support/admin/knowledge/quality/dashboard', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch quality dashboard (${res.status})`);
        }
        return await res.json();
    },

    async getFeedbackQueue(params = {}) {
        const query = new URLSearchParams();
        if (params.articleId) query.append('articleId', params.articleId);
        if (params.reviewStatus) query.append('reviewStatus', params.reviewStatus);
        if (params.category) query.append('category', params.category);
        if (params.isHelpful !== undefined && params.isHelpful !== null && params.isHelpful !== '') query.append('isHelpful', params.isHelpful);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);

        const res = await fetch(`/api/v1/support/admin/knowledge/quality/feedback?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch feedback queue (${res.status})`);
        }
        return await res.json();
    },

    async moderateFeedback(feedbackId, data) {
        const res = await fetch(`/api/v1/support/admin/knowledge/quality/feedback/${encodeURIComponent(feedbackId)}/moderate`, {
            method: 'PATCH',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to moderate feedback (${res.status})`);
        }
        return await res.json();
    },

    async getQualityAudits(params = {}) {
        const query = new URLSearchParams();
        if (params.articleId) query.append('articleId', params.articleId);
        if (params.auditStatus) query.append('auditStatus', params.auditStatus);
        if (params.auditorId) query.append('auditorId', params.auditorId);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);

        const res = await fetch(`/api/v1/support/admin/knowledge/quality/audits?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch quality audits (${res.status})`);
        }
        return await res.json();
    },

    async getQualityAuditDetail(auditId) {
        const res = await fetch(`/api/v1/support/admin/knowledge/quality/audits/${encodeURIComponent(auditId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch audit detail (${res.status})`);
        }
        return await res.json();
    },

    async createQualityAudit(data) {
        const res = await fetch('/api/v1/support/admin/knowledge/quality/audits', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create audit (${res.status})`);
        }
        return await res.json();
    },

    async updateQualityAudit(auditId, data) {
        const res = await fetch(`/api/v1/support/admin/knowledge/quality/audits/${encodeURIComponent(auditId)}`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update audit (${res.status})`);
        }
        return await res.json();
    },

    async submitQualityAudit(auditId) {
        const res = await fetch(`/api/v1/support/admin/knowledge/quality/audits/${encodeURIComponent(auditId)}/submit`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to submit audit (${res.status})`);
        }
        return await res.json();
    },

    async getQualityFindings(params = {}) {
        const query = new URLSearchParams();
        if (params.articleId) query.append('articleId', params.articleId);
        if (params.auditId) query.append('auditId', params.auditId);
        if (params.severity) query.append('severity', params.severity);
        if (params.status) query.append('status', params.status);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);

        const res = await fetch(`/api/v1/support/admin/knowledge/quality/findings?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch quality findings (${res.status})`);
        }
        return await res.json();
    },

    async createQualityFinding(data) {
        const res = await fetch('/api/v1/support/admin/knowledge/quality/findings', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create finding (${res.status})`);
        }
        return await res.json();
    },

    async updateQualityFindingStatus(findingId, status, resolutionNotes) {
        const query = new URLSearchParams({ status });
        if (resolutionNotes) query.append('resolutionNotes', resolutionNotes);

        const res = await fetch(`/api/v1/support/admin/knowledge/quality/findings/${encodeURIComponent(findingId)}/status?${query.toString()}`, {
            method: 'PATCH',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update finding status (${res.status})`);
        }
        return await res.json();
    },

    async getReviewSchedules(params = {}) {
        const query = new URLSearchParams();
        if (params.status) query.append('status', params.status);
        if (params.isOverdue !== undefined && params.isOverdue !== null && params.isOverdue !== '') query.append('isOverdue', params.isOverdue);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);

        const res = await fetch(`/api/v1/support/admin/knowledge/quality/reviews?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch review schedules (${res.status})`);
        }
        return await res.json();
    },

    async getReviewSchedule(articleId) {
        const res = await fetch(`/api/v1/support/admin/knowledge/quality/reviews/${encodeURIComponent(articleId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch review schedule (${res.status})`);
        }
        return await res.json();
    },

    async updateReviewPolicy(articleId, data) {
        const res = await fetch(`/api/v1/support/admin/knowledge/quality/reviews/${encodeURIComponent(articleId)}/policy`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update review policy (${res.status})`);
        }
        return await res.json();
    },

    async getArticleQualityScore(articleId) {
        const res = await fetch(`/api/v1/support/admin/knowledge/quality/articles/${encodeURIComponent(articleId)}/score`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch quality score (${res.status})`);
        }
        return await res.json();
    },

    async getContentGaps(params = {}) {
        const query = new URLSearchParams();
        if (params.category) query.append('category', params.category);
        if (params.status) query.append('status', params.status);
        if (params.priority) query.append('priority', params.priority);
        if (params.query) query.append('query', params.query);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);

        const res = await fetch(`/api/v1/support/admin/knowledge/quality/content-gaps?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch content gaps (${res.status})`);
        }
        return await res.json();
    },

    async createContentGap(data) {
        const res = await fetch('/api/v1/support/admin/knowledge/quality/content-gaps', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create content gap (${res.status})`);
        }
        return await res.json();
    },

    async updateContentGapStatus(gapId, status) {
        const query = new URLSearchParams({ status });
        const res = await fetch(`/api/v1/support/admin/knowledge/quality/content-gaps/${encodeURIComponent(gapId)}/status?${query.toString()}`, {
            method: 'PATCH',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update content gap (${res.status})`);
        }
        return await res.json();
    },

    async getKnowledgeCorrectiveActions(params = {}) {
        const query = new URLSearchParams();
        if (params.articleId) query.append('articleId', params.articleId);
        if (params.status) query.append('status', params.status);
        if (params.priority) query.append('priority', params.priority);
        if (params.assignedOwner) query.append('assignedOwner', params.assignedOwner);
        if (params.query) query.append('query', params.query);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);

        const res = await fetch(`/api/v1/support/admin/knowledge/quality/corrective-actions?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch corrective actions (${res.status})`);
        }
        return await res.json();
    },

    async createKnowledgeCorrectiveAction(data) {
        const res = await fetch('/api/v1/support/admin/knowledge/quality/corrective-actions', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create corrective action (${res.status})`);
        }
        return await res.json();
    },

    async updateKnowledgeCorrectiveAction(actionId, data) {
        const res = await fetch(`/api/v1/support/admin/knowledge/quality/corrective-actions/${encodeURIComponent(actionId)}`, {
            method: 'PATCH',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update corrective action (${res.status})`);
        }
        return await res.json();
    },

    async getEffectivenessAnalytics(params = {}) {
        const query = new URLSearchParams();
        if (params.period) query.append('period', params.period);
        if (params.context) query.append('context', params.context);

        const res = await fetch(`/api/v1/support/admin/knowledge/quality/analytics/effectiveness?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch effectiveness analytics (${res.status})`);
        }
        return await res.json();
    },

    // Module 61: Technical Support Workspace & Diagnostic Case Management
    async getTechnicalWorkspaceMetrics(params = {}) {
        const query = new URLSearchParams();
        if (params.engineerId) query.append('engineerId', params.engineerId);
        const res = await fetch(`/api/v1/support/technical/workspace/metrics?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch technical workspace metrics (${res.status})`);
        }
        return await res.json();
    },

    async getTechnicalMyCases(params = {}) {
        const query = new URLSearchParams();
        if (params.engineerId) query.append('engineerId', params.engineerId);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);
        const res = await fetch(`/api/v1/support/technical/workspace/my-cases?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch engineer cases (${res.status})`);
        }
        return await res.json();
    },

    async getTechnicalUnassignedCases(params = {}) {
        const query = new URLSearchParams();
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);
        const res = await fetch(`/api/v1/support/technical/workspace/unassigned?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch unassigned cases (${res.status})`);
        }
        return await res.json();
    },

    async searchDiagnosticCases(params = {}) {
        const query = new URLSearchParams();
        if (params.status) query.append('status', params.status);
        if (params.severity) query.append('severity', params.severity);
        if (params.priority) query.append('priority', params.priority);
        if (params.category) query.append('category', params.category);
        if (params.assignedEngineerId) query.append('assignedEngineerId', params.assignedEngineerId);
        if (params.owningTeamId) query.append('owningTeamId', params.owningTeamId);
        if (params.search) query.append('search', params.search);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);

        const res = await fetch(`/api/v1/support/technical/cases?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to search diagnostic cases (${res.status})`);
        }
        return await res.json();
    },

    async getDiagnosticCase(caseId) {
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch diagnostic case (${res.status})`);
        }
        return await res.json();
    },

    async getDiagnosticCaseByReference(caseReference) {
        const res = await fetch(`/api/v1/support/technical/cases/ref/${encodeURIComponent(caseReference)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch diagnostic case by reference (${res.status})`);
        }
        return await res.json();
    },

    async createDiagnosticCase(data) {
        const res = await fetch('/api/v1/support/technical/cases', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create diagnostic case (${res.status})`);
        }
        return await res.json();
    },

    async updateDiagnosticCase(caseId, data) {
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update diagnostic case (${res.status})`);
        }
        return await res.json();
    },

    async assignDiagnosticCase(caseId, data) {
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}/assign`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to assign diagnostic case (${res.status})`);
        }
        return await res.json();
    },

    async transitionDiagnosticCaseStatus(caseId, data) {
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}/status`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to transition case status (${res.status})`);
        }
        return await res.json();
    },

    async addDiagnosticInvestigationEntry(caseId, data) {
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}/notes`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to add investigation entry (${res.status})`);
        }
        return await res.json();
    },

    async getDiagnosticInvestigationEntries(caseId, params = {}) {
        const query = new URLSearchParams();
        if (params.customerFacingOnly) query.append('customerFacingOnly', 'true');
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}/notes?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch investigation entries (${res.status})`);
        }
        return await res.json();
    },

    async addDiagnosticEvidence(caseId, data) {
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}/evidence`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to add evidence (${res.status})`);
        }
        return await res.json();
    },

    async getDiagnosticEvidence(caseId, params = {}) {
        const query = new URLSearchParams();
        if (params.customerFacingOnly) query.append('customerFacingOnly', 'true');
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}/evidence?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch evidence (${res.status})`);
        }
        return await res.json();
    },

    async addDiagnosticCaseRelationship(caseId, data) {
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}/relationships`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to add case relationship (${res.status})`);
        }
        return await res.json();
    },

    async getDiagnosticCaseRelationships(caseId) {
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}/relationships`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch case relationships (${res.status})`);
        }
        return await res.json();
    },

    async removeDiagnosticCaseRelationship(relationshipId) {
        const res = await fetch(`/api/v1/support/technical/cases/relationships/${encodeURIComponent(relationshipId)}`, {
            method: 'DELETE',
            headers: getAuthHeaders()
        });
        if (!res.ok && res.status !== 204) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to remove case relationship (${res.status})`);
        }
        return true;
    },

    async initiateDiagnosticHandoff(caseId, data) {
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}/handoffs`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to initiate handoff (${res.status})`);
        }
        return await res.json();
    },

    async completeDiagnosticHandoff(handoffId, data) {
        const res = await fetch(`/api/v1/support/technical/cases/handoffs/${encodeURIComponent(handoffId)}/complete`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to complete handoff (${res.status})`);
        }
        return await res.json();
    },

    async getDiagnosticHandoffs(caseId) {
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}/handoffs`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch handoffs (${res.status})`);
        }
        return await res.json();
    },

    async resolveDiagnosticCase(caseId, data) {
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}/resolve`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to resolve diagnostic case (${res.status})`);
        }
        return await res.json();
    },

    async reopenDiagnosticCase(caseId, data) {
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}/reopen`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to reopen diagnostic case (${res.status})`);
        }
        return await res.json();
    },

    async getDiagnosticCaseActivities(caseId) {
        const res = await fetch(`/api/v1/support/technical/cases/${encodeURIComponent(caseId)}/activities`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch case activities (${res.status})`);
        }
        return await res.json();
    },

    // =========================================================================
    // Module 62: Application Errors, API Failures & Authentication Troubleshooting
    // =========================================================================

    async recordDiagnosticError(data) {
        const res = await fetch(`/api/v1/support/technical/troubleshooting/errors`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to record error observation (${res.status})`);
        }
        return await res.json();
    },

    async searchDiagnosticErrors(params = {}) {
        const query = new URLSearchParams();
        if (params.category) query.append('category', params.category);
        if (params.status) query.append('status', params.status);
        if (params.serviceComponent) query.append('serviceComponent', params.serviceComponent);
        if (params.caseId) query.append('caseId', params.caseId);
        if (params.httpStatus) query.append('httpStatus', params.httpStatus);
        if (params.query) query.append('query', params.query);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);

        const res = await fetch(`/api/v1/support/technical/troubleshooting/errors?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to search diagnostic errors (${res.status})`);
        }
        return await res.json();
    },

    async getDiagnosticError(errorId) {
        const res = await fetch(`/api/v1/support/technical/troubleshooting/errors/${encodeURIComponent(errorId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch error observation (${res.status})`);
        }
        return await res.json();
    },

    async associateDiagnosticError(errorId, data) {
        const res = await fetch(`/api/v1/support/technical/troubleshooting/errors/${encodeURIComponent(errorId)}/associate`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to associate error with case (${res.status})`);
        }
        return await res.json();
    },

    async getDiagnosticErrorsForCase(caseId) {
        const res = await fetch(`/api/v1/support/technical/troubleshooting/cases/${encodeURIComponent(caseId)}/errors`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch errors for case (${res.status})`);
        }
        return await res.json();
    },

    async getTroubleshootingPlaybooks(params = {}) {
        const query = new URLSearchParams();
        if (params.category) query.append('category', params.category);
        const res = await fetch(`/api/v1/support/technical/troubleshooting/playbooks?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch playbooks (${res.status})`);
        }
        return await res.json();
    },

    async getTroubleshootingPlaybook(playbookId) {
        const res = await fetch(`/api/v1/support/technical/troubleshooting/playbooks/${encodeURIComponent(playbookId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch playbook (${res.status})`);
        }
        return await res.json();
    },

    async startTroubleshootingAttempt(data) {
        const res = await fetch(`/api/v1/support/technical/troubleshooting/attempts`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to start troubleshooting attempt (${res.status})`);
        }
        return await res.json();
    },

    async recordTroubleshootingStepResult(attemptId, data) {
        const res = await fetch(`/api/v1/support/technical/troubleshooting/attempts/${encodeURIComponent(attemptId)}/steps`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to record step result (${res.status})`);
        }
        return await res.json();
    },

    async completeTroubleshootingAttempt(attemptId, data) {
        const res = await fetch(`/api/v1/support/technical/troubleshooting/attempts/${encodeURIComponent(attemptId)}/complete`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to complete troubleshooting attempt (${res.status})`);
        }
        return await res.json();
    },

    async cancelTroubleshootingAttempt(attemptId, data = {}) {
        const res = await fetch(`/api/v1/support/technical/troubleshooting/attempts/${encodeURIComponent(attemptId)}/cancel`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to cancel troubleshooting attempt (${res.status})`);
        }
        return await res.json();
    },

    async getTroubleshootingAttempt(attemptId) {
        const res = await fetch(`/api/v1/support/technical/troubleshooting/attempts/${encodeURIComponent(attemptId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch troubleshooting attempt (${res.status})`);
        }
        return await res.json();
    },

    async getTroubleshootingAttemptsForCase(caseId) {
        const res = await fetch(`/api/v1/support/technical/troubleshooting/cases/${encodeURIComponent(caseId)}/attempts`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch attempts for case (${res.status})`);
        }
        return await res.json();
    },

    async getTroubleshootingSummary() {
        const res = await fetch(`/api/v1/support/technical/troubleshooting/summary`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch troubleshooting summary (${res.status})`);
        }
        return await res.json();
    },

    // =========================================================================
    // Module 63: Diagnostic Evidence, Bug Reproduction & Engineering Handoffs
    // =========================================================================

    async uploadEvidence(data) {
        const res = await fetch('/api/v1/support/technical/evidence', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to upload diagnostic evidence (${res.status})`);
        }
        return await res.json();
    },

    async getEvidenceById(evidenceId) {
        const res = await fetch(`/api/v1/support/technical/evidence/${encodeURIComponent(evidenceId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch evidence (${res.status})`);
        }
        return await res.json();
    },

    async getEvidenceForCase(caseId) {
        const res = await fetch(`/api/v1/support/technical/evidence/case/${encodeURIComponent(caseId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch evidence for case (${res.status})`);
        }
        return await res.json();
    },

    async getEvidenceForReport(reportId) {
        const res = await fetch(`/api/v1/support/technical/evidence/report/${encodeURIComponent(reportId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch evidence for report (${res.status})`);
        }
        return await res.json();
    },

    async updateEvidenceMetadata(evidenceId, data) {
        const res = await fetch(`/api/v1/support/technical/evidence/${encodeURIComponent(evidenceId)}/metadata`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update evidence metadata (${res.status})`);
        }
        return await res.json();
    },

    async reviewEvidence(evidenceId, verificationStatus = 'VERIFIED') {
        const res = await fetch(`/api/v1/support/technical/evidence/${encodeURIComponent(evidenceId)}/review`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({ verificationStatus })
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to review evidence (${res.status})`);
        }
        return await res.json();
    },

    async restrictEvidence(evidenceId) {
        const res = await fetch(`/api/v1/support/technical/evidence/${encodeURIComponent(evidenceId)}/restrict`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to restrict evidence (${res.status})`);
        }
        return await res.json();
    },

    async createReproductionReport(data) {
        const res = await fetch('/api/v1/support/technical/reproduction-reports', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create reproduction report (${res.status})`);
        }
        return await res.json();
    },

    async getReproductionReport(reportId) {
        const res = await fetch(`/api/v1/support/technical/reproduction-reports/${encodeURIComponent(reportId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch reproduction report (${res.status})`);
        }
        return await res.json();
    },

    async getReproductionReportsForCase(caseId) {
        const res = await fetch(`/api/v1/support/technical/reproduction-reports/case/${encodeURIComponent(caseId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch reproduction reports (${res.status})`);
        }
        return await res.json();
    },

    async updateReproductionReport(reportId, data) {
        const res = await fetch(`/api/v1/support/technical/reproduction-reports/${encodeURIComponent(reportId)}`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update reproduction report (${res.status})`);
        }
        return await res.json();
    },

    async addReproductionStep(reportId, data) {
        const res = await fetch(`/api/v1/support/technical/reproduction-reports/${encodeURIComponent(reportId)}/steps`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to add reproduction step (${res.status})`);
        }
        return await res.json();
    },

    async recordReproductionAttempt(reportId, data) {
        const res = await fetch(`/api/v1/support/technical/reproduction-reports/${encodeURIComponent(reportId)}/attempts`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to record reproduction attempt (${res.status})`);
        }
        return await res.json();
    },

    async evaluateReproductionOutcome(reportId, data) {
        const res = await fetch(`/api/v1/support/technical/reproduction-reports/${encodeURIComponent(reportId)}/evaluate`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to evaluate reproduction outcome (${res.status})`);
        }
        return await res.json();
    },

    async createEngineeringHandoff(data) {
        const res = await fetch('/api/v1/support/technical/engineering-handoffs', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create engineering handoff (${res.status})`);
        }
        return await res.json();
    },

    async getEngineeringHandoff(handoffId) {
        const res = await fetch(`/api/v1/support/technical/engineering-handoffs/${encodeURIComponent(handoffId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch engineering handoff (${res.status})`);
        }
        return await res.json();
    },

    async getEngineeringHandoffsForCase(caseId) {
        const res = await fetch(`/api/v1/support/technical/engineering-handoffs/case/${encodeURIComponent(caseId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch handoffs for case (${res.status})`);
        }
        return await res.json();
    },

    async getEngineeringHandoffsForReport(reportId) {
        const res = await fetch(`/api/v1/support/technical/engineering-handoffs/report/${encodeURIComponent(reportId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch handoffs for report (${res.status})`);
        }
        return await res.json();
    },

    async updateEngineeringHandoff(handoffId, data) {
        const res = await fetch(`/api/v1/support/technical/engineering-handoffs/${encodeURIComponent(handoffId)}`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update engineering handoff (${res.status})`);
        }
        return await res.json();
    },

    async getEngineeringHandoffReadiness(handoffId) {
        const res = await fetch(`/api/v1/support/technical/engineering-handoffs/${encodeURIComponent(handoffId)}/readiness`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch handoff readiness (${res.status})`);
        }
        return await res.json();
    },

    async submitEngineeringHandoff(handoffId) {
        const res = await fetch(`/api/v1/support/technical/engineering-handoffs/${encodeURIComponent(handoffId)}/submit`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to submit handoff (${res.status})`);
        }
        return await res.json();
    },

    async acceptEngineeringHandoff(handoffId, data = {}) {
        const res = await fetch(`/api/v1/support/technical/engineering-handoffs/${encodeURIComponent(handoffId)}/accept`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to accept engineering handoff (${res.status})`);
        }
        return await res.json();
    },

    async rejectEngineeringHandoff(handoffId, data) {
        const res = await fetch(`/api/v1/support/technical/engineering-handoffs/${encodeURIComponent(handoffId)}/reject`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to reject engineering handoff (${res.status})`);
        }
        return await res.json();
    },

    async requestHandoffClarification(handoffId, data) {
        const res = await fetch(`/api/v1/support/technical/engineering-handoffs/${encodeURIComponent(handoffId)}/clarifications`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to request handoff clarification (${res.status})`);
        }
        return await res.json();
    },

    async respondHandoffClarification(clarificationId, data) {
        const res = await fetch(`/api/v1/support/technical/engineering-handoffs/clarifications/${encodeURIComponent(clarificationId)}/respond`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to respond to clarification (${res.status})`);
        }
        return await res.json();
    },

    async respondFromEngineering(handoffId, data) {
        const res = await fetch(`/api/v1/support/technical/engineering-handoffs/${encodeURIComponent(handoffId)}/response`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to post engineering response (${res.status})`);
        }
        return await res.json();
    },

    async completeEngineeringHandoff(handoffId, data) {
        const res = await fetch(`/api/v1/support/technical/engineering-handoffs/${encodeURIComponent(handoffId)}/complete`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to complete engineering handoff (${res.status})`);
        }
        return await res.json();
    },

    // Module 64: Problem Management, Root Cause Analysis & Recurring Issue Detection
    async searchProblems(params = {}) {
        const query = new URLSearchParams();
        if (params.status && params.status !== 'ALL') query.append('status', params.status);
        if (params.category && params.category !== 'ALL') query.append('category', params.category);
        if (params.severity && params.severity !== 'ALL') query.append('severity', params.severity);
        if (params.search) query.append('search', params.search);
        const res = await fetch(`/api/v1/support/technical/problems?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to search problems (${res.status})`);
        }
        return await res.json();
    },

    async getProblemStats() {
        const res = await fetch('/api/v1/support/technical/problems/stats', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch problem stats (${res.status})`);
        }
        return await res.json();
    },

    async getProblemById(problemId) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch problem (${res.status})`);
        }
        return await res.json();
    },

    async getProblemByReference(ref) {
        const res = await fetch(`/api/v1/support/technical/problems/ref/${encodeURIComponent(ref)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch problem (${res.status})`);
        }
        return await res.json();
    },

    async createProblem(data) {
        const res = await fetch('/api/v1/support/technical/problems', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create problem (${res.status})`);
        }
        return await res.json();
    },

    async updateProblem(problemId, data) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update problem (${res.status})`);
        }
        return await res.json();
    },

    async transitionProblemStatus(problemId, data) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/status`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to transition problem status (${res.status})`);
        }
        return await res.json();
    },

    async getProblemEvents(problemId) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/events`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch problem events (${res.status})`);
        }
        return await res.json();
    },

    async getProblemLinkedCases(problemId) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/cases`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch linked cases (${res.status})`);
        }
        return await res.json();
    },

    async linkCaseToProblem(problemId, data) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/cases`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to link case (${res.status})`);
        }
        return await res.json();
    },

    async unlinkCaseFromProblem(problemId, caseId) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/cases/${encodeURIComponent(caseId)}`, {
            method: 'DELETE',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to unlink case (${res.status})`);
        }
        return await res.json();
    },

    async getProblemHypotheses(problemId) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/hypotheses`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch hypotheses (${res.status})`);
        }
        return await res.json();
    },

    async addProblemHypothesis(problemId, data) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/hypotheses`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to add hypothesis (${res.status})`);
        }
        return await res.json();
    },

    async evaluateHypothesis(problemId, hypothesisRef, data) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/hypotheses/${encodeURIComponent(hypothesisRef)}/evaluate`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to evaluate hypothesis (${res.status})`);
        }
        return await res.json();
    },

    async confirmProblemRootCause(problemId, data) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/confirm-root-cause`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to confirm root cause (${res.status})`);
        }
        return await res.json();
    },

    async getFiveWhys(problemId) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/five-whys`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch Five Whys (${res.status})`);
        }
        return await res.json();
    },

    async saveFiveWhys(problemId, data) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/five-whys`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to save Five Whys (${res.status})`);
        }
        return await res.json();
    },

    async getProblemWorkarounds(problemId) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/workarounds`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch workarounds (${res.status})`);
        }
        return await res.json();
    },

    async getActiveProblemWorkarounds(problemId) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/workarounds/active`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch active workarounds (${res.status})`);
        }
        return await res.json();
    },

    async proposeWorkaround(problemId, data) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/workarounds`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to propose workaround (${res.status})`);
        }
        return await res.json();
    },

    async updateWorkaroundStatus(problemId, workaroundRef, data) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/workarounds/${encodeURIComponent(workaroundRef)}/status`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update workaround status (${res.status})`);
        }
        return await res.json();
    },

    async getProblemCorrectiveActions(problemId) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/corrective-actions`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch corrective actions (${res.status})`);
        }
        return await res.json();
    },

    async createProblemCorrectiveAction(problemId, data) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/corrective-actions`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create corrective action (${res.status})`);
        }
        return await res.json();
    },

    async updateProblemCorrectiveAction(problemId, actionRef, data) {
        const res = await fetch(`/api/v1/support/technical/problems/${encodeURIComponent(problemId)}/corrective-actions/${encodeURIComponent(actionRef)}`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update corrective action (${res.status})`);
        }
        return await res.json();
    },

    async getProblemDetectionCandidates(status) {
        const query = status && status !== 'ALL' ? `?status=${encodeURIComponent(status)}` : '';
        const res = await fetch(`/api/v1/support/technical/problem-detections${query}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch detection candidates (${res.status})`);
        }
        return await res.json();
    },

    async runDetectionEvaluation() {
        const res = await fetch('/api/v1/support/technical/problem-detections/evaluate', {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to evaluate detections (${res.status})`);
        }
        return await res.json();
    },

    async reviewDetectionCandidate(candidateId, data) {
        const res = await fetch(`/api/v1/support/technical/problem-detections/${encodeURIComponent(candidateId)}/review`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to review candidate (${res.status})`);
        }
        return await res.json();
    },

    async convertDetectionCandidate(candidateId, data) {
        const res = await fetch(`/api/v1/support/technical/problem-detections/${encodeURIComponent(candidateId)}/convert`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to convert detection candidate (${res.status})`);
        }
        return await res.json();
    },

    // Module 64 Convenience Aliases & Helpers
    async listProblems(params = {}) {
        return await this.searchProblems(params);
    },

    async getProblem(problemId) {
        return await this.getProblemById(problemId);
    },

    async getProblemsForCase(caseId) {
        const res = await fetch(`/api/v1/support/technical/problems/by-case/${encodeURIComponent(caseId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch problems for case (${res.status})`);
        }
        return await res.json();
    },

    async listDetectionCandidates(params = {}) {
        const status = typeof params === 'string' ? params : params?.status;
        return await this.getProblemDetectionCandidates(status);
    },

    async saveFiveWhys(problemId, data) {
        return await this.saveProblemFiveWhys(problemId, data);
    },

    async approveWorkaround(problemId, workaroundRef, data = {}) {
        return await this.updateWorkaroundStatus(problemId, workaroundRef, { status: 'APPROVED', ...data });
    },

    async activateWorkaround(problemId, workaroundRef) {
        return await this.updateWorkaroundStatus(problemId, workaroundRef, { status: 'ACTIVE' });
    },

    async deprecateWorkaround(problemId, workaroundRef, data = {}) {
        return await this.updateWorkaroundStatus(problemId, workaroundRef, { status: 'DEPRECATED', ...data });
    },

    async updateActionStatus(problemId, actionRef, data = {}) {
        return await this.updateProblemCorrectiveAction(problemId, actionRef, data);
    },

    // Module 65: Technical Resolution Verification, Regression Evidence & Corrective Actions
    async searchResolutions(params = {}) {
        const query = new URLSearchParams();
        if (params.status && params.status !== 'ALL') query.append('status', params.status);
        if (params.component && params.component !== 'ALL') query.append('component', params.component);
        if (params.search) query.append('search', params.search);
        const res = await fetch(`/api/v1/support/technical/resolutions?${query.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to search resolutions (${res.status})`);
        }
        return await res.json();
    },

    async getResolutionStats() {
        const res = await fetch('/api/v1/support/technical/resolutions/stats', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to get resolution stats (${res.status})`);
        }
        return await res.json();
    },

    async getResolutionById(id) {
        const res = await fetch(`/api/v1/support/technical/resolutions/${encodeURIComponent(id)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch resolution (${res.status})`);
        }
        return await res.json();
    },

    async getResolutionByReference(reference) {
        const res = await fetch(`/api/v1/support/technical/resolutions/ref/${encodeURIComponent(reference)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch resolution by ref (${res.status})`);
        }
        return await res.json();
    },

    async getResolutionsForCase(caseId) {
        const res = await fetch(`/api/v1/support/technical/resolutions/case/${encodeURIComponent(caseId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch case resolutions (${res.status})`);
        }
        return await res.json();
    },

    async getResolutionsForProblem(problemId) {
        const res = await fetch(`/api/v1/support/technical/resolutions/problem/${encodeURIComponent(problemId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch problem resolutions (${res.status})`);
        }
        return await res.json();
    },

    async createResolution(data) {
        const res = await fetch('/api/v1/support/technical/resolutions', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create resolution (${res.status})`);
        }
        return await res.json();
    },

    async updateResolution(id, data) {
        const res = await fetch(`/api/v1/support/technical/resolutions/${encodeURIComponent(id)}`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update resolution (${res.status})`);
        }
        return await res.json();
    },

    async transitionResolutionStatus(id, data) {
        const res = await fetch(`/api/v1/support/technical/resolutions/${encodeURIComponent(id)}/transition`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to transition resolution (${res.status})`);
        }
        return await res.json();
    },

    async getResolutionEvents(id) {
        const res = await fetch(`/api/v1/support/technical/resolutions/${encodeURIComponent(id)}/events`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch resolution events (${res.status})`);
        }
        return await res.json();
    },

    async approveResolution(id, data) {
        const res = await fetch(`/api/v1/support/technical/resolutions/${encodeURIComponent(id)}/approve`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to approve resolution (${res.status})`);
        }
        return await res.json();
    },

    async rejectResolution(id, data) {
        const res = await fetch(`/api/v1/support/technical/resolutions/${encodeURIComponent(id)}/reject`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to reject resolution (${res.status})`);
        }
        return await res.json();
    },

    async reopenResolution(id, data) {
        const res = await fetch(`/api/v1/support/technical/resolutions/${encodeURIComponent(id)}/reopen`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to reopen resolution (${res.status})`);
        }
        return await res.json();
    },

    async getResolutionReviews(id) {
        const res = await fetch(`/api/v1/support/technical/resolutions/${encodeURIComponent(id)}/reviews`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch resolution reviews (${res.status})`);
        }
        return await res.json();
    },

    async getResolutionReopens(id) {
        const res = await fetch(`/api/v1/support/technical/resolutions/${encodeURIComponent(id)}/reopens`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch resolution reopens (${res.status})`);
        }
        return await res.json();
    },

    // Verification Plans & Criteria
    async createVerificationPlan(resolutionId, data) {
        const res = await fetch(`/api/v1/support/technical/verification-plans/resolution/${encodeURIComponent(resolutionId)}`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create verification plan (${res.status})`);
        }
        return await res.json();
    },

    async getVerificationPlanById(planId) {
        const res = await fetch(`/api/v1/support/technical/verification-plans/${encodeURIComponent(planId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch verification plan (${res.status})`);
        }
        return await res.json();
    },

    async getActiveVerificationPlan(resolutionId) {
        const res = await fetch(`/api/v1/support/technical/verification-plans/resolution/${encodeURIComponent(resolutionId)}/active`, {
            headers: getAuthHeaders()
        });
        if (res.status === 204) return null;
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch active verification plan (${res.status})`);
        }
        return await res.json();
    },

    async updateVerificationPlanStatus(planId, status) {
        const res = await fetch(`/api/v1/support/technical/verification-plans/${encodeURIComponent(planId)}/status?status=${encodeURIComponent(status)}`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update plan status (${res.status})`);
        }
        return await res.json();
    },

    async addVerificationCriterion(planId, data) {
        const res = await fetch(`/api/v1/support/technical/verification-plans/${encodeURIComponent(planId)}/criteria`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to add verification criterion (${res.status})`);
        }
        return await res.json();
    },

    async updateVerificationCriterion(planId, criterionRef, data) {
        const res = await fetch(`/api/v1/support/technical/verification-plans/${encodeURIComponent(planId)}/criteria/${encodeURIComponent(criterionRef)}`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update criterion (${res.status})`);
        }
        return await res.json();
    },

    async getVerificationCriteria(planId) {
        const res = await fetch(`/api/v1/support/technical/verification-plans/${encodeURIComponent(planId)}/criteria`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch criteria (${res.status})`);
        }
        return await res.json();
    },

    async recordVerificationExecution(planId, criterionRef, data) {
        const res = await fetch(`/api/v1/support/technical/verification-plans/${encodeURIComponent(planId)}/criteria/${encodeURIComponent(criterionRef)}/executions`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to record execution (${res.status})`);
        }
        return await res.json();
    },

    async getVerificationExecutionsForCriterion(planId, criterionRef) {
        const res = await fetch(`/api/v1/support/technical/verification-plans/${encodeURIComponent(planId)}/criteria/${encodeURIComponent(criterionRef)}/executions`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch executions for criterion (${res.status})`);
        }
        return await res.json();
    },

    async getVerificationExecutionsForPlan(planId) {
        const res = await fetch(`/api/v1/support/technical/verification-plans/${encodeURIComponent(planId)}/executions`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch executions for plan (${res.status})`);
        }
        return await res.json();
    },

    // Regression Evidence
    async addRegressionEvidence(resolutionId, data) {
        const res = await fetch(`/api/v1/support/technical/regression-evidence/resolution/${encodeURIComponent(resolutionId)}`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to add regression evidence (${res.status})`);
        }
        return await res.json();
    },

    async getRegressionEvidenceForResolution(resolutionId) {
        const res = await fetch(`/api/v1/support/technical/regression-evidence/resolution/${encodeURIComponent(resolutionId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch regression evidence (${res.status})`);
        }
        return await res.json();
    },

    async reviewRegressionEvidence(resolutionId, evidenceRef, data) {
        const res = await fetch(`/api/v1/support/technical/regression-evidence/resolution/${encodeURIComponent(resolutionId)}/evidence/${encodeURIComponent(evidenceRef)}/review`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to review regression evidence (${res.status})`);
        }
        return await res.json();
    },

    // Module 65 Convenience Aliases & Helpers
    async listResolutions(params = {}) {
        return await this.searchResolutions(params);
    },

    async getResolution(resolutionId) {
        return await this.getResolutionById(resolutionId);
    },

    // =========================================================================
    // Module 66: Billing Support Service & Subscription Case Management APIs
    // =========================================================================

    async getBillingStats() {
        const res = await fetch('/api/v1/support/billing/cases/stats', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch billing case stats (${res.status})`);
        }
        return await res.json();
    },

    async searchBillingCases(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.query) queryParams.append('query', params.query);
        if (params.category && params.category !== 'ALL') queryParams.append('category', params.category);
        if (params.status && params.status !== 'ALL') queryParams.append('status', params.status);
        if (params.priority && params.priority !== 'ALL') queryParams.append('priority', params.priority);
        if (params.specialistId) queryParams.append('specialistId', params.specialistId);
        if (params.companyId) queryParams.append('companyId', params.companyId);
        if (params.userId) queryParams.append('userId', params.userId);
        if (params.page !== undefined) queryParams.append('page', params.page);
        if (params.size !== undefined) queryParams.append('size', params.size);
        if (params.sortBy) queryParams.append('sortBy', params.sortBy);
        if (params.direction) queryParams.append('direction', params.direction);

        const qs = queryParams.toString();
        const url = `/api/v1/support/billing/cases${qs ? '?' + qs : ''}`;
        const res = await fetch(url, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to search billing cases (${res.status})`);
        }
        return await res.json();
    },

    async getBillingCaseById(id) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(id)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch billing case (${res.status})`);
        }
        return await res.json();
    },

    async createBillingCase(data) {
        const res = await fetch('/api/v1/support/billing/cases', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create billing case (${res.status})`);
        }
        return await res.json();
    },

    async assignBillingCase(id, data) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(id)}/assign`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to assign billing case (${res.status})`);
        }
        return await res.json();
    },

    async transitionBillingCase(id, data) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(id)}/transition`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to transition billing case status (${res.status})`);
        }
        return await res.json();
    },

    async resolveBillingCase(id, data) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(id)}/resolve`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to resolve billing case (${res.status})`);
        }
        return await res.json();
    },

    async reopenBillingCase(id, data) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(id)}/reopen`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to reopen billing case (${res.status})`);
        }
        return await res.json();
    },

    async getBillingCaseEvents(id) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(id)}/events`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch billing case events (${res.status})`);
        }
        return await res.json();
    },

    async recordBillingInvestigation(caseId, data) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/investigations`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to record billing investigation (${res.status})`);
        }
        return await res.json();
    },

    async getBillingInvestigations(caseId) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/investigations`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch investigations (${res.status})`);
        }
        return await res.json();
    },

    async diagnoseSubscription(subscriptionId) {
        const res = await fetch(`/api/v1/support/billing/subscriptions/${encodeURIComponent(subscriptionId)}/diagnose`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to diagnose subscription (${res.status})`);
        }
        return await res.json();
    },

    async createRefundInquiry(caseId, data) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/refund-inquiries`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create refund inquiry (${res.status})`);
        }
        return await res.json();
    },

    async getRefundInquiries(caseId) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/refund-inquiries`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch refund inquiries (${res.status})`);
        }
        return await res.json();
    },

    async reviewRefundInquiry(inquiryId, data) {
        const res = await fetch(`/api/v1/support/billing/refund-inquiries/${encodeURIComponent(inquiryId)}/review`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to review refund inquiry (${res.status})`);
        }
        return await res.json();
    },

    async escalateBillingCase(caseId, data) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/escalations`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to escalate billing case (${res.status})`);
        }
        return await res.json();
    },

    async getBillingEscalations(caseId) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/escalations`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch billing escalations (${res.status})`);
        }
        return await res.json();
    },

    async resolveBillingEscalation(escalationId, data) {
        const res = await fetch(`/api/v1/support/billing/escalations/${encodeURIComponent(escalationId)}/resolve`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to resolve billing escalation (${res.status})`);
        }
        return await res.json();
    },

    async addBillingInternalNote(caseId, data) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/notes`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to add internal note (${res.status})`);
        }
        return await res.json();
    },

    async getBillingInternalNotes(caseId) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/notes`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch internal notes (${res.status})`);
        }
        return await res.json();
    },

    async sendBillingCommunication(caseId, data) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/communications`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to send customer communication (${res.status})`);
        }
        return await res.json();
    },

    async getBillingCommunications(caseId, customerVisibleOnly = false) {
        const res = await fetch(`/api/v1/support/billing/cases/${encodeURIComponent(caseId)}/communications?customerVisibleOnly=${customerVisibleOnly}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch communications (${res.status})`);
        }
        return await res.json();
    },

    async getPaymentsBySubscription(subscriptionId) {
        const res = await fetch(`/api/v1/support/billing/context/subscriptions/${encodeURIComponent(subscriptionId)}/payments`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch subscription payments (${res.status})`);
        }
        return await res.json();
    },

    async getPaymentByTransactionId(transactionId) {
        const res = await fetch(`/api/v1/support/billing/context/payments/${encodeURIComponent(transactionId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch payment transaction (${res.status})`);
        }
        return await res.json();
    },

    async getInvoicesBySubscription(subscriptionId) {
        const res = await fetch(`/api/v1/support/billing/context/subscriptions/${encodeURIComponent(subscriptionId)}/invoices`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch subscription invoices (${res.status})`);
        }
        return await res.json();
    },

    async getInvoiceById(invoiceId) {
        const res = await fetch(`/api/v1/support/billing/context/invoices/${encodeURIComponent(invoiceId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch invoice (${res.status})`);
        }
        return await res.json();
    },

    // =========================================================================
    // Module 67: Payment Failures, Invoices, Receipts & Transaction Investigation
    // =========================================================================

    async getTransactionStats() {
        const res = await fetch('/api/v1/support/billing/transactions/stats', {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch transaction stats (${res.status})`);
        }
        return await res.json();
    },

    async searchTransactions(params = {}) {
        const q = new URLSearchParams();
        if (params.status && params.status !== 'ALL') q.set('status', params.status);
        if (params.customerId) q.set('customerId', params.customerId);
        if (params.subscriptionId) q.set('subscriptionId', params.subscriptionId);
        if (params.query) q.set('query', params.query);
        if (params.page !== undefined) q.set('page', params.page);
        if (params.size !== undefined) q.set('size', params.size);

        const res = await fetch(`/api/v1/support/billing/transactions?${q.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to search transactions (${res.status})`);
        }
        return await res.json();
    },

    async getTransactionDetail(id) {
        const res = await fetch(`/api/v1/support/billing/transactions/${encodeURIComponent(id)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch transaction detail (${res.status})`);
        }
        return await res.json();
    },

    async getTransactionByNo(txNo) {
        const res = await fetch(`/api/v1/support/billing/transactions/no/${encodeURIComponent(txNo)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch transaction by number (${res.status})`);
        }
        return await res.json();
    },

    async getDuplicateCandidates(id) {
        const res = await fetch(`/api/v1/support/billing/transactions/${encodeURIComponent(id)}/duplicates`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch duplicate candidates (${res.status})`);
        }
        return await res.json();
    },

    async diagnosePaymentFailure(id) {
        const res = await fetch(`/api/v1/support/billing/transactions/${encodeURIComponent(id)}/diagnosis`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to diagnose payment failure (${res.status})`);
        }
        return await res.json();
    },

    async verifyTransactionStatus(id) {
        const res = await fetch(`/api/v1/support/billing/transactions/${encodeURIComponent(id)}/verify`, {
            method: 'POST',
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to verify transaction status (${res.status})`);
        }
        return await res.json();
    },

    async getTransactionRelationships(id) {
        const res = await fetch(`/api/v1/support/billing/transactions/${encodeURIComponent(id)}/relationships`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch transaction relationships (${res.status})`);
        }
        return await res.json();
    },

    async createTransactionInvestigation(data) {
        const res = await fetch('/api/v1/support/billing/transaction-investigations', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to create transaction investigation (${res.status})`);
        }
        return await res.json();
    },

    async getTransactionInvestigation(id) {
        const res = await fetch(`/api/v1/support/billing/transaction-investigations/${encodeURIComponent(id)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch transaction investigation (${res.status})`);
        }
        return await res.json();
    },

    async getInvestigationsForTransaction(transactionId) {
        const res = await fetch(`/api/v1/support/billing/transaction-investigations/tx/${encodeURIComponent(transactionId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch investigations (${res.status})`);
        }
        return await res.json();
    },

    async searchTransactionInvestigations(params = {}) {
        const q = new URLSearchParams();
        if (params.status && params.status !== 'ALL') q.set('status', params.status);
        if (params.category && params.category !== 'ALL') q.set('category', params.category);
        if (params.discrepancyType && params.discrepancyType !== 'ALL') q.set('discrepancyType', params.discrepancyType);
        if (params.query) q.set('query', params.query);
        if (params.page !== undefined) q.set('page', params.page);
        if (params.size !== undefined) q.set('size', params.size);

        const res = await fetch(`/api/v1/support/billing/transaction-investigations?${q.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to search investigations (${res.status})`);
        }
        return await res.json();
    },

    async updateTransactionInvestigation(id, data) {
        const res = await fetch(`/api/v1/support/billing/transaction-investigations/${encodeURIComponent(id)}`, {
            method: 'PUT',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to update investigation (${res.status})`);
        }
        return await res.json();
    },

    async resolveTransactionInvestigation(id, data) {
        const res = await fetch(`/api/v1/support/billing/transaction-investigations/${encodeURIComponent(id)}/resolve`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to resolve investigation (${res.status})`);
        }
        return await res.json();
    },

    async addTransactionNote(id, data) {
        const res = await fetch(`/api/v1/support/billing/transaction-investigations/${encodeURIComponent(id)}/notes`, {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to add transaction note (${res.status})`);
        }
        return await res.json();
    },

    async getTransactionNotes(id) {
        const res = await fetch(`/api/v1/support/billing/transaction-investigations/${encodeURIComponent(id)}/notes`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch transaction notes (${res.status})`);
        }
        return await res.json();
    },

    async getTransactionEvents(id) {
        const res = await fetch(`/api/v1/support/billing/transaction-investigations/${encodeURIComponent(id)}/events`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch transaction events (${res.status})`);
        }
        return await res.json();
    },

    async verifyInvoiceDetail(id) {
        const res = await fetch(`/api/v1/support/billing/invoices/${encodeURIComponent(id)}/verify`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to verify invoice (${res.status})`);
        }
        return await res.json();
    },

    async getInvoiceByTransactionId(transactionId) {
        const res = await fetch(`/api/v1/support/billing/invoices/tx/${encodeURIComponent(transactionId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch invoice by transaction (${res.status})`);
        }
        return await res.json();
    },

    async verifyReceiptDetail(id) {
        const res = await fetch(`/api/v1/support/billing/receipts/${encodeURIComponent(id)}/verify`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to verify receipt (${res.status})`);
        }
        return await res.json();
    },

    async getReceiptByTransactionId(transactionId) {
        const res = await fetch(`/api/v1/support/billing/receipts/tx/${encodeURIComponent(transactionId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch receipt by transaction (${res.status})`);
        }
        return await res.json();
    },

    async issuePaymentReceipt(data) {
        const res = await fetch('/api/v1/support/billing/receipts', {
            method: 'POST',
            headers: {
                ...getAuthHeaders(),
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to issue payment receipt (${res.status})`);
        }
        return await res.json();
    },

    async searchReceipts(params = {}) {
        const q = new URLSearchParams();
        if (params.status && params.status !== 'ALL') q.set('status', params.status);
        if (params.query) q.set('query', params.query);
        if (params.page !== undefined) q.set('page', params.page);
        if (params.size !== undefined) q.set('size', params.size);

        const res = await fetch(`/api/v1/support/billing/receipts?${q.toString()}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to search receipts (${res.status})`);
        }
        return await res.json();
    },

    async getTransactionWebhooks(transactionId) {
        const res = await fetch(`/api/v1/support/billing/webhooks/tx/${encodeURIComponent(transactionId)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch transaction webhooks (${res.status})`);
        }
        return await res.json();
    },

    async getWebhookDetail(id) {
        const res = await fetch(`/api/v1/support/billing/webhooks/${encodeURIComponent(id)}`, {
            headers: getAuthHeaders()
        });
        if (!res.ok) {
            const err = await res.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch webhook detail (${res.status})`);
        }
        return await res.json();
    }
};

export const fetchSlaPolicies = (p) => agentApi.getSlaPolicies(p);
export const fetchSlaPolicy = (id) => agentApi.getSlaPolicy(id);
export const createSlaPolicy = (d) => agentApi.createSlaPolicy(d);
export const updateSlaPolicy = (id, d) => agentApi.updateSlaPolicy(id, d);
export const validateSlaPolicy = (id) => agentApi.validateSlaPolicy(id);
export const activateSlaPolicy = (id) => agentApi.activateSlaPolicy(id);
export const deactivateSlaPolicy = (id) => agentApi.deactivateSlaPolicy(id);
export const fetchSlaPolicyVersions = (id) => agentApi.getSlaPolicyVersions(id);
export const resolveTicketSla = (c) => agentApi.resolveTicketSla(c);
export const fetchTicketSlaAssignment = (r) => agentApi.getTicketSlaAssignment(r);

export const fetchDeliverySummary = () => agentApi.getCommunicationDeliverySummary();
export const fetchDeliveryRecords = (p) => agentApi.getCommunicationDeliveries(p);
export const fetchDeliveryDetails = (i) => agentApi.getCommunicationDelivery(i);
export const retryDeliveryRecord = (i, r) => agentApi.retryCommunicationDelivery(i, r);
export const cancelDeliveryRecord = (i, r) => agentApi.cancelCommunicationDelivery(i, r);
export const fetchDeliveryPolicies = () => agentApi.getCommunicationDeliveryPolicies();

export const fetchCustomerIdentities = (c) => agentApi.getCustomerIdentities(c);
export const linkCustomerIdentity = (c, d) => agentApi.linkCustomerIdentity(c, d);
export const verifyCustomerIdentity = (i, d) => agentApi.verifyCustomerIdentity(i, d);
export const revokeCustomerIdentity = (i, r) => agentApi.revokeCustomerIdentity(i, r);
export const fetchCustomerContinuitySummary = (c) => agentApi.getCustomerContinuitySummary(c);
export const fetchIdentityConflicts = () => agentApi.getIdentityConflicts();
export const resolveIdentityConflict = (c, d) => agentApi.resolveIdentityConflict(c, d);
export const associateInteractionToTicket = (d) => agentApi.associateInteractionToTicket(d);
export const lookupCustomerByIdentifier = (t, i) => agentApi.lookupCustomerByIdentifier(t, i);

export const fetchAgentInbox = (c) => agentApi.getAgentInbox(c);
export const fetchAgentInboxCounts = () => agentApi.getAgentInboxCounts();
export const fetchAgentTicketDetail = (r) => agentApi.getTicketDetails(r);
export const fetchAvailableTransitions = (r) => agentApi.getAvailableTransitions(r);
export const transitionTicketStatus = (r, s, re) => agentApi.transitionTicketStatus(r, s, re);
export const fetchTicketMessages = (r, p, s) => agentApi.getConversationMessages(r, p, s);
export const postTicketMessage = (r, c) => agentApi.postConversationMessage(r, c);
export const fetchInternalNotes = (r) => agentApi.getInternalNotes(r);
export const createInternalNote = (r, c, t) => agentApi.postInternalNote(r, c, t);
export const fetchTicketAttachments = (r) => agentApi.getAttachments(r);
export const uploadTicketAttachment = (r, f, v, m, n) => agentApi.uploadAttachment(r, f, v, m, n);
export const fetchSavedReplies = (c) => agentApi.getSavedReplies(c);
export const fetchMyAvailability = () => agentApi.getMyAvailability();
export const updateMyAvailability = (s) => agentApi.updateMyAvailability(s);
export const fetchQueues = () => agentApi.getQueues();
export const updateTicketClassification = (r, c) => agentApi.updateTicketClassification(r, c);
export const manualRerouteTicket = (r, q, re) => agentApi.manualRerouteTicket(r, q, re);
export const fetchTicketAttachmentsEvidence = (r, s) => agentApi.fetchTicketAttachmentsEvidence(r, s);
export const fetchTicketRoutingHistory = (r) => agentApi.getOwnershipHistory(r);
export const fetchTicketEmailDeliveries = (r) => agentApi.getTicketEmailDeliveries(r);
export const retryTicketEmailDelivery = (r, d) => agentApi.retryTicketEmailDelivery(r, d);
export const fetchTicketEmailCorrelation = (r) => agentApi.getTicketEmailCorrelation(r);
export const ingestInboundEmail = (p) => agentApi.ingestInboundEmail(p);
export const fetchLiveChatQueue = (q) => agentApi.getLiveChatQueue(q);
export const fetchAgentActiveChats = () => agentApi.getAgentActiveChats();
export const acceptLiveChat = (s) => agentApi.acceptChatSession(s);
export const fetchChatSession = (s) => agentApi.getChatSession(s);
export const fetchChatMessages = (s, p, sz) => agentApi.getChatMessages(s, p, sz);
export const postChatMessage = (s, c) => agentApi.postChatMessage(s, c);
export const convertChatToTicket = (s, o) => agentApi.convertChatToTicket(s, o);
export const endChatSession = (s, r) => agentApi.endChatSession(s, r);
export const fetchChatAvailability = () => agentApi.getChatAvailability();

export const fetchBusinessSchedules = (t) => agentApi.getBusinessSchedules(t);
export const fetchBusinessSchedule = (id) => agentApi.getBusinessSchedule(id);
export const createBusinessSchedule = (d) => agentApi.createBusinessSchedule(d);
export const updateBusinessSchedule = (id, d) => agentApi.updateBusinessSchedule(id, d);
export const activateBusinessSchedule = (id) => agentApi.activateBusinessSchedule(id);
export const deactivateBusinessSchedule = (id) => agentApi.deactivateBusinessSchedule(id);
export const fetchHolidayCalendars = (t) => agentApi.getHolidayCalendars(t);
export const fetchHolidayCalendar = (id) => agentApi.getHolidayCalendar(id);
export const createHolidayCalendar = (d) => agentApi.createHolidayCalendar(d);
export const updateHolidayCalendar = (id, d) => agentApi.updateHolidayCalendar(id, d);
export const addCalendarHoliday = (cid, d) => agentApi.addHoliday(cid, d);
export const removeCalendarHoliday = (cid, hid) => agentApi.removeHoliday(cid, hid);
export const previewBusinessTimeCalculation = (d) => agentApi.previewBusinessTime(d);
export const fetchTicketSlaClocks = (r) => agentApi.getTicketSlaClocks(r);
export const fetchSlaClock = (id) => agentApi.getSlaClock(id);
export const transitionSlaClock = (id, s, r) => agentApi.transitionSlaClock(id, s, r);
export const initializeTicketSlaClocks = (r) => agentApi.initializeTicketSlaClocks(r);
export const fetchSlaClockTransitions = (id) => agentApi.getSlaClockTransitions(id);
export const fetchTicketSlaDeadlines = (r) => agentApi.getTicketSlaDeadlines(r);
export const fetchSlaDeadlinesList = (p) => agentApi.listSlaDeadlines(p);
export const recalculateTicketSlaDeadlines = (r, re) => agentApi.recalculateSlaDeadlines(r, re);
export const fetchSlaDeadlineHistory = (r) => agentApi.getSlaDeadlineHistory(r);
export const fetchSlaBreaches = (p) => agentApi.getSlaBreaches(p);
export const fetchSlaBreachDetails = (id) => agentApi.getSlaBreach(id);
export const runSlaBreachEvaluation = (t) => agentApi.evaluateSlaBreaches(t);
export const runTicketSlaBreachEvaluation = (r, t) => agentApi.evaluateTicketSlaBreaches(r, t);

export const fetchEscalationPolicies = (p) => agentApi.getEscalationPolicies(p);
export const fetchEscalationPolicy = (id) => agentApi.getEscalationPolicy(id);
export const createEscalationPolicy = (d) => agentApi.createEscalationPolicy(d);
export const validateEscalationPolicy = (id) => agentApi.validateEscalationPolicy(id);
export const activateEscalationPolicy = (id) => agentApi.activateEscalationPolicy(id);
export const deactivateEscalationPolicy = (id) => agentApi.deactivateEscalationPolicy(id);
export const fetchTicketEscalations = (r) => agentApi.getTicketEscalations(r);
export const fetchEscalationHistory = (id) => agentApi.getEscalationHistory(id);
export const triggerTicketEscalation = (d) => agentApi.triggerEscalation(d);
export const acknowledgeTicketEscalation = (id, r) => agentApi.acknowledgeEscalation(id, r);
export const advanceTicketEscalation = (id, r) => agentApi.advanceEscalation(id, r);
export const cancelTicketEscalation = (id, r) => agentApi.cancelEscalation(id, r);

// Module 50 Exports
export const fetchSlaComplianceOverview = (c) => agentApi.getSlaComplianceOverview(c);
export const fetchSlaBreachReport = (c) => agentApi.getSlaBreachReport(c);
export const exportSlaComplianceReport = (c) => agentApi.exportSlaComplianceReport(c);
export const fetchBreachInvestigations = (c) => agentApi.getBreachInvestigations(c);
export const fetchBreachInvestigation = (id) => agentApi.getBreachInvestigation(id);
export const fetchBreachInvestigationByBreach = (bId) => agentApi.getBreachInvestigationByBreach(bId);
export const createBreachInvestigation = (d) => agentApi.createBreachInvestigation(d);
export const updateBreachInvestigation = (id, d) => agentApi.updateBreachInvestigation(id, d);
export const assignInvestigator = (id, d) => agentApi.assignInvestigator(id, d);
export const reviewBreachInvestigation = (id, d) => agentApi.reviewBreachInvestigation(id, d);
export const completeBreachInvestigation = (id, n) => agentApi.completeBreachInvestigation(id, n);
export const cancelBreachInvestigation = (id, r) => agentApi.cancelBreachInvestigation(id, r);
export const fetchBreachInvestigationHistory = (id) => agentApi.getBreachInvestigationHistory(id);
export const fetchCorrectiveActions = (c) => agentApi.getCorrectiveActions(c);
export const fetchCorrectiveAction = (id) => agentApi.getCorrectiveAction(id);
export const fetchCorrectiveActionsForInvestigation = (iId) => agentApi.getCorrectiveActionsForInvestigation(iId);
export const createCorrectiveAction = (d) => agentApi.createCorrectiveAction(d);
export const updateCorrectiveAction = (id, d) => agentApi.updateCorrectiveAction(id, d);
export const updateCorrectiveActionProgress = (id, d) => agentApi.updateCorrectiveActionProgress(id, d);
export const completeCorrectiveAction = (id, d) => agentApi.completeCorrectiveAction(id, d);
export const verifyCorrectiveAction = (id, d) => agentApi.verifyCorrectiveAction(id, d);
export const reopenCorrectiveAction = (id, r) => agentApi.reopenCorrectiveAction(id, r);
export const cancelCorrectiveAction = (id, r) => agentApi.cancelCorrectiveAction(id, r);
export const fetchCorrectiveActionHistory = (id) => agentApi.getCorrectiveActionHistory(id);

// Module 51 Exports: Support Administration & Configuration Governance
export const fetchSupportAdminOverview = () => agentApi.getSupportAdminOverview();
export const fetchSupportAdminDomains = () => agentApi.getSupportAdminDomains();
export const fetchSupportAdminDomain = (code) => agentApi.getSupportAdminDomain(code);
export const validateSupportConfig = (d) => agentApi.validateSupportConfig(d);
export const executeSupportAdminOperation = (d) => agentApi.executeSupportAdminOperation(d);
export const fetchSupportAdminAudit = (c) => agentApi.getSupportAdminAudit(c);

// Module 52 Exports: Support Team, Department & Specialist Queue Management
export const fetchSupportDepartments = (p) => agentApi.getSupportDepartments(p);
export const fetchSupportDepartment = (id) => agentApi.getSupportDepartment(id);
export const fetchDepartmentSummary = () => agentApi.getSupportDepartmentSummary();
export const createSupportDepartment = (d) => agentApi.createSupportDepartment(d);
export const updateSupportDepartment = (id, d) => agentApi.updateSupportDepartment(id, d);
export const updateSupportDepartmentStatus = (id, d) => agentApi.updateSupportDepartmentStatus(id, d);
export const fetchDepartmentTeams = (id) => agentApi.getDepartmentTeams(id);
export const fetchDepartmentQueues = (id) => agentApi.getDepartmentQueues(id);
export const fetchSupportTeams = (p) => agentApi.getSupportTeams(p);
export const fetchSupportTeam = (id) => agentApi.getSupportTeam(id);
export const fetchSupportTeamSummary = () => agentApi.getSupportTeamSummary();
export const createSupportTeam = (d) => agentApi.createSupportTeam(d);
export const updateSupportTeam = (id, d) => agentApi.updateSupportTeam(id, d);
export const updateSupportTeamStatus = (id, d) => agentApi.updateSupportTeamStatus(id, d);
export const fetchSupportTeamMembers = (id, s) => agentApi.getSupportTeamMembers(id, s);
export const addSupportTeamMember = (id, d) => agentApi.addSupportTeamMember(id, d);
export const updateSupportTeamMemberStatus = (tId, mId, d) => agentApi.updateSupportTeamMemberStatus(tId, mId, d);
export const fetchSupportQueues = (p) => agentApi.getSupportQueues(p);
export const fetchSupportQueue = (id) => agentApi.getSupportQueue(id);
export const createSupportQueue = (d) => agentApi.createSupportQueue(d);
export const updateSupportQueue = (id, d) => agentApi.updateSupportQueue(id, d);
export const disableSupportQueue = (id) => agentApi.disableSupportQueue(id);
export const fetchSupportQueueMembers = (id) => agentApi.getSupportQueueMembers(id);
export const addSupportQueueMember = (id, d) => agentApi.addSupportQueueMember(id, d);
export const removeSupportQueueMember = (id, uId) => agentApi.removeSupportQueueMember(id, uId);

// Module 53 Exports: Support Manager Workspace & Operational Control
export const fetchManagerDashboardSummary = (c) => agentApi.getManagerDashboardSummary(c);
export const fetchManagerTeamsOverview = (c) => agentApi.getManagerTeamsOverview(c);
export const fetchManagerQueuesOverview = (c) => agentApi.getManagerQueuesOverview(c);
export const fetchManagerAttentionItems = (c) => agentApi.getManagerAttentionItems(c);
export const fetchManagerActivity = (c) => agentApi.getManagerActivity(c);
export const fetchManagerThresholds = (c) => agentApi.getManagerThresholds(c);
export const updateManagerThresholds = (d, c) => agentApi.updateManagerThresholds(d, c);
export const fetchManagerSavedViews = () => agentApi.getManagerSavedViews();
export const createManagerSavedView = (d) => agentApi.createManagerSavedView(d);
export const deleteManagerSavedView = (id) => agentApi.deleteManagerSavedView(id);

// Module 54 Exports: Workload Balancing, Skill-Based Routing & Capacity Planning
export const fetchCapacityOverview = (c) => agentApi.getCapacityOverview(c);
export const fetchAgentCapacities = (c) => agentApi.getAgentCapacities(c);
export const fetchTeamCapacities = (c) => agentApi.getTeamCapacities(c);
export const fetchQueueCapacities = (c) => agentApi.getQueueCapacities(c);
export const fetchCapacityShortages = (c) => agentApi.getCapacityShortages(c);
export const fetchRoutingPolicies = (c) => agentApi.getRoutingPolicies(c);
export const fetchRoutingPolicy = (id) => agentApi.getRoutingPolicy(id);
export const createRoutingPolicy = (d) => agentApi.createRoutingPolicy(d);
export const updateRoutingPolicy = (id, d) => agentApi.updateRoutingPolicy(id, d);
export const updateRoutingPolicyStatus = (id, a) => agentApi.updateRoutingPolicyStatus(id, a);
export const fetchSkillCoverage = (c) => agentApi.getSkillCoverage(c);
export const previewTicketRouting = (d, c) => agentApi.previewTicketRouting(d, c);
export const executeTicketRouting = (r, c) => agentApi.executeTicketRouting(r, c);
export const fetchRoutingDecisions = (c) => agentApi.getRoutingDecisions(c);

// Module 55 Exports: Workflow Configuration, Versioning & Administrative Audit
export const fetchWorkflowConfigurationsOverview = (s) => agentApi.getWorkflowConfigurationsOverview(s);
export const fetchWorkflowConfigurations = (p) => agentApi.getWorkflowConfigurations(p);
export const fetchWorkflowConfiguration = (id) => agentApi.getWorkflowConfiguration(id);
export const createWorkflowConfiguration = (d) => agentApi.createWorkflowConfiguration(d);
export const updateWorkflowDraft = (id, d) => agentApi.updateWorkflowDraft(id, d);
export const validateWorkflowDraft = (id, d) => agentApi.validateWorkflowDraft(id, d);
export const publishWorkflowConfiguration = (id, d) => agentApi.publishWorkflowConfiguration(id, d);
export const fetchWorkflowVersions = (id) => agentApi.getWorkflowVersions(id);
export const fetchWorkflowVersionDetail = (id, v) => agentApi.getWorkflowVersionDetail(id, v);
export const compareWorkflowVersions = (id, s, t) => agentApi.compareWorkflowVersions(id, s, t);
export const restoreWorkflowVersion = (id, v, d) => agentApi.restoreWorkflowVersion(id, v, d);
export const archiveWorkflowConfiguration = (id) => agentApi.archiveWorkflowConfiguration(id);
export const fetchWorkflowAuditLogs = (p) => agentApi.getWorkflowAuditLogs(p);

// Module 56 Exports: Knowledge Base Service & Article Lifecycle Management
export const fetchKnowledgeBaseOverview = (s) => agentApi.getKnowledgeBaseOverview(s);
export const fetchPublishedKnowledgeArticles = (p) => agentApi.getPublishedKnowledgeArticles(p);
export const fetchPublishedKnowledgeArticle = (id) => agentApi.getPublishedKnowledgeArticle(id);
export const fetchManagementKnowledgeArticles = (p) => agentApi.getManagementKnowledgeArticles(p);
export const fetchManagementKnowledgeArticle = (id) => agentApi.getManagementKnowledgeArticle(id);
export const createKnowledgeArticle = (d) => agentApi.createKnowledgeArticle(d);
export const updateKnowledgeArticle = (id, d) => agentApi.updateKnowledgeArticle(id, d);
export const previewKnowledgeArticle = (id) => agentApi.previewKnowledgeArticle(id);
export const publishKnowledgeArticle = (id) => agentApi.publishKnowledgeArticle(id);
export const unpublishKnowledgeArticle = (id) => agentApi.unpublishKnowledgeArticle(id);
export const archiveKnowledgeArticle = (id) => agentApi.archiveKnowledgeArticle(id);

// Module 57 Exports: Knowledge Categories, Article Versioning & Publishing Approval
export const fetchReaderKnowledgeCategories = () => agentApi.getReaderKnowledgeCategories();
export const fetchAdminKnowledgeCategories = (flat) => agentApi.getAdminKnowledgeCategories(flat);
export const fetchKnowledgeCategoryDetail = (id) => agentApi.getKnowledgeCategoryDetail(id);
export const createKnowledgeCategory = (d) => agentApi.createKnowledgeCategory(d);
export const updateKnowledgeCategory = (id, d) => agentApi.updateKnowledgeCategory(id, d);
export const fetchArticleRevisions = (id, p, s) => agentApi.getArticleRevisions(id, p, s);
export const fetchArticleRevisionDetail = (id, v) => agentApi.getArticleRevisionDetail(id, v);
export const compareArticleRevisions = (id, s, t) => agentApi.compareArticleRevisions(id, s, t);
export const restoreArticleRevision = (id, v) => agentApi.restoreArticleRevision(id, v);
export const submitArticleApproval = (id, d) => agentApi.submitArticleApproval(id, d);
export const fetchArticleApprovalRequests = (s, p, sz) => agentApi.getArticleApprovalRequests(s, p, sz);
export const fetchArticleApprovalRequestDetail = (id) => agentApi.getArticleApprovalRequestDetail(id);
export const approveArticleRequest = (id, d) => agentApi.approveArticleRequest(id, d);
export const rejectArticleRequest = (id, d) => agentApi.rejectArticleRequest(id, d);
export const withdrawArticleRequest = (id) => agentApi.withdrawArticleRequest(id);

// Module 58 Exports: Role-Specific Help Center & Contextual Knowledge Discovery
export const fetchHelpCenterLanding = () => agentApi.getHelpCenterLanding();
export const fetchContextualArticles = (c, t, cat, l) => agentApi.getContextualArticles(c, t, cat, l);
export const fetchRoleRelevantArticles = (r, l, p) => agentApi.getRoleRelevantArticles(r, l, p);
export const searchHelpArticles = (q, cat, p, s) => agentApi.searchHelpArticles(q, cat, p, s);
export const fetchSupportedHelpContexts = () => agentApi.getSupportedHelpContexts();
export const fetchContextMappings = (c, a) => agentApi.getContextMappings(c, a);
export const fetchContextMappingDetail = (id) => agentApi.getContextMappingDetail(id);
export const createContextMapping = (d) => agentApi.createContextMapping(d);
export const updateContextMapping = (id, d) => agentApi.updateContextMapping(id, d);
export const updateContextMappingStatus = (id, a) => agentApi.updateContextMappingStatus(id, a);
export const deleteContextMapping = (id) => agentApi.deleteContextMapping(id);

// Module 59 Exports: Guided Troubleshooting, Self-Service Resolution & Support Deflection
export const fetchTroubleshootingFlows = (p) => agentApi.getTroubleshootingFlows(p);
export const fetchTroubleshootingFlowDetail = (id) => agentApi.getTroubleshootingFlowDetail(id);
export const startTroubleshootingSession = (d) => agentApi.startTroubleshootingSession(d);
export const fetchTroubleshootingSession = (id) => agentApi.getTroubleshootingSession(id);
export const submitTroubleshootingAnswer = (id, d) => agentApi.submitTroubleshootingAnswer(id, d);
export const resumeTroubleshootingSession = (id) => agentApi.resumeTroubleshootingSession(id);
export const completeTroubleshootingSession = (id) => agentApi.completeTroubleshootingSession(id);
export const recordTroubleshootingResolution = (id, d) => agentApi.recordTroubleshootingResolution(id, d);
export const escalateTroubleshootingSession = (id, d) => agentApi.escalateTroubleshootingSession(id, d);
export const fetchAdminTroubleshootingFlows = (p) => agentApi.getAdminTroubleshootingFlows(p);
export const fetchAdminTroubleshootingFlow = (id) => agentApi.getAdminTroubleshootingFlow(id);
export const createTroubleshootingFlow = (d) => agentApi.createTroubleshootingFlow(d);
export const updateTroubleshootingFlow = (id, d) => agentApi.updateTroubleshootingFlow(id, d);
export const validateTroubleshootingFlow = (id) => agentApi.validateTroubleshootingFlow(id);
export const publishTroubleshootingFlow = (id) => agentApi.publishTroubleshootingFlow(id);
export const archiveTroubleshootingFlow = (id) => agentApi.archiveTroubleshootingFlow(id);
export const fetchSupportDeflectionMetrics = (p) => agentApi.getSupportDeflectionMetrics(p);

// Module 60 Exports: Knowledge Quality Auditing, Feedback & Content Effectiveness Analytics
export const submitArticleFeedback = (id, d) => agentApi.submitArticleFeedback(id, d);
export const fetchArticleFeedbackSummary = (id) => agentApi.getArticleFeedbackSummary(id);
export const fetchQualityDashboardOverview = () => agentApi.getQualityDashboardOverview();
export const fetchFeedbackQueue = (p) => agentApi.getFeedbackQueue(p);
export const moderateFeedback = (id, d) => agentApi.moderateFeedback(id, d);
export const fetchQualityAudits = (p) => agentApi.getQualityAudits(p);
export const fetchQualityAuditDetail = (id) => agentApi.getQualityAuditDetail(id);
export const createQualityAudit = (d) => agentApi.createQualityAudit(d);
export const updateQualityAudit = (id, d) => agentApi.updateQualityAudit(id, d);
export const submitQualityAudit = (id) => agentApi.submitQualityAudit(id);
export const fetchQualityFindings = (p) => agentApi.getQualityFindings(p);
export const createQualityFinding = (d) => agentApi.createQualityFinding(d);
export const updateQualityFindingStatus = (id, s, r) => agentApi.updateQualityFindingStatus(id, s, r);
export const fetchReviewSchedules = (p) => agentApi.getReviewSchedules(p);
export const fetchReviewSchedule = (id) => agentApi.getReviewSchedule(id);
export const updateReviewPolicy = (id, d) => agentApi.updateReviewPolicy(id, d);
export const fetchArticleQualityScore = (id) => agentApi.getArticleQualityScore(id);
export const fetchContentGaps = (p) => agentApi.getContentGaps(p);
export const createContentGap = (d) => agentApi.createContentGap(d);
export const updateContentGapStatus = (id, s) => agentApi.updateContentGapStatus(id, s);
export const fetchKnowledgeCorrectiveActions = (p) => agentApi.getKnowledgeCorrectiveActions(p);
export const createKnowledgeCorrectiveAction = (d) => agentApi.createKnowledgeCorrectiveAction(d);
export const updateKnowledgeCorrectiveAction = (id, d) => agentApi.updateKnowledgeCorrectiveAction(id, d);
export const fetchEffectivenessAnalytics = (p) => agentApi.getEffectivenessAnalytics(p);

// Module 61 Exports: Technical Support Workspace & Diagnostic Case Management
export const fetchTechnicalWorkspaceMetrics = (p) => agentApi.getTechnicalWorkspaceMetrics(p);
export const fetchTechnicalMyCases = (p) => agentApi.getTechnicalMyCases(p);
export const fetchTechnicalUnassignedCases = (p) => agentApi.getTechnicalUnassignedCases(p);
export const searchDiagnosticCases = (p) => agentApi.searchDiagnosticCases(p);
export const fetchDiagnosticCase = (id) => agentApi.getDiagnosticCase(id);
export const fetchDiagnosticCaseByReference = (r) => agentApi.getDiagnosticCaseByReference(r);
export const createDiagnosticCase = (d) => agentApi.createDiagnosticCase(d);
export const updateDiagnosticCase = (id, d) => agentApi.updateDiagnosticCase(id, d);
export const assignDiagnosticCase = (id, d) => agentApi.assignDiagnosticCase(id, d);
export const transitionDiagnosticCaseStatus = (id, d) => agentApi.transitionDiagnosticCaseStatus(id, d);
export const addDiagnosticInvestigationEntry = (id, d) => agentApi.addDiagnosticInvestigationEntry(id, d);
export const fetchDiagnosticInvestigationEntries = (id, p) => agentApi.getDiagnosticInvestigationEntries(id, p);
export const addDiagnosticEvidence = (id, d) => agentApi.addDiagnosticEvidence(id, d);
export const fetchDiagnosticEvidence = (id, p) => agentApi.getDiagnosticEvidence(id, p);
export const addDiagnosticCaseRelationship = (id, d) => agentApi.addDiagnosticCaseRelationship(id, d);
export const fetchDiagnosticCaseRelationships = (id) => agentApi.getDiagnosticCaseRelationships(id);
export const removeDiagnosticCaseRelationship = (id) => agentApi.removeDiagnosticCaseRelationship(id);
export const initiateDiagnosticHandoff = (id, d) => agentApi.initiateDiagnosticHandoff(id, d);
export const completeDiagnosticHandoff = (id, d) => agentApi.completeDiagnosticHandoff(id, d);
export const fetchDiagnosticHandoffs = (id) => agentApi.getDiagnosticHandoffs(id);
export const resolveDiagnosticCase = (id, d) => agentApi.resolveDiagnosticCase(id, d);
export const reopenDiagnosticCase = (id, d) => agentApi.reopenDiagnosticCase(id, d);
export const fetchDiagnosticCaseActivities = (id) => agentApi.getDiagnosticCaseActivities(id);

// Module 62 Exports: Application Errors, API Failures & Authentication Troubleshooting
export const recordDiagnosticError = (d) => agentApi.recordDiagnosticError(d);
export const searchDiagnosticErrors = (p) => agentApi.searchDiagnosticErrors(p);
export const fetchDiagnosticError = (id) => agentApi.getDiagnosticError(id);
export const associateDiagnosticError = (id, d) => agentApi.associateDiagnosticError(id, d);
export const fetchDiagnosticErrorsForCase = (id) => agentApi.getDiagnosticErrorsForCase(id);
export const fetchTroubleshootingPlaybooks = (p) => agentApi.getTroubleshootingPlaybooks(p);
export const fetchTroubleshootingPlaybook = (id) => agentApi.getTroubleshootingPlaybook(id);
export const startTroubleshootingAttempt = (d) => agentApi.startTroubleshootingAttempt(d);
export const recordTroubleshootingStepResult = (id, d) => agentApi.recordTroubleshootingStepResult(id, d);
export const completeTroubleshootingAttempt = (id, d) => agentApi.completeTroubleshootingAttempt(id, d);
export const cancelTroubleshootingAttempt = (id, d) => agentApi.cancelTroubleshootingAttempt(id, d);
export const fetchTroubleshootingAttempt = (id) => agentApi.getTroubleshootingAttempt(id);
export const fetchTroubleshootingAttemptsForCase = (id) => agentApi.getTroubleshootingAttemptsForCase(id);
export const fetchTroubleshootingSummary = () => agentApi.getTroubleshootingSummary();

// Module 63 Exports: Diagnostic Evidence, Bug Reproduction & Engineering Handoffs
export const uploadDiagnosticEvidence = (d) => agentApi.uploadEvidence(d);
export const fetchDiagnosticEvidenceById = (id) => agentApi.getEvidenceById(id);
export const fetchDiagnosticEvidenceForCase = (id) => agentApi.getEvidenceForCase(id);
export const fetchDiagnosticEvidenceForReport = (id) => agentApi.getEvidenceForReport(id);
export const updateDiagnosticEvidenceMetadata = (id, d) => agentApi.updateEvidenceMetadata(id, d);
export const reviewDiagnosticEvidence = (id, s) => agentApi.reviewEvidence(id, s);
export const restrictDiagnosticEvidence = (id) => agentApi.restrictEvidence(id);

export const createReproductionReport = (d) => agentApi.createReproductionReport(d);
export const fetchReproductionReport = (id) => agentApi.getReproductionReport(id);
export const fetchReproductionReportsForCase = (id) => agentApi.getReproductionReportsForCase(id);
export const updateReproductionReport = (id, d) => agentApi.updateReproductionReport(id, d);
export const addReproductionStep = (id, d) => agentApi.addReproductionStep(id, d);
export const recordReproductionAttempt = (id, d) => agentApi.recordReproductionAttempt(id, d);
export const evaluateReproductionOutcome = (id, d) => agentApi.evaluateReproductionOutcome(id, d);

export const createEngineeringHandoff = (d) => agentApi.createEngineeringHandoff(d);
export const fetchEngineeringHandoff = (id) => agentApi.getEngineeringHandoff(id);
export const fetchEngineeringHandoffsForCase = (id) => agentApi.getEngineeringHandoffsForCase(id);
export const fetchEngineeringHandoffsForReport = (id) => agentApi.getEngineeringHandoffsForReport(id);
export const updateEngineeringHandoff = (id, d) => agentApi.updateEngineeringHandoff(id, d);
export const fetchEngineeringHandoffReadiness = (id) => agentApi.getEngineeringHandoffReadiness(id);
export const submitEngineeringHandoff = (id) => agentApi.submitEngineeringHandoff(id);
export const acceptEngineeringHandoff = (id, d) => agentApi.acceptEngineeringHandoff(id, d);
export const rejectEngineeringHandoff = (id, d) => agentApi.rejectEngineeringHandoff(id, d);
export const requestHandoffClarification = (id, d) => agentApi.requestHandoffClarification(id, d);
export const respondHandoffClarification = (id, d) => agentApi.respondHandoffClarification(id, d);
export const respondFromEngineering = (id, d) => agentApi.respondFromEngineering(id, d);
export const completeEngineeringHandoff = (id, d) => agentApi.completeEngineeringHandoff(id, d);

// Module 64 Exports: Problem Management, Root Cause Analysis & Recurring Issue Detection
export const searchProblems = (p) => agentApi.searchProblems(p);
export const listProblems = (p) => agentApi.searchProblems(p);
export const fetchProblems = (p) => agentApi.searchProblems(p);
export const fetchProblemStats = () => agentApi.getProblemStats();
export const fetchProblemById = (id) => agentApi.getProblemById(id);
export const fetchProblemByReference = (r) => agentApi.getProblemByReference(r);
export const getProblem = (id) => agentApi.getProblemById(id);
export const createProblem = (d) => agentApi.createProblem(d);
export const updateProblem = (id, d) => agentApi.updateProblem(id, d);
export const transitionProblemStatus = (id, d) => agentApi.transitionProblemStatus(id, d);
export const updateProblemStatus = (id, d) => agentApi.transitionProblemStatus(id, d);
export const fetchProblemEvents = (id) => agentApi.getProblemEvents(id);
export const fetchProblemLinkedCases = (id) => agentApi.getProblemLinkedCases(id);
export const fetchProblemsForCase = (cId) => agentApi.getProblemsForCase(cId);
export const linkCaseToProblem = (id, d) => agentApi.linkCaseToProblem(id, d);
export const unlinkCaseFromProblem = (id, cId) => agentApi.unlinkCaseFromProblem(id, cId);
export const fetchProblemHypotheses = (id) => agentApi.getProblemHypotheses(id);
export const addProblemHypothesis = (id, d) => agentApi.addProblemHypothesis(id, d);
export const evaluateHypothesis = (id, r, d) => agentApi.evaluateHypothesis(id, r, d);
export const confirmProblemRootCause = (id, d) => agentApi.confirmProblemRootCause(id, d);
export const fetchFiveWhys = (id) => agentApi.getFiveWhys(id);
export const saveFiveWhys = (id, d) => agentApi.saveFiveWhys(id, d);
export const saveFiveWhysChain = (id, d) => agentApi.saveFiveWhys(id, d);
export const fetchProblemWorkarounds = (id) => agentApi.getProblemWorkarounds(id);
export const fetchActiveProblemWorkarounds = (id) => agentApi.getActiveProblemWorkarounds(id);
export const proposeWorkaround = (id, d) => agentApi.proposeWorkaround(id, d);
export const updateWorkaroundStatus = (id, r, d) => agentApi.updateWorkaroundStatus(id, r, d);
export const approveWorkaround = (id, r, d) => agentApi.approveWorkaround(id, r, d);
export const activateWorkaround = (id, r) => agentApi.activateWorkaround(id, r);
export const deprecateWorkaround = (id, r, d) => agentApi.deprecateWorkaround(id, r, d);
export const fetchProblemCorrectiveActions = (id) => agentApi.getProblemCorrectiveActions(id);
export const createProblemCorrectiveAction = (id, d) => agentApi.createProblemCorrectiveAction(id, d);
export const updateProblemCorrectiveAction = (id, r, d) => agentApi.updateProblemCorrectiveAction(id, r, d);
export const updateCorrectiveActionStatus = (id, r, d) => agentApi.updateProblemCorrectiveAction(id, r, d);
export const fetchProblemDetectionCandidates = (s) => agentApi.getProblemDetectionCandidates(s);
export const fetchDetectionCandidates = (s) => agentApi.getProblemDetectionCandidates(s);
export const runDetectionEvaluation = () => agentApi.runDetectionEvaluation();
export const triggerDetectionEvaluation = () => agentApi.runDetectionEvaluation();
export const reviewDetectionCandidate = (id, d) => agentApi.reviewDetectionCandidate(id, d);
export const convertDetectionCandidate = (id, d) => agentApi.convertDetectionCandidate(id, d);
export const convertDetectionCandidateToProblem = (id, d) => agentApi.convertDetectionCandidate(id, d);

// Module 65 Exports: Technical Resolution Verification, Regression Evidence & Corrective Actions
export const searchResolutions = (p) => agentApi.searchResolutions(p);
export const listResolutions = (p) => agentApi.searchResolutions(p);
export const fetchResolutions = (p) => agentApi.searchResolutions(p);
export const fetchResolutionStats = () => agentApi.getResolutionStats();
export const getResolutionStats = () => agentApi.getResolutionStats();
export const fetchResolutionById = (id) => agentApi.getResolutionById(id);
export const fetchResolutionByReference = (r) => agentApi.getResolutionByReference(r);
export const getResolution = (id) => agentApi.getResolutionById(id);
export const fetchResolutionsForCase = (cId) => agentApi.getResolutionsForCase(cId);
export const fetchResolutionsForProblem = (pId) => agentApi.getResolutionsForProblem(pId);
export const createResolution = (d) => agentApi.createResolution(d);
export const updateResolution = (id, d) => agentApi.updateResolution(id, d);
export const transitionResolutionStatus = (id, d) => agentApi.transitionResolutionStatus(id, d);
export const fetchResolutionEvents = (id) => agentApi.getResolutionEvents(id);
export const approveResolution = (id, d) => agentApi.approveResolution(id, d);
export const rejectResolution = (id, d) => agentApi.rejectResolution(id, d);
export const reopenResolution = (id, d) => agentApi.reopenResolution(id, d);
export const fetchResolutionReviews = (id) => agentApi.getResolutionReviews(id);
export const fetchResolutionReopens = (id) => agentApi.getResolutionReopens(id);
export const createVerificationPlan = (resId, d) => agentApi.createVerificationPlan(resId, d);
export const fetchVerificationPlanById = (id) => agentApi.getVerificationPlanById(id);
export const fetchActiveVerificationPlan = (resId) => agentApi.getActiveVerificationPlan(resId);
export const updateVerificationPlanStatus = (id, s) => agentApi.updateVerificationPlanStatus(id, s);
export const addVerificationCriterion = (id, d) => agentApi.addVerificationCriterion(id, d);
export const updateVerificationCriterion = (id, r, d) => agentApi.updateVerificationCriterion(id, r, d);
export const fetchVerificationCriteria = (id) => agentApi.getVerificationCriteria(id);
export const recordVerificationExecution = (id, r, d) => agentApi.recordVerificationExecution(id, r, d);
export const fetchVerificationExecutionsForCriterion = (id, r) => agentApi.getVerificationExecutionsForCriterion(id, r);
export const fetchVerificationExecutionsForPlan = (id) => agentApi.getVerificationExecutionsForPlan(id);
export const addRegressionEvidence = (resId, d) => agentApi.addRegressionEvidence(resId, d);
export const fetchRegressionEvidence = (resId) => agentApi.getRegressionEvidenceForResolution(resId);
export const reviewRegressionEvidence = (resId, r, d) => agentApi.reviewRegressionEvidence(resId, r, d);

// Module 66 Exports: Billing Support Service & Subscription Case Management
export const fetchBillingStats = () => agentApi.getBillingStats();
export const getBillingStats = () => agentApi.getBillingStats();
export const searchBillingCases = (p) => agentApi.searchBillingCases(p);
export const fetchBillingCases = (p) => agentApi.searchBillingCases(p);
export const fetchBillingCaseById = (id) => agentApi.getBillingCaseById(id);
export const getBillingCaseById = (id) => agentApi.getBillingCaseById(id);
export const createBillingCase = (d) => agentApi.createBillingCase(d);
export const assignBillingCase = (id, d) => agentApi.assignBillingCase(id, d);
export const transitionBillingCase = (id, d) => agentApi.transitionBillingCase(id, d);
export const resolveBillingCase = (id, d) => agentApi.resolveBillingCase(id, d);
export const reopenBillingCase = (id, d) => agentApi.reopenBillingCase(id, d);
export const fetchBillingCaseEvents = (id) => agentApi.getBillingCaseEvents(id);
export const recordBillingInvestigation = (cId, d) => agentApi.recordBillingInvestigation(cId, d);
export const fetchBillingInvestigations = (cId) => agentApi.getBillingInvestigations(cId);
export const diagnoseSubscription = (sId) => agentApi.diagnoseSubscription(sId);
export const createRefundInquiry = (cId, d) => agentApi.createRefundInquiry(cId, d);
export const fetchRefundInquiries = (cId) => agentApi.getRefundInquiries(cId);
export const reviewRefundInquiry = (id, d) => agentApi.reviewRefundInquiry(id, d);
export const escalateBillingCase = (cId, d) => agentApi.escalateBillingCase(cId, d);
export const fetchBillingEscalations = (cId) => agentApi.getBillingEscalations(cId);
export const resolveBillingEscalation = (id, d) => agentApi.resolveBillingEscalation(id, d);
export const addBillingInternalNote = (cId, d) => agentApi.addBillingInternalNote(cId, d);
export const fetchBillingInternalNotes = (cId) => agentApi.getBillingInternalNotes(cId);
export const sendBillingCommunication = (cId, d) => agentApi.sendBillingCommunication(cId, d);
export const fetchBillingCommunications = (cId, cust) => agentApi.getBillingCommunications(cId, cust);
export const fetchPaymentsBySubscription = (sId) => agentApi.getPaymentsBySubscription(sId);
export const fetchPaymentById = (id) => agentApi.getPaymentByTransactionId(id);
export const fetchInvoicesBySubscription = (sId) => agentApi.getInvoicesBySubscription(sId);
export const fetchInvoiceById = (id) => agentApi.getInvoiceById(id);

// Module 67 Exports: Payment Failures, Invoices, Receipts & Transaction Investigation
export const fetchTransactionStats = () => agentApi.getTransactionStats();
export const getTransactionStats = () => agentApi.getTransactionStats();
export const searchTransactions = (p) => agentApi.searchTransactions(p);
export const fetchTransactions = (p) => agentApi.searchTransactions(p);
export const fetchTransactionDetail = (id) => agentApi.getTransactionDetail(id);
export const getTransactionDetail = (id) => agentApi.getTransactionDetail(id);
export const fetchTransactionByNo = (no) => agentApi.getTransactionByNo(no);
export const fetchDuplicateCandidates = (id) => agentApi.getDuplicateCandidates(id);
export const diagnosePaymentFailure = (id) => agentApi.diagnosePaymentFailure(id);
export const verifyTransactionStatus = (id) => agentApi.verifyTransactionStatus(id);
export const fetchTransactionRelationships = (id) => agentApi.getTransactionRelationships(id);
export const createTransactionInvestigation = (d) => agentApi.createTransactionInvestigation(d);
export const fetchTransactionInvestigation = (id) => agentApi.getTransactionInvestigation(id);
export const fetchInvestigationsForTransaction = (id) => agentApi.getInvestigationsForTransaction(id);
export const searchTransactionInvestigations = (p) => agentApi.searchTransactionInvestigations(p);
export const updateTransactionInvestigation = (id, d) => agentApi.updateTransactionInvestigation(id, d);
export const resolveTransactionInvestigation = (id, d) => agentApi.resolveTransactionInvestigation(id, d);
export const addTransactionNote = (id, d) => agentApi.addTransactionNote(id, d);
export const fetchTransactionNotes = (id) => agentApi.getTransactionNotes(id);
export const fetchTransactionEvents = (id) => agentApi.getTransactionEvents(id);
export const verifyInvoiceDetail = (id) => agentApi.verifyInvoiceDetail(id);
export const fetchInvoiceByTransactionId = (id) => agentApi.getInvoiceByTransactionId(id);
export const verifyReceiptDetail = (id) => agentApi.verifyReceiptDetail(id);
export const fetchReceiptByTransactionId = (id) => agentApi.getReceiptByTransactionId(id);
export const issuePaymentReceipt = (d) => agentApi.issuePaymentReceipt(d);
export const searchReceipts = (p) => agentApi.searchReceipts(p);
export const fetchTransactionWebhooks = (id) => agentApi.getTransactionWebhooks(id);
export const fetchWebhookDetail = (id) => agentApi.getWebhookDetail(id);

