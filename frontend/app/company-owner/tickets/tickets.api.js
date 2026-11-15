// ==================================================
// COMPANY OWNER TICKETS API
// Location: company-owner/tickets/tickets.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const ticketsApi = {
    /**
     * Get organization support tickets with optional status, pagination
     */
    async getTickets(companyId, status = '', page = 0, size = 10) {
        const params = { page, size };
        if (companyId) params.companyId = companyId;
        if (status) params.status = status;

        return await apiClient.request('/api/v1/support/customer/tickets', {
            method: 'GET',
            params
        });
    },

    /**
     * Get ticket metrics summary for company dashboard
     */
    async getMetricsSummary(companyId) {
        const params = {};
        if (companyId) params.companyId = companyId;

        return await apiClient.request('/api/v1/support/customer/dashboard/summary', {
            method: 'GET',
            params
        });
    },

    /**
     * Search and filter customer tickets
     */
    async searchTickets(criteria = {}) {
        return await apiClient.request('/api/v1/support/customer/tickets/search', {
            method: 'GET',
            params: criteria
        });
    },

    /**
     * Get ticket details and timeline by public reference
     */
    async getTicketTimeline(reference) {
        return await apiClient.request(`/api/v1/support/customer/tickets/${encodeURIComponent(reference)}/timeline`, {
            method: 'GET'
        });
    },

    /**
     * Get customer-visible messages for a ticket conversation
     */
    async getTicketMessages(reference, page = 0, size = 50) {
        return await apiClient.request(`/api/v1/support/tickets/${encodeURIComponent(reference)}/conversation/messages`, {
            method: 'GET',
            params: { page, size }
        });
    },

    /**
     * Post a customer message to a ticket conversation
     */
    async postMessage(reference, content, clientIdempotencyKey = null) {
        const body = { content };
        if (clientIdempotencyKey) {
            body.clientIdempotencyKey = clientIdempotencyKey;
        }
        return await apiClient.post(`/api/v1/support/tickets/${encodeURIComponent(reference)}/conversation/messages`, body);
    },

    /**
     * Create a new support ticket under company context
     */
    async createTicket(ticketData) {
        return await apiClient.post('/api/v1/support/ticket-requests/guided-submit', ticketData);
    },

    /**
     * Get customer lifecycle options (reopen, cancel, follow-up)
     */
    async getLifecycleOptions(reference) {
        return await apiClient.request(`/api/v1/support/tickets/${encodeURIComponent(reference)}/lifecycle-options`, {
            method: 'GET'
        });
    },

    /**
     * Reopen a resolved ticket
     */
    async reopenTicket(reference, data) {
        return await apiClient.post(`/api/v1/support/tickets/${encodeURIComponent(reference)}/reopen`, data);
    },

    /**
     * Cancel an open support ticket
     */
    async cancelTicket(reference, data) {
        return await apiClient.post(`/api/v1/support/tickets/${encodeURIComponent(reference)}/cancel`, data);
    },

    /**
     * Submit a follow-up inquiry on a ticket
     */
    async submitFollowUp(reference, data) {
        return await apiClient.post(`/api/v1/support/tickets/${encodeURIComponent(reference)}/follow-ups`, data);
    },

    /**
     * Confirm resolution or report unresolved issue on a resolved ticket
     */
    async confirmResolution(reference, data) {
        return await apiClient.post(`/api/v1/support/tickets/${encodeURIComponent(reference)}/resolution-confirmations`, data);
    },

    /**
     * Get customer-visible attachments for a ticket (Module 37)
     */
    async getAttachments(reference) {
        return await apiClient.request(`/api/v1/support/tickets/${encodeURIComponent(reference)}/attachments`, {
            method: 'GET'
        });
    },

    /**
     * Upload an attachment to a ticket (Module 37)
     */
    async uploadAttachment(reference, file, messageId = null) {
        const formData = new FormData();
        formData.append('file', file);
        if (messageId) formData.append('messageId', messageId);
        formData.append('visibility', 'PUBLIC');

        return await apiClient.upload(`/api/v1/support/tickets/${encodeURIComponent(reference)}/attachments`, formData);
    },

    /**
     * Download an authorized attachment blob (Module 37)
     */
    async downloadAttachment(attachmentId) {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const res = await fetch(`/api/v1/support/attachments/${encodeURIComponent(attachmentId)}/download`, {
            headers: {
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            }
        });
        if (!res.ok) {
            throw new Error(`Failed to download attachment: ${res.status}`);
        }
        return await res.blob();
    },

    /**
     * Confirm resolution or report unresolved issue on a resolved ticket
     */
    async confirmResolution(reference, data) {
        return await apiClient.post(`/api/v1/support/tickets/${encodeURIComponent(reference)}/resolution-confirmations`, data);
    },

    /**
     * Get customer-visible attachments for a ticket (Module 37)
     */
    async getAttachments(reference) {
        return await apiClient.request(`/api/v1/support/tickets/${encodeURIComponent(reference)}/attachments`, {
            method: 'GET'
        });
    },

    /**
     * Upload an attachment to a ticket (Module 37)
     */
    async uploadAttachment(reference, file, messageId = null) {
        const formData = new FormData();
        formData.append('file', file);
        if (messageId) formData.append('messageId', messageId);
        formData.append('visibility', 'PUBLIC');

        return await apiClient.upload(`/api/v1/support/tickets/${encodeURIComponent(reference)}/attachments`, formData);
    },

    /**
     * Download an authorized attachment blob (Module 37)
     */
    async downloadAttachment(attachmentId) {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const res = await fetch(`/api/v1/support/attachments/${encodeURIComponent(attachmentId)}/download`, {
            headers: {
                ...(token ? { 'Authorization': `Bearer ${token}` } : {})
            }
        });
        if (!res.ok) {
            throw new Error(`Failed to download attachment: ${res.status}`);
        }
        return await res.blob();
    }
};
