// =========================================================================
// HIRRAPP MODULE 48: CUSTOMER BILLING CENTER & INVOICE API CLIENT
// Location: /app/user/billing/billing.api.js
// =========================================================================

import { apiClient } from '/js/core/api-client.js';

export const billingApi = {
    /**
     * Retrieves the authoritative customer billing overview.
     */
    async getBillingOverview(params = {}) {
        const query = new URLSearchParams();
        if (params.companyId) query.append('companyId', params.companyId);
        if (params.billingAccountId) query.append('billingAccountId', params.billingAccountId);

        const qs = query.toString() ? `?${query.toString()}` : '';
        const res = await apiClient.request(`/api/v1/billing/customer/overview${qs}`, { method: 'GET' });
        return res.data || res;
    },

    /**
     * Retrieves available billing accounts for the authenticated user (Individual & Companies).
     */
    async getUserBillingAccounts(userId) {
        try {
            const res = await apiClient.request(`/api/v1/billing/account/user/${userId}/options`, { method: 'GET' });
            return res.data || res;
        } catch (e) {
            console.warn('Could not load user billing account options:', e);
            return [];
        }
    },

    /**
     * Retrieves authoritative list of customer invoices.
     */
    async getInvoices(params = {}) {
        const query = new URLSearchParams();
        if (params.companyId) query.append('companyId', params.companyId);

        const qs = query.toString() ? `?${query.toString()}` : '';
        const res = await apiClient.request(`/api/v1/billing/customer/invoices${qs}`, { method: 'GET' });
        return res.data || res;
    },

    /**
     * Retrieves itemized invoice detail and immutable financial snapshot.
     */
    async getInvoiceDetail(invoiceId) {
        const res = await apiClient.request(`/api/v1/billing/customer/invoices/${invoiceId}`, { method: 'GET' });
        return res.data || res;
    },

    /**
     * Retrieves invoice document metadata and generation status.
     */
    async getInvoiceDocument(invoiceId) {
        try {
            const res = await apiClient.request(`/api/v1/billing/customer/invoices/${invoiceId}/document`, { method: 'GET' });
            return res.data || res;
        } catch (e) {
            console.warn('Could not fetch invoice document metadata:', e);
            return null;
        }
    },

    /**
     * Resends the official tax invoice PDF via email.
     */
    async resendInvoice(invoiceId, reason = 'Customer requested copy') {
        const res = await apiClient.request(`/api/v1/billing/customer/invoices/${invoiceId}/resend`, {
            method: 'POST',
            body: JSON.stringify({ reason })
        });
        return res.data || res;
    },

    /**
     * Downloads the official invoice PDF through authenticated stream.
     */
    async downloadInvoicePdf(invoiceId, invoiceNumber) {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const url = `/api/v1/billing/customer/invoices/${invoiceId}/download`;

        const response = await fetch(url, {
            method: 'GET',
            headers: {
                'Authorization': `Bearer ${token}`
            }
        });

        if (!response.ok) {
            const errorText = await response.text();
            throw new Error(errorText || `Download failed with status ${response.status}`);
        }

        const blob = await response.blob();
        const downloadUrl = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = downloadUrl;
        a.download = `Invoice-${invoiceNumber || invoiceId}.pdf`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        window.URL.revokeObjectURL(downloadUrl);
    },

    /**
     * Retrieves customer payment transactions.
     */
    async getTransactions(params = {}) {
        const query = new URLSearchParams();
        if (params.companyId) query.append('companyId', params.companyId);
        if (params.billingAccountId) query.append('billingAccountId', params.billingAccountId);
        if (params.status) query.append('status', params.status);
        if (params.page !== undefined) query.append('page', params.page);
        if (params.size !== undefined) query.append('size', params.size);
        if (params.search) query.append('search', params.search);

        const qs = query.toString() ? `?${query.toString()}` : '';
        const res = await apiClient.request(`/api/v1/billing/customer/transactions${qs}`, { method: 'GET' });
        return res.data || res;
    },

    /**
     * Retrieves single transaction details.
     */
    async getTransactionDetail(transactionId) {
        const res = await apiClient.request(`/api/v1/billing/customer/transactions/${transactionId}`, { method: 'GET' });
        return res.data || res;
    },

    /**
     * Evaluates refund eligibility for a completed transaction.
     */
    async checkRefundEligibility(transactionId, amount = null) {
        const query = amount ? `?transactionId=${transactionId}&amount=${amount}` : `?transactionId=${transactionId}`;
        const res = await apiClient.request(`/api/v1/billing/refunds/eligibility${query}`, { method: 'GET' });
        return res.data || res;
    },

    /**
     * Requests a customer refund for a transaction.
     */
    async requestRefund(data) {
        const res = await apiClient.request('/api/v1/billing/refunds/request', {
            method: 'POST',
            body: JSON.stringify(data)
        });
        return res.data || res;
    },

    /**
     * Retrieves customer refund history.
     */
    async getRefundHistory(billingAccountId = null) {
        try {
            const query = billingAccountId ? `?billingAccountId=${billingAccountId}` : '';
            const res = await apiClient.request(`/api/v1/billing/refunds/history${query}`, { method: 'GET' });
            return res.data || res;
        } catch (e) {
            console.warn('Could not load refund history:', e);
            return [];
        }
    },

    /**
     * Retrieves available account credit balance.
     */
    async getCreditBalance(params = {}) {
        try {
            const query = new URLSearchParams();
            if (params.companyId) query.append('companyId', params.companyId);
            if (params.billingAccountId) query.append('billingAccountId', params.billingAccountId);

            const qs = query.toString() ? `?${query.toString()}` : '';
            const res = await apiClient.request(`/api/v1/billing/customer/credits/balance${qs}`, { method: 'GET' });
            return res.data || res;
        } catch (e) {
            console.warn('Could not load credit balance:', e);
            return { availableBalance: 0, currency: 'INR' };
        }
    },

    /**
     * Retrieves paginated financial credit ledger entries.
     */
    async getCreditLedgerHistory(params = {}) {
        try {
            const query = new URLSearchParams();
            if (params.companyId) query.append('companyId', params.companyId);
            if (params.billingAccountId) query.append('billingAccountId', params.billingAccountId);
            if (params.page !== undefined) query.append('page', params.page);
            if (params.size !== undefined) query.append('size', params.size);

            const qs = query.toString() ? `?${query.toString()}` : '';
            const res = await apiClient.request(`/api/v1/billing/customer/credits/history${qs}`, { method: 'GET' });
            return res.data || res;
        } catch (e) {
            console.warn('Could not load credit ledger:', e);
            return { content: [], totalElements: 0 };
        }
    }
};
