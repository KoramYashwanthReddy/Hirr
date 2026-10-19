// ==================================================
// COMPANY OWNER BUSINESS - INVOICES API
// Location: company-owner/business/invoices/invoices.api.js
// ==================================================

import { apiClient } from '/js/core/api-client.js';

export const invoicesApi = {
    /**
     * Get company billing account
     */
    async getCompanyBillingAccount(companyId) {
        try {
            const res = await apiClient.request(`/api/v1/billing/account/company/${companyId}`, { method: 'GET' });
            return res.data || res;
        } catch (e) {
            console.warn('Could not fetch company billing account:', e);
            return null;
        }
    },

    /**
     * Get organization billing invoices history
     */
    async getInvoices(companyId, accountId = null) {
        try {
            const query = companyId ? `?companyId=${companyId}` : '';
            const res = await apiClient.request(`/api/v1/billing/customer/invoices${query}`, { method: 'GET' });
            return { success: true, data: res.data || res };
        } catch (e) {
            console.warn('Could not fetch invoices from /api/v1/billing/customer/invoices:', e);
            if (accountId) {
                try {
                    const fallbackRes = await apiClient.request(`/api/v1/billing/account/${accountId}/invoices`, { method: 'GET' });
                    return { success: true, data: fallbackRes.data || fallbackRes };
                } catch (err) {}
            }
            return { success: false, data: [] };
        }
    },

    /**
     * Module 22: Get itemized invoice details and snapshot
     */
    async getInvoiceDetail(invoiceId) {
        const res = await apiClient.request(`/api/v1/billing/customer/invoices/${invoiceId}`, { method: 'GET' });
        return res.data || res;
    },

    /**
     * Module 22: Download invoice PDF
     */
    downloadInvoice(invoiceId) {
        window.open(`/api/v1/billing/customer/invoices/${invoiceId}/download`, '_blank');
    },

    /**
     * Module 23: Get invoice document metadata and storage status
     */
    async getInvoiceDocument(invoiceId) {
        try {
            const res = await apiClient.request(`/api/v1/billing/customer/invoices/${invoiceId}/document`, { method: 'GET' });
            return res.data || res;
        } catch (e) {
            console.warn('Could not fetch document metadata:', e);
            return null;
        }
    },

    /**
     * Module 23: Get invoice delivery tracking and attempt status
     */
    async getInvoiceDelivery(invoiceId) {
        try {
            const res = await apiClient.request(`/api/v1/billing/customer/invoices/${invoiceId}/delivery`, { method: 'GET' });
            return res.data || res;
        } catch (e) {
            console.warn('Could not fetch delivery status:', e);
            return null;
        }
    },

    /**
     * Module 23: Request invoice notification resend with rate-limit protection
     */
    async resendInvoice(invoiceId, reason = 'Customer requested copy') {
        const res = await apiClient.request(`/api/v1/billing/customer/invoices/${invoiceId}/resend`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        });
        return res.data || res;
    },

    /**
     * Module 21: Check refund eligibility for a transaction
     */
    async checkRefundEligibility(transactionId, amount = null) {
        const query = amount ? `?transactionId=${transactionId}&amount=${amount}` : `?transactionId=${transactionId}`;
        const res = await apiClient.request(`/api/v1/billing/refunds/eligibility${query}`, { method: 'GET' });
        return res.data || res;
    },

    /**
     * Module 21: Request refund for a customer transaction
     */
    async requestCustomerRefund(data) {
        const res = await apiClient.request('/api/v1/billing/refunds/request', {
            method: 'POST',
            body: JSON.stringify(data)
        });
        return res.data || res;
    },

    /**
     * Module 21: Fetch customer refund history
     */
    async getRefundHistory(billingAccountId = null) {
        try {
            const query = billingAccountId ? `?billingAccountId=${billingAccountId}` : '';
            const res = await apiClient.request(`/api/v1/billing/refunds/history${query}`, { method: 'GET' });
            return res.data || res;
        } catch (e) {
            console.warn('Could not fetch refund history:', e);
            return [];
        }
    },

    /**
     * Module 21: Get refund details by refund number
     */
    async getRefundDetails(refundNo) {
        const res = await apiClient.request(`/api/v1/billing/refunds/${refundNo}`, { method: 'GET' });
        return res.data || res;
    }
};
