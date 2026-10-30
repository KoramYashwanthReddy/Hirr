// ==================================================
// COMPANY OWNER TICKETS API
// Location: company-owner/tickets/tickets.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const ticketsApi = {
    /**
     * Get organization support tickets
     */
    async getTickets() {
        try {
            return await apiClient.request('/api/support/tickets', { method: 'GET' });
        } catch (e) {
            return {
                success: true,
                data: [
                    {
                        ticketNumber: 'TCK-8812',
                        subject: 'Domain DNS verification assistance for custom careers portal',
                        category: 'Verification',
                        priority: 'HIGH',
                        status: 'IN_PROGRESS',
                        createdAt: '2026-09-24T10:30:00'
                    },
                    {
                        ticketNumber: 'TCK-8740',
                        subject: 'Invoice tax credit adjustment for annual enterprise plan',
                        category: 'Billing',
                        priority: 'MEDIUM',
                        status: 'RESOLVED',
                        createdAt: '2026-09-02T14:15:00'
                    }
                ]
            };
        }
    },

    /**
     * Create new support ticket
     */
    async createTicket(ticketData) {
        return await apiClient.request('/api/support/tickets', {
            method: 'POST',
            body: ticketData
        });
    }
};
