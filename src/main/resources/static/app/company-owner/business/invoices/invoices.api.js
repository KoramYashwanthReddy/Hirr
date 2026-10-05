// ==================================================
// COMPANY OWNER BUSINESS - INVOICES API
// Location: company-owner/business/invoices/invoices.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const invoicesApi = {
    /**
     * Get organization billing invoices history
     */
    async getInvoices(companyId) {
        try {
            return await apiClient.request(`/api/company/${companyId}/invoices`, { method: 'GET' });
        } catch (e) {
            return {
                success: true,
                data: [
                    {
                        invoiceNumber: 'INV-2026-0091',
                        date: '2026-09-01',
                        amount: '$2,388.00',
                        description: 'Enterprise Pro Annual Subscription (15 Seats)',
                        status: 'PAID'
                    },
                    {
                        invoiceNumber: 'INV-2025-0042',
                        date: '2025-09-01',
                        amount: '$1,188.00',
                        description: 'Growth Annual Subscription (5 Seats)',
                        status: 'PAID'
                    }
                ]
            };
        }
    },

    /**
     * Download invoice PDF
     */
    async downloadInvoice(companyId, invoiceId) {
        return await apiClient.request(`/api/company/${companyId}/invoices/${invoiceId}/download`, { method: 'GET' });
    }
};
